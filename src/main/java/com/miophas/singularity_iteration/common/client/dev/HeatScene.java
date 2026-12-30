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

final class HeatScene extends ProductionScene<HeatScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/heat");
    private static final BlockPos AT = new BlockPos(0, -60, -4);
    private mio_icif_steam_turbine turbine;
    private mio_icif_steam_generator boiler;
    private mio_icif_condenser condenser;
    private ElectricFurnaceBlockEntity furnace;
    private ServerLevel level;
    private int produced, vented, recovered, up, down;
    private long drawn, paid;
    private boolean invalid;
    private volatile int tick = -60;
    private final java.util.Set<Object> heard = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    record Probe(int tick, float heat, int valve, int steam, int vent, int cond, int tank,
                 double temp, int iron, int water, int produced, int vented, int recovered, double eu, boolean invalid) {}

    private HeatScene() { super("heat"); }

    static void run() {
        var s = new HeatScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> s.listen());
        s.record(1890, -12, 158, 363, 561, 713, 880, 1050, 1210, 1400, 1660, 1880);
    }

    private void listen() {
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (!id.getNamespace().equals("mio_icif") || sound.getVolume() <= .005f) continue;
            String name = id.getPath();
            if (!name.equals("machine.workshop.expand") && !name.equals("machine.workshop.contract")) continue;
            if (!heard.add(sound)) continue;
            if (name.endsWith("expand")) up++; else down++;
            LOG.info("[heat] heard={} tick={} gain={}", name, tick, sound.getVolume());
        }
    }

    @Override void place(ServerLevel world) {
        level = world;
        level.setBlock(AT, mio_icif_blocks.STEAM_TURBINE.get().defaultBlockState(), 3);
        turbine = (mio_icif_steam_turbine)level.getBlockEntity(AT);
        level.setBlock(AT.west(), mio_icif_blocks.STEAM_GENERATOR.get().defaultBlockState(), 3);
        boiler = (mio_icif_steam_generator)level.getBlockEntity(AT.west());
        boiler.setInputMB(1);
        boiler.setPressure(44);
        boiler.getWaterTank().fill(new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), 2000), EXECUTE);
        level.setBlock(AT.east(4), mio_icif_blocks.FURNACE_ELC.get().defaultBlockState(), 3);
        furnace = (ElectricFurnaceBlockEntity)level.getBlockEntity(AT.east(4));
    }

    @Override Probe step(int t) {
        tick = t;
        if (t == 0) begin("warm", t);
        if (t == 270) begin("open", t);
        if (t == 460) {
            level.setBlock(AT.east(), mio_icif_blocks.CONDENSER.get().defaultBlockState(), 3);
            condenser = (mio_icif_condenser)level.getBlockEntity(AT.east());
            begin("closed", t);
        }
        if (t == 620) {
            boiler.setPressure(110);
            begin("reheat", t);
        }
        if (t == 720) {
            input(furnace, furnace.inputSlot(), new ItemStack(Items.RAW_IRON));
            begin("smelt", t);
        }
        if (t == 1040) begin("cut", t);
        if (t == 1160) begin("cool", t);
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
        if (t >= 0 && t < 1040 && buffer < 15000) {
            int bar = boiler.getPressure();
            int hu = boiler.getSystemHeat() < 100 + bar / 220f * 274 - .55f ? 1200 : (int)mio_icif_steam_generator.huPerMb(bar);
            boiler.getHeatStorageCapability(null).receiveHeat(hu, false);
        }
        var probe = new Probe(t, boiler.getSystemHeat(), boiler.getPressure(), steam, vent, cond, buffer,
            furnace.temperature(), furnace.getOutputItem().getCount(), water, produced, vented, recovered, eu, invalid);
        if (t % 5 == 0) LOG.info("[heat] trace={}", probe);
        return probe;
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        check(!p.invalid, "balance " + p.tick);
        boolean hiss = voices.getOrDefault("exhaust", 0f) > .005f;
        if (phase.equals("open")) check(p.vent > 0 && hiss, "open");
        if (phase.equals("closed") || phase.equals("smelt")) check(p.cond > 0 && !hiss, "return");
        if (phase.equals("reheat")) check(p.steam == 0 && p.valve == 110, "valve");
        if (phase.equals("cool")) check(p.iron == 1 && !hiss && p.steam == 0 && p.tank == 0, "coast");
        if (p.tick >= 1880) check(up > 0 && down >= 2 && p.temp > 20 && p.temp < 400, "thermal events");
    }
}
