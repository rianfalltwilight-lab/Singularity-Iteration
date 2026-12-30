// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.machine.processing.SingleInputMachineBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal.Governed;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.LoggerFactory;

/** Six bays, six real machines apiece. Script supplies inputs and power, never working flags. */
final class CityScene extends ProductionScene<CityScene.Probe> {
    private record Stop(String name, int x, int z) {}
    private static final Stop[] ROUTE = {
        new Stop("ridge",-15,21),new Stop("road",-20,11),new Stop("gate",-25,2),
        new Stop("power",-25,-3),new Stop("exitPower",-25,2),new Stop("oreGate",-15,2),
        new Stop("ore",-15,-3),new Stop("exitOre",-15,2),new Stop("heatGate",-5,2),
        new Stop("heat",-5,-3),new Stop("exitHeat",-5,2),new Stop("extract",5,2),
        new Stop("chemGate",15,2),new Stop("chem",15,-3),new Stop("exitChem",15,2),
        new Stop("depot",25,2),new Stop("ship",25,-3),new Stop("exitShip",25,2),
        new Stop("returnEast",15,2),new Stop("returnWest",5,2),new Stop("control",5,8),
        new Stop("glass",5,8),new Stop("open",5,8),new Stop("night",5,8)
    };
    private ServerLevel level;
    private final Governed[] engines=new Governed[6];
    private final AbstractProcessingMachineBlockEntity[] line=new AbstractProcessingMachineBlockEntity[30];
    private final Container[] bins=new Container[6];
    private int shipped;
    record Probe(int tick,int running,int powder,int iron,int flint,int lithium,int coal) {}
    private CityScene() { super("city"); }
    static void run() {
        int[] samples=new int[ROUTE.length];
        for(int i=0;i<samples.length;i++) samples[i]=190+i*100;
        new CityScene().record(100+100*ROUTE.length,samples);
    }

    private void gate(boolean closed) {
        for(int x=4;x<=6;x++) for(int y=1;y<=3;y++)
            level.setBlock(new BlockPos(x,-60+y,5),(closed ? Blocks.GLASS : Blocks.AIR).defaultBlockState(),2);
    }
    private void move(double x,double z) {
        int h=z>=18?3:z>=16?2:z>=14?1:x>=2 && x<=8 && z>=5?1:0;
        level.players().getFirst().teleportTo(level,x+.5,-60+h,z+.5,180,0);
    }
    @Override void place(ServerLevel world) {
        level=world;
        for(int x=-23;x<=-10;x++) for(int z=14;z<=24;z++)
            for(int y=0;y<(z>=18?3:z>=16?2:1);y++)
                level.setBlock(new BlockPos(x,-60+y,z),Blocks.STONE.defaultBlockState(),2);
        for(int x=1;x<=9;x++) for(int z=5;z<=11;z++) for(int y=0;y<=5;y++)
            if(x==1||x==9||z==5||z==11||y==0||y==5)
                level.setBlock(new BlockPos(x,-60+y,z),Blocks.OAK_PLANKS.defaultBlockState(),2);
        gate(false);
        move(-15,21);
        var blocks=java.util.List.of(mio_icif_blocks.DIESEL_GENERATOR.get(),mio_icif_blocks.POWDER_ELC.get(),
            mio_icif_blocks.FURNACE_ELC.get(),mio_icif_blocks.EXTRACTOR_ELC.get(),
            mio_icif_blocks.CENTRIFUGE_ELC.get(),mio_icif_blocks.SORTER_ELC.get());
        for(int b=0;b<6;b++) {
            int cx=-25+10*b, height=b==2?11:b==5?5:7;
            var wall=b==5?Blocks.OAK_PLANKS:b==3?Blocks.BRICKS:Blocks.STONE;
            for(int x=-5;x<=5;x++) for(int z=-11;z<=0;z++) for(int y=0;y<=height;y++) {
                if(z==0 && Math.abs(x)<=1 && y<3) continue;
                if(Math.abs(x)==5 || z==-11 || z==0 || y==height)
                    level.setBlock(new BlockPos(cx+x,-60+y,z),wall.defaultBlockState(),2);
            }
            for(int k=0;k<6;k++) {
                var p=new BlockPos(cx+(k%3-1)*2,-60,-6-k/3*2);
                level.setBlock(p,blocks.get(b).defaultBlockState(),3);
                if(b==0) {
                    engines[k]=(Governed)level.getBlockEntity(p);
                    var store=engines[k].getEnergyStorage();
                    store.generateEnergy(store.getCapacity()*88/100,false);
                } else line[(b-1)*6+k]=(AbstractProcessingMachineBlockEntity)level.getBlockEntity(p);
                if(b==5) {
                    level.setBlock(p.below(),Blocks.BARREL.defaultBlockState(),3);
                    bins[k]=(Container)level.getBlockEntity(p.below());
                }
            }
        }
    }
    @Override Probe step(int t) {
        if(t==0) begin("warmup",t);
        int n=t/100-1;
        if(n>=0 && n<ROUTE.length) {
            Stop to=ROUTE[n],from=ROUTE[Math.max(0,n-1)];
            if(t%100==0) {
                begin(to.name,t);
                gate(to.name.equals("glass")||to.name.equals("night"));
            }
            if(t%2==0 && t%100<=60 && !from.equals(to)) {
                double k=(t%100)/60.0;
                move(from.x+k*(to.x-from.x),from.z+k*(to.z-from.z));
            }
        }
        int live=0, powder=0, iron=0, flint=0, lithium=0, coal=0;
        if(t>=0) {
            for(var e:engines) {
                if(e.getFuelTank().getFluidAmount()<200)
                    e.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(),800),EXECUTE);
                e.getEnergyStorage().useEnergy(92,false);
                if(e.getEngine().lastOutput()>0) live++;
            }
            for(int i=0;i<line.length;i++) {
                var m=line[i];
                if(t==0 && i<24) input(m,i>=18?mio_icif_centrifuge_elc.INPUT_SLOT:0,
                    new ItemStack(switch(i/6) {
                        case 0 -> Items.IRON_ORE;
                        case 1 -> Items.RAW_IRON;
                        case 2 -> Items.GRAVEL;
                        default -> Items.QUARTZ;
                    },32));
                supply(m,i>=18 && i<24?128:32);
                if(m instanceof mio_icif_sorter_elc sorter) {
                    if(t%64==0) m.getItemHandler().insertItem(mio_icif_sorter_elc.BUFFER_SLOT_START,new ItemStack(Items.COAL,64),false);
                    var bin=bins[i%6];
                    if(t==1280) { shipped+=bin.countItem(Items.COAL); bin.clearContent(); }
                    coal+=bin.countItem(Items.COAL);
                    if(sorter.acousticActivity()>0) live++;
                } else if(m instanceof mio_icif_centrifuge_elc c) {
                    if(c.isWorking()) live++;
                    lithium+=c.getOutputItem(0).getCount();
                } else if(m instanceof SingleInputMachineBlockEntity<?> single) {
                    if(single.isWorking()) live++;
                    int made=single.getOutputItem().getCount();
                    if(i<6) powder+=made;
                    else if(i<12) iron+=made;
                    else flint+=made;
                }
            }
        }
        return new Probe(t,live,powder,iron,flint,lithium,coal+shipped);
    }

    @Override void verify(String phase,Probe p,String diag,Map<String,Float> voices) {
        var sounds=new TreeSet<String>();
        for(var s:Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet())
            if(s.getLocation().getNamespace().equals("mio_icif") && s.isLooping() && s.getVolume()>.005f)
                sounds.add(s.getLocation().getPath());
        LoggerFactory.getLogger("mio_icif/city").info("mix={} loops={}",phase,sounds);
        check(p.running>=24 && p.coal>0,phase+" production");
        check(!sounds.isEmpty() && value(diag,"targets")>0,phase+" audible");
        check(value(diag,"probes")<=2 && diag.contains("efx=on"),phase+" effects");
        if(phase.equals("night")) check(p.powder>0 && p.iron>0 && p.flint>0 && p.lithium>0, "outputs");
    }
}
