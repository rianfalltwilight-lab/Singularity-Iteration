// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import static com.miophas.singularity_iteration.common.processing.ProcessStatus.OUTPUT_FULL;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MetalFormerMode;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Two MV formers and an independent mill. A two-plate feeder propagates actual warehouse backpressure. */
final class FactoryChainScene extends ProductionScene<FactoryChainScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/chain_lab");
    private static final int ORDER = 41, PLATE_STOCK = 57, WIRE_STOCK = 52, RODS = 48;
    private static final int[] SAMPLES = {75, 245, 405, 605, 680, 900, 1090, 1215, 1390, 1540, 1590,
        1730, 1890, 2130, 2290, 2440};
    private int sample;
    private mio_icif_diesel_generator engine;
    private IndependentTransformerBlockEntity relay;
    private AdvancedMaceratorBlockEntity mill;
    private mio_icif_metal_former_advanced roller, cutter;
    private BarrelBlockEntity warehouse, dispatch;
    private ServerPlayer player;
    private int in, out, moved, stored, collected;
    private int full = -1, cutJam = -1, rollJam = -1, resumed = -1, finished = -1;
    private double previous, sent, window;
    private boolean invalid;

    record Probe(int tick, double rpm, double flow, boolean rolling, boolean cutting, boolean milling,
                 int plates, int wire, int stored, int powder, int rollTrips, int cutTrips, double spent, int fuel) {}

    private FactoryChainScene() { super("chain_lab"); }

    static void run() {
        new FactoryChainScene().record(2460, SAMPLES);
    }

    @Override void place(ServerLevel level) {
        player = level.players().getFirst();
        var gen = new BlockPos(-12, -60, -5);
        level.setBlock(gen, mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState(), 3);
        engine = (mio_icif_diesel_generator) level.getBlockEntity(gen);
        engine.getEnergyStorage().generateEnergy(800000, false);
        previous = engine.exactEnergy().toDouble();
        for (int x = -11; x <= 11; x++) {
            var p = new BlockPos(x, -60, -5);
            if (x == -10) {
                level.setBlock(p, mio_icif_blocks.TRANSFORMER_MV_HV.get().defaultBlockState()
                    .setValue(DirectionalBlock.FACING, Direction.WEST), 3);
                relay = (IndependentTransformerBlockEntity) level.getBlockEntity(p);
            } else level.setBlock(p, mio_icif_blocks.SUPERCONDUCTING_CABLE.get().defaultBlockState(), 3);
        }
        var center = new BlockPos(0, -60, -4);
        roller = former(level, center.west(4), 0);
        cutter = former(level, center.east(4), 1);
        var layout = mio_icif_metal_former_advanced.getOrCreateLayout();
        in = layout.getInputSlots()[0];
        out = layout.getOutputSlots()[0];
        mill = CycloneScene.place(level, center.east(11));
        mill.setHoldSpeed(false);
        // Opening inventory, representing the previous shift. These 57 plates must still be accounted for at exit.
        input(roller, out, new ItemStack(mio_icif_resources.COPPER_PLATE.get(), PLATE_STOCK));
        warehouse = barrel(level, center.east(6));
        dispatch = barrel(level, center.east(6).north(2));
        for (int i = 0; i < 26; i++) warehouse.setItem(i, new ItemStack(Items.STONE, 64));
        warehouse.setItem(26, new ItemStack(mio_icif_blocks.WIRE_MV.get().asItem(), WIRE_STOCK));
        for (int y = -60; y <= -55; y++) {
            for (int x = -15; x <= 15; x++) {
                if (Math.abs(x) > 1 || y >= -57) level.setBlock(new BlockPos(x, y, 7), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(new BlockPos(x, y, -8), Blocks.STONE.defaultBlockState(), 3);
                if (x == 0 || Math.abs(x) == 8 || Math.abs(x) == 15)
                    for (int z = -7; z <= -2; z++) if (z != -5 || y != -60)
                        level.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        move(-12, 0);
    }

    private static mio_icif_metal_former_advanced former(ServerLevel level, BlockPos p, int mode) {
        level.setBlock(p, mio_icif_blocks.METAL_FORMER_ADVANCED.get().defaultBlockState(), 3);
        var machine = (mio_icif_metal_former_advanced) level.getBlockEntity(p);
        machine.setMode(MetalFormerMode.fromId(mode));
        return machine;
    }

    private static BarrelBlockEntity barrel(ServerLevel level, BlockPos p) {
        level.setBlock(p, Blocks.BARREL.defaultBlockState(), 3);
        return (BarrelBlockEntity) level.getBlockEntity(p);
    }

    private void move(double x, double z) {
        player.teleportTo(player.serverLevel(), x + .5, -60, z + .5, 180, 0);
    }

    private void gate(boolean open) {
        for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
            player.serverLevel().setBlock(new BlockPos(x, y, 7), (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
    }

    private void route(int t) {
        if ((t & 1) != 0) return;
        if (t >= 80 && t <= 200) move(-12 + (t - 80) * .10, 0);
        if (t >= 470 && t <= 570) move(0, (t - 470) * .20);
        if (t >= 700 && t <= 800) move(0, (800 - t) * .20);
        if (t >= 820 && t <= 920) move((t - 820) * .11, 0);
        if (t >= 955 && t <= 1055) move((1055 - t) * .11, 0);
        if (t >= 1810 && t <= 1930) move(-(t - 1810) * .10, 0);
        if (t >= 1980 && t <= 2100) move((t - 2100) * .10, 0);
        if (t >= 2260 && t <= 2410) move(0, (t - 2260) * .20);
    }

    /** The feeder has space for two plates in the cutter. It never inspects machine status or warehouse fullness. */
    private void transfer() {
        var items = cutter.getItemHandler();
        int room = Math.min(ORDER - moved, 2 - items.getStackInSlot(in).getCount());
        if (room > 0) {
            var batch = roller.getItemHandler().extractItem(out, room, false);
            if (!batch.isEmpty()) {
                moved += batch.getCount();
                if (!batch.is(mio_icif_resources.COPPER_PLATE.get()) || !items.insertItem(in, batch, false).isEmpty())
                    invalid = true;
            }
        }
        for (int i = 26; i >= 25 && !items.getStackInSlot(out).isEmpty(); i--) {
            ItemStack old = warehouse.getItem(i);
            if (!old.isEmpty() && !ItemStack.isSameItemSameComponents(old, items.getStackInSlot(out))) continue;
            int free = items.getStackInSlot(out).getMaxStackSize() - old.getCount();
            if (free <= 0) continue;
            var wire = items.extractItem(out, free, false);
            if (!wire.is(mio_icif_blocks.WIRE_MV.get().asItem())) invalid = true;
            stored += wire.getCount();
            warehouse.setItem(i, wire.copyWithCount(old.getCount() + wire.getCount()));
        }
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> {
                begin("power", t);
                engine.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 2000), EXECUTE);
            }
            case 40 -> { begin("mill", t); input(mill, 0, new ItemStack(Items.BLAZE_ROD, RODS)); }
            case 100 -> { begin("roll", t); input(roller, in, new ItemStack(Items.COPPER_INGOT, ORDER)); }
            case 140 -> begin("cut", t);
            case 470 -> begin("exit", t);
            case 530, 2320 -> gate(false);
            case 570 -> begin("outside", t);
            case 700 -> { begin("return", t); gate(true); }
            case 820 -> begin("neighbour", t);
            case 1055 -> begin("center", t);
            case 1600 -> {
                begin("dispatch", t);
                for (int i = 25; i <= 26; i++) dispatch.setItem(i, warehouse.removeItem(i, 64));
            }
            case 1810 -> begin("engine", t);
            case 2100 -> begin("finish", t);
            case 2260 -> begin("leave", t);
        }
        route(t);
        if (t >= 140) transfer();
        if (!mill.getOutputItem().isEmpty()) {
            var stack = mill.getItemHandler().extractItem(AdvancedMaceratorBlockEntity.OUTPUT_SLOT, 64, false);
            if (!stack.is(Items.BLAZE_POWDER)) invalid = true;
            collected += stack.getCount();
        }

        int plates = roller.getItemHandler().getStackInSlot(out).getCount();
        int wire = cutter.getItemHandler().getStackInSlot(out).getCount();
        if (full < 0 && stored == 64 - WIRE_STOCK) { full = t; begin("full", t); }
        if (cutJam < 0 && wire == 63 && cutter.processStatus() == OUTPUT_FULL) {
            cutJam = t;
            begin("cut_jam", t);
        }
        if (rollJam < 0 && plates == 64 && roller.processStatus() == OUTPUT_FULL) {
            rollJam = t;
            begin("roll_jam", t);
        }
        if (t > 1600 && resumed < 0 && roller.isWorking() && cutter.isWorking()) {
            resumed = t;
            begin("restart", t);
        }
        if (finished < 0 && stored == ORDER * 3) { finished = t; begin("delivered", t); }

        int remaining = roller.getItemHandler().getStackInSlot(in).getCount();
        int queued = cutter.getItemHandler().getStackInSlot(in).getCount();
        if (plates + moved + remaining != PLATE_STOCK + (t >= 100 ? ORDER : 0)
                || 3 * (moved - queued) != wire + stored || collected + mill.getInputItem().getCount() * 5 != (t >= 40 ? RODS * 5 : 0))
            invalid = true;
        var governor = engine.getEngine();
        double reserve = engine.exactEnergy().toDouble();
        double flow = previous + governor.lastOutput() - reserve;
        if (flow < -.001 || engine.isRemoved() || mill.isRemoved() || roller.isRemoved() || cutter.isRemoved()
                || relay.isRemoved() || warehouse.isRemoved() || dispatch.isRemoved()) invalid = true;
        previous = reserve;
        sent += flow;
        window += flow;
        double spent = sent - relay.storedEnergy() - mill.exactEnergy().toDouble()
            - roller.exactEnergy().toDouble() - cutter.exactEnergy().toDouble();
        if (t % 5 == 0) {
            LOG.info("[chain_lab] trace tick={} rpm={} sent={} roll={} cut={} mill={} plates={} wire={} stored={} powder={} spent={}",
                t, governor.rpm(), window / 5, roller.isWorking() ? 1 : 0, cutter.isWorking() ? 1 : 0, mill.isWorking() ? 1 : 0,
                plates, wire, stored, collected, spent);
            window = 0;
        }
        if (t == 2430) {
            int accounted = dispatch.getItem(26).getCount() + warehouse.getItem(25).getCount() + warehouse.getItem(26).getCount();
            if (accounted != WIRE_STOCK + ORDER * 3 || !dispatch.getItem(25).is(Items.STONE)) invalid = true;
        }
        return new Probe(t, governor.rpm(), flow, roller.isWorking(), cutter.isWorking(), mill.isWorking(), plates,
            wire, stored, collected, roller.acousticTripCount(), cutter.acousticTripCount(), spent, engine.getFuelTank().getFluidAmount());
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        // ProductionScene dispatches the first observed frame at or after each requested tick.
        int target = SAMPLES[sample++];
        check(p.tick >= target && p.tick <= target + 3, "expected tick " + target + ", observed " + p.tick);
        int beds = 0, grind = 0;
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!s.isLooping() || s.getVolume() <= .005f) continue;
            switch (CycloneScene.layer(s)) {
                case "ambient" -> beds++;
                case "grind" -> grind++;
            }
        }
        switch (target) {
            case 75 -> check(p.rpm > 0 && voices.containsKey("combustion"), "diesel");
            case 245, 405, 1090, 1730 -> {
                check(p.rolling && p.cutting && p.milling && voices.containsKey("roll") && voices.containsKey("cut"), phase + " production");
                if (target == 405) check(p.stored == 12 && p.wire > 0, "warehouse backpressure");
                if (target == 1730) check(p.stored > 75 && p.wire == 0, "warehouse cleared");
            }
            case 605, 680 -> check(p.rolling && p.cutting && p.milling && beds == 2 && grind == 0 && voices.isEmpty()
                && value(diag, "exterior") == 5, "exterior including the loaded transformer");
            case 900 -> check(p.milling && grind == 1 && p.powder > 0, "neighbouring mill");
            case 1215, 1390 -> check(p.rolling && !p.cutting && p.milling && p.wire == 63 && p.stored == 12 && p.cutTrips == 1
                && p.rollTrips == 0 && voices.containsKey("roll") && !voices.containsKey("cut"), "downstream stop");
            case 1540, 1590 -> check(!p.rolling && !p.cutting && p.milling && p.plates == 64 && p.wire == 63
                && p.cutTrips == 1 && p.rollTrips == 1 && grind == 1 && Math.abs(p.flow - 12) < .001, "mill only");
            case 1890 -> check(p.rpm > 0 && p.cutting && voices.containsKey("casing"), "engine after restart");
            case 2130 -> check(p.cutting && !p.rolling && p.stored > 105 && p.stored < ORDER * 3
                && p.plates >= PLATE_STOCK && p.plates < 64, "last plates");
            case 2290 -> check(!p.cutting && !p.rolling && p.stored == ORDER * 3, "order delivered");
            case 2440 -> {
                check(!invalid && full > 140 && full < cutJam && cutJam < rollJam && rollJam < 1600
                    && resumed > 1600 && resumed < finished && finished < 2260, "causal order and material balance");
                check(p.plates == PLATE_STOCK && p.stored == ORDER * 3 && p.powder == RODS * 5 && p.wire == 0, "final inventory");
                check(p.rollTrips == 1 && p.cutTrips == 1 && heard("jam") == 2, "diagnostic delivery");
                check(p.fuel > 0 && Math.abs(p.spent - (RODS * 480 + ORDER * 4000)) < .001, "energy balance");
                check(value(diag, "targets") == 0 && beds == 0 && voices.isEmpty(), "out of range");
            }
            default -> check(false, "unverified sample " + target);
        }
    }
}
