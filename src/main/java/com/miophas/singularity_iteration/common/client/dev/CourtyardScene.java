// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal.Governed;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/** Five production bays and an observation room. No direct playback or forced machine flags. */
final class CourtyardScene extends ProductionScene<CourtyardScene.Probe> {
    private ServerPlayer ear;
    private ServerLevel world;
    private AdvancedMaceratorBlockEntity mill;
    private mio_icif_washer_elc washer;
    private Governed engine;
    private mio_icif_QuantumGenerator field;
    private mio_icif_steam_turbine turbine;
    private mio_icif_condenser condenser;
    private int powder, steam, vented, accepted;
    private long electric;
    record Probe(int t, int powder, int washed, int water, double load, int steam, int vented, int accepted, long electric) {}
    private CourtyardScene() { super("courtyard"); }
    static void run() {
        new CourtyardScene().record(2590, 115,235,355,475,595,715,835,946,1110,1270,1410,1540,1660,1830,2000,2180,2420,2575);
    }
    private void put(int x,int y,int z,Block b) {
        world.setBlock(new BlockPos(x,-60+y,z),b.defaultBlockState(),3);
    }
    private void panel(Block b,int z) {
        for(int x=-4;x<=4;x++) for(int y=0;y<5;y++) put(x,y,z,b);
    }
    private void gate(int x,int z,Block b) {
        for(int i=-1;i<=1;i++) for(int y=0;y<3;y++) put(x+i,y,z,b);
    }
    @Override void place(ServerLevel level) {
        world=level;
        ear=level.players().getFirst();
        for(int c=-22;c<=22;c+=11) {
            for(int x=-5;x<=5;x++) for(int z=-10;z<=0;z++) for(int y=0;y<=5;y++) {
                if(y==5 || Math.abs(x)==5 || z==-10 || z==0)
                    put(c+x,y,z,y==5 && x==0 ? Blocks.SEA_LANTERN : Blocks.STONE);
            }
            gate(c,0,Blocks.AIR);
        }
        for(int x=-4;x<=4;x++) for(int z=14;z<=21;z++) for(int y=0;y<=4;y++)
            if(y==4 || Math.abs(x)==4 || z==14 || z==21)
                put(x,y,z,z==14 && y==1 ? Blocks.GLASS : Blocks.OAK_PLANKS);
        mill=CycloneScene.place(level,new BlockPos(-22,-60,-5));
        mill.setHoldSpeed(false);
        put(-11,0,-5,mio_icif_blocks.WASHER_ELC.get());
        washer=(mio_icif_washer_elc)level.getBlockEntity(new BlockPos(-11,-60,-5));
        put(0,0,-5,mio_icif_blocks.DIESEL_GENERATOR.get());
        engine=(Governed)level.getBlockEntity(new BlockPos(0,-60,-5));
        var store=engine.getEnergyStorage();
        store.generateEnergy(store.getCapacity()*88/100,false);
        put(11,0,-5,mio_icif_blocks.STEAM_TURBINE.get());
        put(10,0,-5,mio_icif_blocks.CONDENSER.get());
        turbine=(mio_icif_steam_turbine)level.getBlockEntity(new BlockPos(11,-60,-5));
        condenser=(mio_icif_condenser)level.getBlockEntity(new BlockPos(10,-60,-5));
        put(22,0,-5,mio_icif_blocks.QUANTUM_GENERATOR.get());
        field=(mio_icif_QuantumGenerator)level.getBlockEntity(new BlockPos(22,-60,-5));
        var q=field.getEnergyStorage();
        q.generateEnergy(q.getCapacity(),false);
        move(0,4);
    }
    private void move(double x,double z) { ear.teleportTo(world,x+.5,-60,z+.5,180,0); }
    private static final int[][] WALK={{840,0,4},{900,0,18},{975,0,18},{1050,0,4},
        {1160,-22,3},{1190,-22,-2},{1270,-22,-2},{1300,-22,3},{1360,-11,3},{1390,-11,-2},
        {1560,-11,-2},{1590,-11,3},{1650,0,3},{1680,0,-2},{1750,0,-2},{1780,0,3},
        {1840,11,3},{1870,11,-2},{2010,11,-2},{2040,11,3},{2100,22,3},{2130,22,-2},
        {2210,22,-2},{2240,22,3},{2350,0,3},{2425,0,18}};
    private void walk(int t) {
        if(t<840 || t%2!=0 || t>2425)return;
        for(int i=1;i<WALK.length;i++){
            var a=WALK[i-1];var b=WALK[i];
            if(t>b[0])continue;
            double f=(t-a[0])/(double)(b[0]-a[0]);
            move(a[1]+f*(b[1]-a[1]),a[2]+f*(b[2]-a[2]));
            return;
        }
    }
    @Override Probe step(int t) {
        switch(t) {
            case 0 -> {begin("start",t);engine.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(),1000),EXECUTE);}
            case 120 -> begin("open",t);
            case 240 -> {begin("glass",t);panel(Blocks.GLASS,0);}
            case 360 -> {begin("wood",t);panel(Blocks.OAK_PLANKS,0);}
            case 480 -> {begin("stone",t);panel(Blocks.STONE,0);}
            case 600 -> {begin("wool",t);panel(Blocks.WHITE_WOOL,0);}
            case 720 -> {begin("double",t);panel(Blocks.STONE,0);panel(Blocks.STONE,1);}
            case 840 -> {begin("yard",t);panel(Blocks.AIR,1);gate(0,0,Blocks.AIR);gate(0,14,Blocks.AIR);}
            case 900 -> {begin("home",t);gate(0,14,Blocks.GLASS);input(mill,mill.inputSlot(),new ItemStack(Items.BLAZE_ROD,32));}
            case 975 -> {begin("leave",t);gate(0,14,Blocks.AIR);}
            case 1120 -> begin("mill",t);
            case 1180 -> {input(washer,0,new ItemStack(mio_icif_resources.IRON_ORE_CRUSHED.get(),5));
                washer.getFluidHandler().fill(new FluidStack(Fluids.WATER,1000),EXECUTE);}
            case 1300 -> begin("wash",t);
            case 1450 -> {begin("cut",t);washer.getFluidHandler().drain(8000,EXECUTE);}
            case 1510 -> {begin("refill",t);washer.getFluidHandler().fill(new FluidStack(Fluids.WATER,5000),EXECUTE);}
            case 1600 -> begin("engine",t);
            case 1780 -> {begin("steam",t);condenser.getDistilledTank().fill(new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(),10000),EXECUTE);}
            case 1940 -> {begin("drain",t);condenser.getDistilledTank().drain(2000,EXECUTE);}
            case 2050 -> begin("field",t);
            case 2210 -> begin("return",t);
            case 2425 -> {begin("window",t);gate(0,14,Blocks.GLASS);}
        }
        walk(t);
        if(t>=0){
            if(engine.getFuelTank().getFluidAmount()<200)engine.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(),800),EXECUTE);
            engine.getEnergyStorage().useEnergy(t>=1660 && t<1730 ? 24 : 92,false);
        }
        if(t>=900){
            supply(mill,24);
            powder+=mill.getItemHandler().extractItem(mill.outputSlot(),64,false).getCount();
            if(t>=1180)supply(washer,16);
            electric+=field.getLastGenerated();
            field.getEnergyStorage().useEnergy(4096,false);
            vented+=turbine.getLastVented();
            accepted+=turbine.getLastCondensed();
            turbine.getEnergyStorage().useEnergy(64,false);
            steam+=turbine.getFuelTank().fill(new FluidStack(mio_icif_fluids.STEAM.get(),80),EXECUTE);
        }
        return new Probe(t,powder,washer.getOutputItem(0).getCount(),washer.getFluidAmount(),engine.getEngine().load(),steam,vented,accepted,electric);
    }
    @Override void verify(String phase,Probe p,String diag,Map<String,Float> voices){
        if(p.t>150 && p.t<840)check(p.load>0,"diesel load "+phase);
        if(p.t>2500)check(p.powder>0 && p.washed>0 && p.electric>0 && p.vented>0 && p.accepted>0
            && p.steam==p.vented+p.accepted+80,"production balance");
    }
}
