// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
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

/** An isolated plant with a metered steam supply and a test battery. Only the turbine produces EU. */
final class PlantLabScene extends ProductionScene<PlantLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/plant_lab");
    private static final BlockPos TURBINE = new BlockPos(0, -60, -4);
    private static final int[] SAMPLES = {115, 255, 380, 445, 590, 755, 810, 975, 1040, 1230,
        1380, 1460, 1560, 1735, 1880, 1950, 2060};
    private static final int ORES = 11, RODS = 26;
    private mio_icif_steam_turbine turbine;
    private mio_icif_condenser condenser;
    private ElectricFurnaceBlockEntity furnace;
    private AdvancedMaceratorBlockEntity mill;
    private ServerPlayer listener;
    private int supplied, vented, recovered, powder, sample;
    private long drawn, toMill, toFurnace;
    private boolean invalid;

    record Probe(int tick, int flow, int vent, double back, int water, boolean heating, boolean grinding,
                 int iron, int powder, int steam, int vented, int recovered, double eu,
                 double battery, double smelting, double milling, boolean invalid) {}

    private PlantLabScene() { super("plant_lab"); }

    static void run() { new PlantLabScene().record(2080, SAMPLES); }

    @Override void place(ServerLevel level) {
        listener = level.players().getFirst();
        level.setBlock(TURBINE, mio_icif_blocks.STEAM_TURBINE.get().defaultBlockState(), 3);
        turbine = (mio_icif_steam_turbine)level.getBlockEntity(TURBINE);
        level.setBlock(TURBINE.west(7), mio_icif_blocks.FURNACE_ELC.get().defaultBlockState(), 3);
        furnace = (ElectricFurnaceBlockEntity)level.getBlockEntity(TURBINE.west(7));
        mill = CycloneScene.place(level, TURBINE.east(7));
        mill.setHoldSpeed(false);
        for (int y = -60; y <= -55; y++) {
            var stone = Blocks.STONE.defaultBlockState();
            for (int x = -13; x <= 13; x++) {
                if (Math.abs(x) > 1 || y > -58) level.setBlock(new BlockPos(x, y, 7), stone, 3);
                level.setBlock(new BlockPos(x, y, -8), stone, 3);
            }
            for (int z = -7; z <= 6; z++) {
                level.setBlock(new BlockPos(-13, y, z), stone, 3);
                level.setBlock(new BlockPos(13, y, z), stone, 3);
            }
        }
    }

    private void gate(boolean open) {
        for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
            listener.serverLevel().setBlock(new BlockPos(x, y, 7), (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
    }

    private void move(double x, double z) {
        listener.teleportTo(listener.serverLevel(), x + .5, -60, z + .5, 180, 0);
    }

    private void route(int t) {
        if ((t & 1) != 0) return;
        if (t >= 820 && t <= 920) move(0, (t - 820) * .2);
        if (t >= 1060 && t <= 1160) move(0, (1160 - t) * .2);
        if (t >= 1600 && t <= 1670) move((t - 1600) * .10, 0);
        if (t >= 1740 && t <= 1810) move((1810 - t) * .10, 0);
    }

    private static int feed(int t) {
        if (t < 0) return 0;
        if (t < 180) return 40;
        if (t < 1300) return 80;
        if (t < 1480) return 0;
        return t < 1980 ? 40 : 0;
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> begin("vent", t);
            case 180 -> begin("ramp", t);
            case 300 -> {
                begin("condenser", t);
                var at = TURBINE.west();
                var level = listener.serverLevel();
                level.setBlock(at, mio_icif_blocks.CONDENSER.get().defaultBlockState(), 3);
                condenser = (mio_icif_condenser) level.getBlockEntity(at);
            }
            case 480 -> {
                begin("furnace", t);
                input(furnace, furnace.inputSlot(), new ItemStack(Items.RAW_IRON, ORES));
            }
            case 640 -> {
                begin("mill", t);
                input(mill, mill.inputSlot(), new ItemStack(Items.BLAZE_ROD, RODS));
            }
            case 820 -> begin("exit", t);
            case 880 -> gate(false);
            case 920 -> begin("outside", t);
            case 1060 -> { begin("return", t); gate(true); }
            case 1180 -> begin("floor", t);
            case 1300 -> begin("cutoff", t);
            case 1480 -> begin("restart", t);
            case 1600 -> begin("aisle", t);
            case 1830 -> begin("tail", t);
            case 1980 -> begin("stop", t);
        }
        route(t);

        // The preceding server tick has already paid for the fuel and delivered its exhaust.
        boolean wasInvalid = invalid;
        int vent = turbine.getLastVented(), condensed = turbine.getLastCondensed();
        int flow = vent + condensed;
        vented += vent;
        recovered += condensed;
        var steam = turbine.getFuelTank();
        if (flow != feed(t - 1) || supplied != vented + recovered + steam.getFluidAmount()) invalid = true;
        int water = 0;
        double auxiliary = 0;
        if (condenser != null) {
            water = condenser.getDistilledTank().getFluidAmount();
            if (condenser.isRemoved() || recovered != water * 100L + condenser.getReservedSteam()
                    + condenser.getSteamTank().getFluidAmount()) invalid = true;
            auxiliary = condenser.exactEnergy().toDouble();
        }

        // Store withdrawals for both feeders, including the window when the turbine is off.
        // A ventless condenser needs no EU, but may accept a direct transfer into its own buffer.
        drawn += turbine.getEnergyStorage().useEnergy(64, false);
        double generated = drawn + turbine.exactEnergy().toDouble() + auxiliary;
        if (Math.abs(generated - .5 * vented - .8 * recovered) > .001) invalid = true;
        if (feed(t) > 0) supplied += steam.fill(new FluidStack(mio_icif_fluids.STEAM.get(), feed(t)), EXECUTE);
        if (!furnace.getInputItem().isEmpty()) toFurnace += supply(furnace, Math.min(6, drawn - toFurnace - toMill));
        if (!mill.getInputItem().isEmpty()) toMill += supply(mill, Math.min(24, drawn - toFurnace - toMill));
        double smelting = toFurnace - furnace.exactEnergy().toDouble();
        double milling = toMill - mill.exactEnergy().toDouble();
        long battery = drawn - toFurnace - toMill;
        var metal = furnace.getOutputItem();
        if (!mill.getOutputItem().isEmpty()) {
            var out = mill.getItemHandler().extractItem(mill.outputSlot(), 64, false);
            if (!out.is(Items.BLAZE_POWDER)) invalid = true;
            powder += out.getCount();
        }
        if (turbine.isRemoved() || mill.isRemoved() || furnace.isRemoved() || battery < 0
                || !metal.isEmpty() && !metal.is(Items.IRON_INGOT)
                || metal.getCount() + furnace.getInputItem().getCount() != (t >= 480 ? ORES : 0)
                || powder + 5 * mill.getInputItem().getCount() != (t >= 640 ? 5 * RODS : 0)) invalid = true;
        if (invalid && !wasInvalid)
            LOG.error("[plant_lab] first imbalance tick={} flow={} expected={} vented={} recovered={} water={} eu={} battery={} iron={} powder={}",
                t, flow, feed(t - 1), vented, recovered, water, generated, battery, metal.getCount(), powder);
        if (t >= 0 && t % 5 == 0)
            LOG.info("[plant_lab] trace tick={} flow={} vent={} back={} water={} furnace={} mill={} iron={} powder={} eu={}",
                t, flow, vent, turbine.backPressure(), water, furnace.isWorking() ? 1 : 0, mill.isWorking() ? 1 : 0,
                metal.getCount(), powder, generated);
        return new Probe(t, flow, vent, turbine.backPressure(), water, furnace.isWorking(), mill.isWorking(),
            metal.getCount(), powder, supplied, vented, recovered, generated, battery, smelting, milling, invalid);
    }

    @Override void verify(String phase, Probe s, String diag, Map<String, Float> voices) {
        int t = SAMPLES[sample++];
        String at = phase + "@" + t;
        check(s.tick >= t && s.tick <= t + 3 && !s.invalid, at + " timing or conservation");
        var mc = Minecraft.getInstance();
        if (mc.level.getBlockEntity(TURBINE) instanceof mio_icif_steam_turbine client) {
            var steam = client.acousticSteam();
            check(steam.known() && steam.active() == (s.flow > 0) && steam.flow() == s.flow
                && steam.vented() == s.vent && steam.condensed() == s.flow - s.vent, at + " steam sync");
        } else check(false, at + " turbine missing on client");

        Map<String, Integer> loops = new TreeMap<>();
        for (var sound : mc.getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (sound.isLooping() && sound.getVolume() > .005f && id.getNamespace().equals("mio_icif")
                    && id.getPath().startsWith("machine."))
                loops.merge(CycloneScene.category(id.getPath()), 1, Integer::sum);
        }
        LOG.info("[plant_lab] check={} tick={} loops={}", phase, s.tick, loops);
        check(loops.values().stream().allMatch(n -> n <= MachineSoundManager.MAX_PER_SOUND), at + " event budget");
        check(s.flow == feed(t - 1) && s.vent == (t < 300 ? s.flow : 0), at + " steam routing");
        if (s.flow > 0) check(Math.abs(s.back - (t < 300 ? 1 : .1)) < .001, at + " back pressure");
        if (t >= 445) check(s.water >= 100, at + " water recovery");
        if (t >= 755 && t <= 1560) check(s.heating && s.grinding, at + " load lost");
        if (t == 975 || t == 1040) {
            check(loops.keySet().stream().allMatch(CycloneScene::horizon)
                && loops.values().stream().mapToInt(Integer::intValue).sum() == 2, at + " exterior beds");
            return;
        }
        check(loops.containsKey("machine.loop.steam_turbine") == (s.flow > 0), at + " turbine");
        check(loops.containsKey("machine.workshop.exhaust") == (s.vent > 0), at + " exhaust");
        check(loops.containsKey("machine.loop.fluid") == (s.flow > s.vent), at + " condenser");
        check(loops.containsKey("machine.loop.electric_furnace") == s.heating, at + " furnace");
        check(loops.containsKey("machine.macerator.grind") == s.grinding, at + " mill load");
        if (t == 1380 || t == 1460)
            check(s.water == 800 && s.eu == 72400 && s.battery > 0, at + " production on stored EU");
        if (t >= 1880)
            check(!s.grinding && !s.heating && loops.containsKey("machine.macerator.rotor"), at + " coast");
        if (t == 2060) {
            check(s.steam == 116800 && s.vented == 16800 && s.recovered == 100000 && s.water == 1000,
                at + " steam balance");
            check(s.iron == ORES && s.powder == RODS * 5 && s.eu == 88400
                && s.milling == 480 * RODS && s.smelting >= 300 * ORES && s.smelting < 4200, at + " output");
            check(heard("jam") == 0 && heard("bin") == 0, at + " false fault");
        }
    }
}
