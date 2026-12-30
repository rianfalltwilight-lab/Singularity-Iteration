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
final class ShiftScene extends ProductionScene<ShiftScene.Probe> {
    private static final String[] STAGES = {"watch","ore","heat","spin","dispatch","load",
        "steady","shortage","quiet","restart","rush","handover"};
    // Bits in physical process order: mill, furnace, extractor, centrifuge, sorting.
    private static final int[] JOBS = {0,1,3,11,31,31,31,30,0,9,31,0};
    private static final int[] DEMAND = {36,62,78,86,92,106,106,76,32,80,104,36};
    private static final int[] X = {-3,3,-9,9,15,-15};
    private final int[] made = new int[3];
    private ServerLevel level;
    private final Governed[] engines=new Governed[6];
    private final AbstractProcessingMachineBlockEntity[] line=new AbstractProcessingMachineBlockEntity[30];
    private final Container[] bins=new Container[6];
    private int shipped;
    record Probe(int tick,int running,int powder,int iron,int flint,int lithium,int coal,double load,int mill,int heat,int extract,int spin,int sort) {}
    private ShiftScene() { super("shift"); }
    static void run() {
        int[] samples=new int[144];
        for(int i=0;i<samples.length;i++) samples[i]=90+i*100;
        new ShiftScene().record(14400,samples);
    }

    @Override void place(ServerLevel world) {
        level=world;
        for(int x=-4;x<=4;x++) for(int z=2;z<=8;z++) for(int y=0;y<=4;y++)
            if(Math.abs(x)==4||z==2||z==8||y==4) {
                var wall=z==2 && Math.abs(x)<=3 && y<=2 ? Blocks.GLASS : Blocks.OAK_PLANKS;
                level.setBlock(new BlockPos(x,-60+y,z),wall.defaultBlockState(),2);
            }
        world.players().getFirst().teleportTo(world,.5,-60,4.5,180,0);
        var blocks=java.util.List.of(mio_icif_blocks.DIESEL_GENERATOR.get(),mio_icif_blocks.POWDER_ELC.get(),
            mio_icif_blocks.FURNACE_ELC.get(),mio_icif_blocks.EXTRACTOR_ELC.get(),
            mio_icif_blocks.CENTRIFUGE_ELC.get(),mio_icif_blocks.SORTER_ELC.get());
        for(int b=0;b<6;b++) {
            int cx=X[b], height=b==2?11:b==5?5:7;
            var wall=b==5?Blocks.OAK_PLANKS:b==3?Blocks.BRICKS:Blocks.STONE;
            for(int x=-3;x<=3;x++) for(int z=-11;z<=0;z++) for(int y=0;y<=height;y++) {
                if(z==0 && Math.abs(x)<=1 && y<3) continue;
                if(Math.abs(x)==3 || z==-11 || z==0 || y==height)
                    level.setBlock(new BlockPos(cx+x,-60+y,z),wall.defaultBlockState(),2);
            }
            for(int k=0;k<6;k++) {
                var p=new BlockPos(cx+(k%3-1),-60,-4-k/3*2);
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
        int stage=Math.clamp(t/1200,0,11);
        if(t>=0 && t<14400 && t%1200==0) begin(STAGES[stage],t);
        double load=0;
        int[] working=new int[5];
        int live=0, powder=0, iron=0, flint=0, lithium=0, coal=0;
        if(t>=0) {
            for(var e:engines) {
                if(e.getFuelTank().getFluidAmount()<200)
                    e.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(),800),EXECUTE);
                e.getEnergyStorage().useEnergy(DEMAND[stage],false);
                load+=e.getEngine().load();
                if(e.getEngine().lastOutput()>0) live++;
            }
            for(int i=0;i<line.length;i++) {
                var m=line[i];
                int bit=1 << (i/6);
                boolean fed=(JOBS[stage] & bit)!=0 &&
                    (stage>0 && (JOBS[stage-1] & bit)!=0 || t%1200 >= (i%6)*31);
                int slot=i>=18?mio_icif_centrifuge_elc.INPUT_SLOT:0;
                if(fed && i<24 && m.getItemHandler().getStackInSlot(slot).isEmpty())
                    m.getItemHandler().insertItem(slot,
                    new ItemStack(switch(i/6) {
                        case 0 -> Items.IRON_ORE;
                        case 1 -> Items.RAW_IRON;
                        case 2 -> Items.GRAVEL;
                        default -> Items.QUARTZ;
                    }),false);
                supply(m,i>=18 && i<24?128:32);
                if(m instanceof mio_icif_sorter_elc sorter) {
                    if(fed && (t-i%6*31)%64==0) m.getItemHandler().insertItem(mio_icif_sorter_elc.BUFFER_SLOT_START,new ItemStack(Items.COAL,64),false);
                    var bin=bins[i%6];
                    if(t>0 && t%1200==0) { shipped+=bin.countItem(Items.COAL); bin.clearContent(); }
                    coal+=bin.countItem(Items.COAL);
                    if(sorter.acousticActivity()>0) {live++; working[4]++;}
                } else if(m instanceof mio_icif_centrifuge_elc c) {
                    if(c.isWorking()) {live++; working[3]++;}
                    lithium+=c.getOutputItem(0).getCount();
                } else if(m instanceof SingleInputMachineBlockEntity<?> single) {
                    if(single.isWorking()) {live++; working[i/6]++;}
                    if(t%100==0) made[i/6]+=m.getItemHandler().extractItem(single.outputSlot(),64,false).getCount();
                    int made=single.getOutputItem().getCount();
                    if(i<6) powder+=made;
                    else if(i<12) iron+=made;
                    else flint+=made;
                }
            }
        }
        return new Probe(t,live,powder+made[0],iron+made[1],flint+made[2],lithium,coal+shipped,
            load/6,working[0],working[1],working[2],working[3],working[4]);
    }

    @Override void verify(String phase,Probe p,String diag,Map<String,Float> voices) {
        var sounds=new TreeSet<String>();
        for(var s:Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet())
            if(s.getLocation().getNamespace().equals("mio_icif") && s.isLooping() && s.getVolume()>.005f)
                sounds.add(s.getLocation().getPath());
        LoggerFactory.getLogger("mio_icif/shift").info("mix={} loops={}",phase,sounds);
        check(p.running>=6 && p.load>0,phase+" power");
        if (p.tick%1200>950) {
            if (phase.equals("quiet") || phase.equals("handover")) check(p.running==6,phase+" idle");
            if (phase.equals("shortage")) check(p.mill==0 && p.heat>0,phase+" feed gap");
            if (phase.equals("restart")) check(p.mill>0 && p.spin>0,phase+" restart");
            if (phase.equals("steady")) check(p.running>=30,phase+" full");
        }
        check(!sounds.isEmpty() && value(diag,"targets")>0,phase+" audible");
        check(value(diag,"probes")<=2 && diag.contains("efx=on"),phase+" effects");
        if(phase.equals("handover")) check(p.coal>0 && p.powder>0 && p.iron>0 && p.flint>0 && p.lithium>0, "outputs");
    }
}
