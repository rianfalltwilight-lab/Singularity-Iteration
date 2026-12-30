// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Fill the water outlet, then take one bucket. All intervening changes come from the machines. */
final class ReturnLabScene extends ProductionScene<ReturnLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/return_lab");
    private static final BlockPos TURBINE = new BlockPos(0, -60, -4), RETURN = TURBINE.west();
    private static final int[] SAMPLES = {95, 220, 325, 360, 460, 505, 665, 720, 835, 935, 1140, 1320, 1475};
    private static final int PRIME = 9800, ORES = 9, RATE = 80, DRAIN = 740, TARGET = 80_000;
    private mio_icif_steam_turbine turbine;
    private mio_icif_condenser condenser;
    private ElectricFurnaceBlockEntity furnace;
    private ServerPlayer listener;
    private int supplied, vented, accepted, drained, sample, fullAt, ventAt, recoveryAt, stoppedAt;
    private long drawn, delivered;
    private boolean invalid;

    record Probe(int tick, int flow, int vent, int rate, int tank, int water, int drained,
                 int iron, int supplied, int vented, int accepted, double eu, long battery, double spent,
                 int fullAt, int ventAt, int recoveryAt, int stoppedAt, boolean invalid) {}

    private ReturnLabScene() { super("return_lab"); }

    static void run() { new ReturnLabScene().record(1500, SAMPLES); }

    @Override void place(ServerLevel level) {
        listener = level.players().getFirst();
        move(20);
        level.setBlock(TURBINE, mio_icif_blocks.STEAM_TURBINE.get().defaultBlockState(), 3);
        level.setBlock(RETURN, mio_icif_blocks.CONDENSER.get().defaultBlockState(), 3);
        turbine = (mio_icif_steam_turbine)level.getBlockEntity(TURBINE);
        condenser = (mio_icif_condenser)level.getBlockEntity(RETURN);
        invalid = condenser.getDistilledTank().fill(new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), PRIME), EXECUTE) != PRIME;
        // Keep the auxiliary load beyond the 32-block listening radius at the outdoor blind station.
        BlockPos load = new BlockPos(8, -60, -14);
        level.setBlock(load, mio_icif_blocks.FURNACE_ELC.get().defaultBlockState(), 3);
        furnace = (ElectricFurnaceBlockEntity)level.getBlockEntity(load);
        for (int y = -60; y <= -55; y++) for (int x = -10; x <= 10; x++) {
            var stone = Blocks.STONE.defaultBlockState();
            level.setBlock(new BlockPos(x, y, 7), stone, 3);
            level.setBlock(new BlockPos(x, y, -8), stone, 3);
            level.setBlock(new BlockPos(x, y, -16), stone, 3);
            if (Math.abs(x) == 10)
                for (int z = -15; z < 7; z++) level.setBlock(new BlockPos(x, y, z), stone, 3);
        }
    }

    private void gate(boolean open) {
        for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
            listener.serverLevel().setBlock(new BlockPos(x, y, 7), (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
    }

    private void move(double z) {
        listener.teleportTo(listener.serverLevel(), .5, -60, z + .5, 180, 0);
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> begin("outside", t);
            case 100 -> input(furnace, furnace.inputSlot(), new ItemStack(Items.RAW_IRON, ORES));
            case 520 -> { begin("enter", t); gate(true); }
            case 630 -> begin("inside", t);
            case DRAIN -> {
                begin("drain", t);
                drained = condenser.getDistilledTank().drain(1000, EXECUTE).getAmount();
                if (drained != 1000) invalid = true;
            }
            case 960 -> begin("exit", t);
            case 1020 -> gate(false);
            case 1060 -> begin("revisit", t);
            case 1450 -> begin("quiet", t);
        }
        if ((t & 1) == 0) {
            if (t >= 520 && t <= 620) move((620 - t) * .2);
            if (t >= 960 && t <= 1060) move((t - 960) * .2);
        }

        int vent = turbine.getLastVented(), taken = turbine.getLastCondensed(), flow = vent + taken;
        int tank = condenser.getSteamTank().getFluidAmount(), water = condenser.getDistilledTank().getFluidAmount();
        int rate = condenser.acousticCondensation().rate();
        var steam = turbine.getFuelTank();
        boolean wasInvalid = invalid;
        vented += vent;
        accepted += taken;
        if (water == 10000 && fullAt == 0) { fullAt = t; begin("full", t); }
        if (vent > 0 && ventAt == 0) { ventAt = t; begin("vent", t); }
        if (t > DRAIN && taken > 0 && recoveryAt == 0) { recoveryAt = t; begin("recover", t); }
        if (flow != (t > 0 && stoppedAt == 0 ? RATE : 0) || supplied != vented + accepted + steam.getFluidAmount()
                || accepted != (water + drained - PRIME) * 100L + condenser.getReservedSteam() + tank
                || vent > 0 && (fullAt == 0 || recoveryAt > 0)) invalid = true;

        // A metered test battery transfers only EU already produced by the adjacent turbine.
        drawn += turbine.getEnergyStorage().useEnergy(64, false);
        double eu = drawn + turbine.exactEnergy().toDouble() + condenser.exactEnergy().toDouble();
        if (Math.abs(eu - .5 * vented - .8 * accepted) > .001) invalid = true;
        if (t >= 0 && accepted < TARGET && t < 1370) {
            supplied += steam.fill(new FluidStack(mio_icif_fluids.STEAM.get(), RATE), EXECUTE);
        } else if (t >= 0 && stoppedAt == 0) { stoppedAt = t; begin("stop", t); }
        if (!furnace.getInputItem().isEmpty()) delivered += supply(furnace, Math.min(6, drawn - delivered));
        long battery = drawn - delivered;
        double spent = delivered - furnace.exactEnergy().toDouble();
        var out = furnace.getOutputItem();
        int iron = out.getCount();
        if (turbine.isRemoved() || condenser.isRemoved() || furnace.isRemoved() || battery < 0 || spent < 0
                || !out.isEmpty() && !out.is(Items.IRON_INGOT)
                || iron + furnace.getInputItem().getCount() != (t >= 100 ? ORES : 0)) invalid = true;
        if (invalid && !wasInvalid)
            LOG.error("[return_lab] imbalance tick={} flow={} accepted={} vented={} tank={} water={} eu={} battery={}",
                t, flow, accepted, vented, tank, water, eu, battery);
        if (t >= 0 && t % 5 == 0)
            LOG.info("[return_lab] trace tick={} flow={} vent={} rate={} tank={} water={} drained={} iron={} eu={} battery={}",
                t, flow, vent, rate, tank, water, drained, iron, eu, battery);
        return new Probe(t, flow, vent, rate, tank, water, drained, iron, supplied, vented, accepted,
            eu, battery, spent, fullAt, ventAt, recoveryAt, stoppedAt, invalid);
    }

    @Override void verify(String phase, Probe s, String diag, Map<String, Float> voices) {
        int t = SAMPLES[sample++];
        String at = phase + "@" + t;
        boolean steady = t < 250 || t > DRAIN && t < 1365;
        boolean venting = t > 375 && t < DRAIN;
        boolean inside = t >= 630 && t < 960;
        check(s.tick >= t && s.tick <= t + 3 && !s.invalid, at + " timing or conservation");
        check(s.flow == (t < 1365 ? RATE : 0) && s.vent == (venting ? RATE : 0), at + " exhaust");
        check((s.rate > 0) == steady, at + " condensation");
        if (t == 325 || t == 360)
            check(s.water == 10000 && s.tank > 0 && s.tank < 10000 && s.vent == 0, at + " buffered steam");
        if (venting) check(s.water == 10000 && s.tank == 10000 && s.iron > 0, at + " saturation");
        var mc = Minecraft.getInstance();
        check(mc.level.getBlockEntity(TURBINE) instanceof mio_icif_steam_turbine turbine
            && turbine.acousticSteam().flow() == s.flow && turbine.acousticSteam().vented() == s.vent, at + " steam sync");
        check(mc.level.getBlockEntity(RETURN) instanceof mio_icif_condenser condenser
            && condenser.acousticCondensation().known() && condenser.acousticCondensation().active() == steady, at + " return sync");

        var loops = new TreeMap<String, Integer>();
        for (var sound : mc.getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (sound.isLooping() && sound.getVolume() > .005f && id.getNamespace().equals("mio_icif")
                    && id.getPath().startsWith("machine.")) loops.merge(id.getPath(), 1, Integer::sum);
        }
        LOG.info("[return_lab] check={} tick={} loops={}", phase, s.tick, loops);
        if (inside) {
            check(loops.containsKey("machine.loop.steam_turbine"), at + " turbine");
            check(loops.containsKey("machine.workshop.exhaust") == venting, at + " exhaust layer");
            check(loops.containsKey("machine.loop.fluid") == steady, at + " return layer");
        } else {
            var expected = new TreeMap<String, Integer>();
            if (s.flow > 0) expected.put("machine.workshop.horizon_" + (venting ? "vent" : "steam"), 1);
            if (steady) expected.put("machine.workshop.horizon_cool", 1);
            check(expected.equals(loops), at + " outside " + loops);
        }
        if (t == 1475) {
            check(s.ventAt - s.fullAt >= 100 && s.recoveryAt > DRAIN && s.recoveryAt <= DRAIN + 2
                && s.stoppedAt >= 1365 && s.stoppedAt <= 1366, at + " fault sequence");
            check(s.water == 9600 && s.drained == 1000 && s.tank == 0 && s.accepted == TARGET
                && s.supplied == s.vented + TARGET && s.iron == ORES && s.spent >= 300 * ORES
                && s.spent < 3800 && s.battery > 0, at + " final balance");
            check(heard("jam") == 0 && heard("bin") == 0, at + " false fault");
        }
    }
}
