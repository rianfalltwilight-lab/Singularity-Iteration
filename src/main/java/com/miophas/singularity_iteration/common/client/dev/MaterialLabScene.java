// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal.Governed;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.fluids.FluidStack;

/** Fixed listener and real generator. Each construction remains in place for five seconds. */
final class MaterialLabScene extends ProductionScene<MaterialLabScene.Probe> {
    private ServerLevel level;
    private Governed engine;
    private static final String[] STAGES = {"open","glass","pane","oak","stone","wool","deep","obsidian",
        "copper","leaves","bottom","top","stairs","door","through","double","lining","back","openAgain"};
    record Probe(int tick, double load, double output) {}
    private MaterialLabScene() { super("materials"); }

    static void run() {
        int[] samples = new int[STAGES.length];
        for (int i=0; i<samples.length; i++) samples[i]=190+i*100;
        new MaterialLabScene().record(100+100*STAGES.length, samples);
    }
    private void put(int x,int y,int z,BlockState block) {
        level.setBlock(new BlockPos(x,-60+y,z),block,2);
    }
    @Override void place(ServerLevel world) {
        level=world;
        world.players().getFirst().teleportTo(world,.5,-60,4.5,180,0);
        for (int x=-5;x<=5;x++) for (int z=-9;z<=9;z++) for (int y=0;y<=5;y++)
            if (Math.abs(x)==5 || Math.abs(z)==9 || y==5)
                put(x,y,z,(y==5 && x==0 ? Blocks.SEA_LANTERN : Blocks.STONE).defaultBlockState());
        put(0,0,-5,mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState());
        engine=(Governed)world.getBlockEntity(new BlockPos(0,-60,-5));
        var store=engine.getEnergyStorage();
        store.generateEnergy(store.getCapacity()*88/100,false);
    }
    private void build(String stage) {
        var stone=Blocks.STONE.defaultBlockState();
        var air=Blocks.AIR.defaultBlockState();
        var wool=Blocks.WHITE_WOOL.defaultBlockState();
        var wall=switch(stage) {
            case "open","openAgain" -> air;
            case "oak" -> Blocks.OAK_PLANKS.defaultBlockState();
            case "wool","back" -> wool;
            case "deep" -> Blocks.DEEPSLATE.defaultBlockState();
            case "obsidian" -> Blocks.OBSIDIAN.defaultBlockState();
            case "leaves" -> Blocks.OAK_LEAVES.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true);
            case "copper" -> Blocks.COPPER_BLOCK.defaultBlockState();
            case "glass" -> Blocks.GLASS.defaultBlockState();
            default -> stone;
        };
        var extra=switch(stage) {
            case "lining" -> wool;
            case "double","back" -> stone;
            default -> air;
        };
        for(int x=-4;x<=4;x++) for(int y=0;y<5;y++) {
            put(x,y,0,wall);
            put(x,y,1,extra);
        }
        switch(stage) {
            case "bottom","top" -> put(0,1,0,Blocks.STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.TYPE, stage.equals("top") ? SlabType.TOP : SlabType.BOTTOM));
            case "stairs" -> put(0,1,0,Blocks.STONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING,Direction.NORTH));
            case "pane" -> put(0,1,0,Blocks.GLASS_PANE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.IronBarsBlock.EAST,true)
                .setValue(net.minecraft.world.level.block.IronBarsBlock.WEST,true));
            case "door","through" -> {
                var door=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH)
                    .setValue(DoorBlock.OPEN,stage.equals("through"));
                put(0,0,0,door.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER));
                put(0,1,0,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
            }
            default -> {}
        }
    }
    @Override Probe step(int t) {
        if (t==0) begin("warmup",t);
        if (t>=100 && t<2000 && t%100==0) {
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
        double blocked=value(diag,"blocked");
        switch(phase) {
            case "open","openAgain","through" -> check(blocked==0,phase+" aperture");
            case "bottom","top","leaves","door","pane" -> check(blocked>0 && blocked<1,phase+" section");
            case "lining","back","double" -> check(value(diag,"depth")==2,phase+" layers");
            case "stairs" -> check(blocked>0,phase+" steps");
            default -> check(blocked==1 && value(diag,"depth")==1,phase+" wall");
        }
    }
}
