// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal.Governed;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.fluids.FluidStack;

/** Two aligned rooms, a central partition and two side corridors. Fixed listener faces north. */
final class PassageScene extends ProductionScene<PassageScene.Probe> {
    private static final String[] STAGES = {"sealed","oneDoor","left","plug","reopen","both","right",
        "closed","window","direct","single","double","gap1","gap2","finalWall","returnLeft"};
    private ServerLevel level;
    private Governed engine;
    record Probe(int tick, double load, double output) {}
    private PassageScene() { super("passage"); }
    static void run() {
        int[] samples = new int[STAGES.length];
        for (int i=0;i<samples.length;i++) samples[i]=190+i*100;
        new PassageScene().record(100+100*STAGES.length,samples);
    }
    private void put(int x,int y,int z,BlockState state) {
        level.setBlock(new BlockPos(x,-60+y,z),state,2);
    }
    private void door(int side,int z,boolean open) {
        var d=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,side<0 ? Direction.WEST : Direction.EAST)
            .setValue(DoorBlock.OPEN,open);
        put(side*3,0,z,d.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER));
        put(side*3,1,z,d.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
    }
    @Override void place(ServerLevel world) {
        level=world;
        world.players().getFirst().teleportTo(world,.5,-60,5.5,180,0);
        for (int x=-5;x<=5;x++) for (int z=-9;z<=9;z++) for (int y=0;y<=5;y++)
            if (Math.abs(x)==5 || Math.abs(x)==3 || Math.abs(z)==9 || y==5)
                put(x,y,z,(y==5 && x==0 ? Blocks.SEA_LANTERN : Blocks.STONE).defaultBlockState());
        build("sealed");
        put(0,0,-5,mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState());
        engine=(Governed)world.getBlockEntity(new BlockPos(0,-60,-5));
        var store=engine.getEnergyStorage();
        store.generateEnergy(store.getCapacity()*88/100,false);
    }
    private void build(String phase) {
        boolean left = switch(phase) {
            case "left","plug","reopen","both","returnLeft" -> true;
            default -> false;
        };
        boolean right=phase.equals("right") || phase.equals("both");
        door(-1,5,left || phase.equals("oneDoor"));
        door(-1,-5,left);
        door(1,5,right);
        door(1,-5,right);
        var air=Blocks.AIR.defaultBlockState();
        var stone=Blocks.STONE.defaultBlockState();
        int second=switch(phase) {
            case "gap1" -> 2;
            case "gap2" -> 3;
            case "single" -> 0;
            default -> 1;
        };
        for (int y=0;y<5;y++) {
            put(-4,y,0,phase.equals("plug")?stone:air);
            for (int x=-2;x<=2;x++) for(int i=0;i<=3;i++) {
                boolean gap=phase.equals("direct") && x==0 && y<3
                    || phase.equals("window") && x>=1 && y<3;
                put(x,y,-i,!gap && (i==0 || i==second) ? stone : air);
            }
        }
    }
    @Override Probe step(int t) {
        if (t==0) begin("warmup",t);
        if (t>=100 && t<1700 && t%100==0) {
            String name=STAGES[t/100-1];
            begin(name,t);
            build(name);
        }
        if(t>=0) {
            if(engine.getFuelTank().getFluidAmount()<200)
                engine.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(),800),EXECUTE);
            engine.getEnergyStorage().useEnergy(92,false);
        }
        return new Probe(t,engine.getEngine().load(),engine.getEngine().lastOutput());
    }
    @Override void verify(String phase,Probe p,String diag,Map<String,Float> voices) {
        check(p.load>.74 && p.load<.81 && p.output>0,phase+" governor");
        check(diag.contains("efx=on") && !voices.isEmpty(),phase+" sound");
        int bends=(int)value(diag,"bends");
        double x=Double.NaN;
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet())
            if (s.getLocation().getPath().equals("machine.workshop.casing") && s.getVolume()>.005f) x=s.getX();
        check(Double.isFinite(x),phase+" casing");
        switch(phase) {
            case "left","reopen","both","returnLeft" -> check(bends==2 && x<-.5,phase+" left");
            case "right" -> check(bends==2 && x>1.5,phase+" right");
            case "window" -> check(bends==1 && x>1,phase+" opening");
            case "direct" -> check(bends==0 && value(diag,"blocked")==0,"direct");
            default -> check(bends==0 && value(diag,"blocked")==1 && Math.abs(x-.5)<.1,phase+" sealed");
        }
        double gap=phase.equals("gap1")?.5:phase.equals("gap2")?.75:0;
        check(Math.abs(value(diag,"gap")-gap)<.001,phase+" spacing");
    }
}
