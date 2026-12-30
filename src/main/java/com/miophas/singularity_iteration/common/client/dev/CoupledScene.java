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

/** The partition stays fixed during source-room and listener-room controls. */
final class CoupledScene extends ProductionScene<CoupledScene.Probe> {
    private static final String[] STAGES = {"glass","soft","restore","low","high","solid","offset",
        "open","damped","reopen","stone","wood","enter","inside","leave","close"};
    private ServerLevel level;
    private Governed engine;
    record Probe(int tick, double load, double output) {}
    private CoupledScene() { super("coupled"); }
    static void run() {
        int[] samples = new int[STAGES.length];
        for (int i=0;i<samples.length;i++) samples[i]=190+i*100;
        new CoupledScene().record(100+100*STAGES.length,samples);
    }
    private void put(int x,int y,int z,BlockState state) {
        level.setBlock(new BlockPos(x,-60+y,z),state,2);
    }
    @Override void place(ServerLevel world) {
        level=world;
        move(4.5);
        build("glass");
        put(0,0,-6,mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState());
        engine=(Governed)world.getBlockEntity(new BlockPos(0,-60,-6));
        var store=engine.getEnergyStorage();
        store.generateEnergy(store.getCapacity()*88/100,false);
    }
    private void move(double z) {
        level.players().getFirst().teleportTo(level,.5,-60,z,180,0);
    }
    private void build(String phase) {
        boolean direct=switch(phase) {
            case "open","damped","reopen","stone","wood","enter","inside","leave" -> true;
            default -> false;
        };
        int height=phase.equals("low") ? 4 : 12;
        var hall = phase.equals("soft") || phase.equals("damped") ? Blocks.WHITE_WOOL : Blocks.STONE;
        var booth = phase.equals("stone") ? Blocks.STONE : Blocks.OAK_PLANKS;
        for (int x=-9;x<=9;x++) for (int z=-15;z<=8;z++) for (int y=0;y<=12;y++) {
            if (z<0) {
                if (Math.abs(x)!=9 && z!=-15 && y!=4 && y!=12) continue;
                put(x,y,z,(y==height || y<height && (Math.abs(x)==9 || z==-15)
                    ? hall : Blocks.AIR).defaultBlockState());
            } else if (z==0) {
                var block = Blocks.STONE;
                if (y<2 && x==0 && !phase.equals("solid") && !phase.equals("offset"))
                    block=direct ? Blocks.AIR : Blocks.GLASS;
                if (y<2 && x==-2 && phase.equals("offset")) block=Blocks.AIR;
                put(x,y,z,block.defaultBlockState());
            } else if (Math.abs(x)<=4 && y<=4 && (Math.abs(x)==4 || z==8 || y==4))
                put(x,y,z,booth.defaultBlockState());
        }
    }
    @Override Probe step(int t) {
        if (t==0) begin("warmup",t);
        if (t>=100 && t<100*(STAGES.length+1) && t%100==0) {
            String name=STAGES[t/100-1];
            begin(name,t);
            build(name);
        }
        if (t>=1300 && t<=1360 && t%3==0) move(4.5-(t-1300)*7.0/60);
        if (t>=1500 && t<=1560 && t%3==0) move(-2.5+(t-1500)*7.0/60);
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
        check(value(diag,"sends")==2,phase+" dual returns");
        double rt=value(diag,"rt"), src=value(diag,"srcRt"), split=value(diag,"split");
        check(value(diag,"probes")<=2,phase+" budget");
        if (phase.equals("enter") || phase.equals("inside")) {
            check(rt>1.45 && split<.15,phase+" same space");
            return;
        }
        check(split>.85,phase+" boundary");
        if (phase.equals("soft") || phase.equals("damped")) check(src<1, phase+" absorbed");
        else if (phase.equals("low")) check(src<1.7 && src>1, phase+" low");
        else check(src>1.75,phase+" hall");
        if (phase.equals("offset")) check(value(diag,"bends")>0,phase+" side opening");
        else if (phase.equals("solid")) check(diag.contains("material=stone"),phase+" stone");
        else if (phase.equals("glass") || phase.equals("close"))
            check(diag.contains("material=glass"),phase+" glass");
        else if (phase.equals("open")) check(value(diag,"blocked")==0,phase+" direct");
    }
}
