// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.LoggerFactory;

import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_fluid;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;

final class BreathScene extends ProductionScene<BreathScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/breath");
    private static final BlockPos AT = new BlockPos(-6, -60, -4);
    private mio_icif_steam_turbine turbine;
    private mio_icif_steam_generator boiler;
    private mio_icif_condenser condenser;
    private ElectricFurnaceBlockEntity furnace;
    private ServerLevel level;
    private int produced, vented, recovered;
    private long drawn, paid;
    private boolean invalid;
    private volatile int tick = -60;
    private record Line(mio_icif_pipe_fluid pipe, mio_icif_tank_entity tank) {
        int store() { return tank.getFluidTank().getFluidAmount(); }
        int feed(int mb, boolean hot) {
            return pipe.getFluidHandlerCapability(Direction.SOUTH).fill(new FluidStack(hot ? Fluids.LAVA : Fluids.WATER, mb), EXECUTE);
        }
        int draw(int mb) { return tank.getFluidTank().drain(mb, EXECUTE).getAmount(); }
        int packets() { return pipe.acousticFlow() == null ? 0 : pipe.acousticFlow().syncCount(); }
    }
    private static Line line(ServerLevel level, int x) {
        var at = new BlockPos(x, -60, -3);
        level.setBlock(at.north(), mio_icif_blocks.BRONZE_TANK.get().defaultBlockState(), 3);
        level.setBlock(at, mio_icif_blocks.FLUID_PIPE_BRONZE.get().defaultBlockState(), 3);
        var p = (mio_icif_pipe_fluid)level.getBlockEntity(at);
        p.unblockDirection(Direction.NORTH);
        p.unblockDirection(Direction.SOUTH);
        return new Line(p, (mio_icif_tank_entity)level.getBlockEntity(at.north()));
    }

    private ServerPlayer player;
    private AdvancedMaceratorBlockEntity mill;
    private Line service;
    private int powder, fed, used, lastStore;
    private double x, y, z;
    private int lastSample = -100;
    private static final BlockPos DOOR = new BlockPos(0,-57,6);
    record Probe(int tick, double x, double y, double z, float heat, int steam, int vent, int cond, int buffer,
                 int iron, int powder, int water, int flow, int produced, int vented, int recovered,
                 double eu, long battery, int fed, int used, int pipe, boolean invalid) {}
    private BreathScene() { super("breath"); }
    static void run() {
        var s = new BreathScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> s.listen());
        s.record(1900, -10, 160, 310, 515, 726, 900, 1060, 1250, 1390, 1500, 1620, 1770, 1880);
    }

    private void listen() {
        int t = tick;
        if (t < 0 || t - lastSample < 10) return;
        lastSample = t;
        var diag = MachineSoundManager.describe();
        LOG.info("[breath] mix={} hf={} overlap={} targets={} depth={} material={}", t,
            AcousticLabScene.field(diag,"hf"), AcousticLabScene.field(diag,"overlap"),
            AcousticLabScene.field(diag,"targets"), AcousticLabScene.field(diag,"depth"), AcousticLabScene.field(diag,"material"));
    }

    private void move(double px, double py, double pz) {
        x = px;
        y = py;
        z = pz;
        player.teleportTo(level, .5 + x, -60 + y, .5 + z, 180, 12);
    }

    private void build() {
        for (int i=-12;i<=13;i++) for (int k=-8;k<=11;k++) for (int h=0;h<=7;h++) {
            boolean shell = i==-12 || i==13 || k==-8 || k==11 || h==7;
            boolean room = Math.abs(i)<=4 && k>=6 && (h==2 || h>2 && (k==6 || Math.abs(i)==4));
            if (shell || room) {
                var block = room && k==6 && Math.abs(i)<4 && (h==3 || h==4 || h==5) ? Blocks.GLASS
                    : h==7 && k%4==0 && i%4==0 ? Blocks.SEA_LANTERN : Blocks.STONE_BRICKS;
                level.setBlock(new BlockPos(i,h-60,k), block.defaultBlockState(), 2);
            }
        }
        for (int i=0;i<3;i++) level.setBlock(new BlockPos(0,-60+i,3+i),
            Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH),2);
        var door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH).setValue(DoorBlock.OPEN,true);
        level.setBlock(DOOR,door,2);
        level.setBlock(DOOR.above(),door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
    }
    @Override void place(ServerLevel world) {
        level = world;
        player = level.players().getFirst();
        level.setDayTime(23000);
        build();
        move(-6,0,-1);
        service = line(level,9);
        mill = CycloneScene.place(level,AT.east(11));
        mill.setHoldSpeed(false);
        level.setBlock(AT, mio_icif_blocks.STEAM_TURBINE.get().defaultBlockState(), 3);
        turbine = (mio_icif_steam_turbine)level.getBlockEntity(AT);
        level.setBlock(AT.west(), mio_icif_blocks.STEAM_GENERATOR.get().defaultBlockState(), 3);
        boiler = (mio_icif_steam_generator)level.getBlockEntity(AT.west());
        boiler.setInputMB(1);
        boiler.setPressure(44);
        boiler.getWaterTank().fill(new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), 2000), EXECUTE);
        level.setBlock(AT.east(6), mio_icif_blocks.FURNACE_ELC.get().defaultBlockState(), 3);
        furnace = (ElectricFurnaceBlockEntity)level.getBlockEntity(AT.east(6));
    }


    @Override Probe step(int t) {
        tick = t;
        switch (t) {
            case 0 -> begin("warm",t);
            case 220 -> begin("steam",t);
            case 340 -> {
                begin("furnace",t);
                input(furnace,furnace.inputSlot(),new ItemStack(Items.RAW_IRON,32));
            }
            case 560 -> {
                begin("mill",t);
                input(mill,mill.inputSlot(),new ItemStack(Items.BLAZE_ROD,64));
            }
            case 780 -> begin("water",t);
            case 1020 -> begin("hall",t);
            case 1160 -> {
                begin("returnflow",t);
                level.setBlock(AT.east(),mio_icif_blocks.CONDENSER.get().defaultBlockState(),3);
                condenser = (mio_icif_condenser)level.getBlockEntity(AT.east());
            }
            case 1400 -> begin("stairs",t);
            case 1540 -> begin("open",t);
            case 1660 -> {
                begin("closed",t);
                ((DoorBlock)Blocks.OAK_DOOR).setOpen(null,level,level.getBlockState(DOOR),DOOR,false);
            }
        }
        if (t>=340 && t<=460) move(-6+(t-340)/20.,0,-1);
        if (t>=560 && t<=660) move((t-560)/20.,0,-1);
        if (t>=780 && t<=860) move(5+(t-780)/20.,0,-1);
        if (t>=1020 && t<=1160) move(9-(t-1020)/20.,0,-1);
        if (t>=1400 && t<=1440) move(2-(t-1400)/20.,0,-1);
        if (t>=1440 && t<=1540) {
            double pos = -1+(t-1440)*.09;
            move(0,Math.clamp(Math.ceil((pos-2.5)*2)/2,0,3),pos);
        }
        int delivered = service.store() - lastStore;
        if (t>=780) fed += service.feed(16,false);
        if (t>=1510) used += service.draw(16);
        lastStore = service.store();
        int waterPipe = service.pipe.getFluidAmount();
        if (fed != used + waterPipe + lastStore) invalid = true;
        int steam = boiler.getLastSteamOutput(), vent = turbine.getLastVented(), cond = turbine.getLastCondensed();
        produced += steam;
        vented += vent;
        recovered += cond;
        var tank = turbine.getFuelTank();
        var src = boiler.getSteamTank();
        int moved = tank.fill(src.getFluid().copy(), EXECUTE);
        src.drain(moved, EXECUTE);
        int buffer = src.getFluidAmount() + tank.getFluidAmount();
        int water = condenser == null ? 0 : condenser.getDistilledTank().getFluidAmount();
        drawn += turbine.getEnergyStorage().useEnergy(64, false);
        double eu = drawn + turbine.exactEnergy().toDouble() + (condenser == null ? 0 : condenser.exactEnergy().toDouble());
        if (!furnace.getInputItem().isEmpty()) paid += supply(furnace, Math.min(6, drawn - paid));
        if (produced != vented + recovered + buffer || paid > drawn || Math.abs(eu - .5 * vented - .8 * recovered) > .001
                || condenser != null && recovered != water * 100L + condenser.getReservedSteam() + condenser.getSteamTank().getFluidAmount())
            invalid = true;

        if (!mill.getInputItem().isEmpty()) paid += supply(mill,Math.min(24,drawn-paid));
        if (!mill.getOutputItem().isEmpty()) {
            var out = mill.getItemHandler().extractItem(mill.outputSlot(),64,false);
            if (!out.is(Items.BLAZE_POWDER)) invalid = true;
            powder += out.getCount();
        }
        int iron = furnace.getOutputItem().getCount();
        if (paid > drawn || powder+5*mill.getInputItem().getCount() != (t>=560 ? 320 : 0)
            || iron+furnace.getInputItem().getCount() != (t>=340 ? 32 : 0)) invalid = true;
        if (t >= 0 && buffer < 15500) {
            int bar = boiler.getPressure();
            int hu = boiler.getSystemHeat() < 100 + bar / 220f * 274 - .55f ? 1200 : (int)mio_icif_steam_generator.huPerMb(bar);
            boiler.getHeatStorageCapability(null).receiveHeat(hu, false);
        }

        var probe = new Probe(t,x,y,z,boiler.getSystemHeat(),steam,vent,cond,buffer,iron,powder,lastStore,delivered,
            produced,vented,recovered,eu,drawn-paid,fed,used,waterPipe,invalid);
        if (t%5==0) LOG.info("[breath] trace={}",probe);
        return probe;
    }

    @Override void verify(String phase, Probe p, String diag, Map<String,Float> voices) {
        check(!p.invalid,"conservation "+p.tick);
        if (p.tick>300) check(p.steam>0 && p.eu>0,"steam "+phase);
        if (p.tick>850) check(p.flow==16 && p.iron>0,"line "+phase);
        if (p.tick>1200) check(p.cond>0 && p.vent==0,"recovery "+phase);
        if (p.tick>1600) check(p.powder>0 && p.y==3 && p.z==8,"room "+phase);
        if (phase.equals("closed")) check(AcousticLabScene.value(diag,"depth")>0,"barrier");
    }
}
