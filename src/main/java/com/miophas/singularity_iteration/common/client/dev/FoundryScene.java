// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal.Governed;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

/** Constant governor, position and sightline. Only the shell and silent fittings change. */
final class FoundryScene extends ProductionScene<FoundryScene.Probe> {
    private static final String[] STAGES = {"yard","courtyard","low","hall","sparse","full",
        "cleared","wood","wool","stone","booth","oak","outside","returnHall"};
    private ServerLevel level;
    private Governed engine;
    record Probe(int tick, double load, double output) {}
    private FoundryScene() { super("foundry"); }
    static void run() {
        int[] samples = new int[STAGES.length];
        for (int i=0;i<samples.length;i++) samples[i]=190+i*100;
        new FoundryScene().record(100+100*STAGES.length,samples);
    }
    private void put(int x,int y,int z,BlockState state) {
        level.setBlock(new BlockPos(x,-60+y,z),state,2);
    }
    @Override void place(ServerLevel world) {
        level=world;
        put(0,0,-5,mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState());
        engine=(Governed)world.getBlockEntity(new BlockPos(0,-60,-5));
        var store=engine.getEnergyStorage();
        store.generateEnergy(store.getCapacity()*88/100,false);
    }
    private void build(String phase) {
        boolean outside = phase.equals("yard") || phase.equals("outside");
        boolean small = phase.equals("booth") || phase.equals("oak");
        int radius = small ? 6 : 10;
        int ceiling = small || phase.equals("low") ? 4 : 12;
        var wall = switch(phase) {
            case "wood","oak" -> Blocks.OAK_PLANKS;
            case "wool" -> Blocks.WHITE_WOOL;
            default -> Blocks.STONE;
        };
        for (int x=-10;x<=10;x++) for (int z=-10;z<=10;z++) {
            int r=Math.max(Math.abs(x),Math.abs(z));
            boolean rack = r == 3 && (x==0 || z==0 || Math.abs(x)==Math.abs(z)) && z>=0
                || r==3 && Math.abs(x)==3 && z==-3;
            for (int y=0;y<=12;y++) {
                if (r!=10 && r!=6 && y!=4 && y!=12 && !(rack && y<=1)) continue;
                boolean shell=!outside && (r==radius && y<=ceiling ||
                    y==ceiling && r<radius && !phase.equals("courtyard"));
                var block = shell ? wall : Blocks.AIR;
                if (rack && y<=1 && (phase.equals("full") || phase.equals("sparse") && z==0))
                    block=y==0 ? Blocks.IRON_BLOCK : Blocks.FURNACE;
                put(x,y,z,block.defaultBlockState());
            }
        }
    }
    @Override Probe step(int t) {
        if (t==0) begin("warmup",t);
        if (t>=100 && t<100*(STAGES.length+1) && t%100==0) {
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
        check(value(diag,"blocked")==0,phase+" sightline");
        double rt=value(diag,"rt"), fill=value(diag,"fill"), height=value(diag,"height");
        switch (phase) {
            case "yard","outside","courtyard" -> check(rt<.5, phase+" sky");
            case "low","booth","oak" -> check(height<.15 && rt<1.6, phase+" low roof");
            case "sparse" -> check(fill>.22 && fill<.4, phase+" racks");
            case "full" -> check(fill>.8 && rt<1.25, phase+" dense");
            case "wood" -> check(rt>1.4 && rt<1.95, phase+" wood");
            case "wool" -> check(rt<.85, phase+" wool");
            default -> check(rt>2 && fill<.1 && height>.95, phase+" empty");
        }
    }
}
