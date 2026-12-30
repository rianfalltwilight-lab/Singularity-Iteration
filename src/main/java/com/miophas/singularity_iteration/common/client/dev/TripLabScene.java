// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.processing.ProcessStatus.*;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MetalFormerMode;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Isolated feeders. Same mode and listener position for all three single-machine stops. */
final class TripLabScene extends ProductionScene<TripLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/trip_lab");
    private final mio_icif_metal_former_advanced[] row = new mio_icif_metal_former_advanced[3];
    private final mio_icif_metal_former_advanced[] batch = new mio_icif_metal_former_advanced[32];
    private final BlockPos[] batchPositions = new BlockPos[batch.length];
    private int in, out, collected, fed, previous = RUNNING;
    private long supplied;
    private boolean invalid;

    record Probe(int tick, int input, int stock, int wire, long stored, long cost, int reason,
                 int main, int left, int right, int trips, int batchTrips) {}

    private TripLabScene() { super("trip_lab"); }

    static void run() {
        new TripLabScene().record(2420, 110, 245, 375, 510, 630, 785, 1070, 1300, 1435,
            1535, 1650, 1800, 1910, 2030, 2210, 2360);
    }

    private mio_icif_metal_former_advanced install(ServerLevel level, int x, int z, int mode) {
        var p = new BlockPos(x, -60, z);
        level.setBlock(p, mio_icif_blocks.METAL_FORMER_ADVANCED.get().defaultBlockState(), 3);
        var machine = (mio_icif_metal_former_advanced)level.getBlockEntity(p);
        machine.setMode(MetalFormerMode.fromId(mode));
        return machine;
    }

    @Override void place(ServerLevel level) {
        var layout = mio_icif_metal_former_advanced.getOrCreateLayout();
        in = layout.getInputSlots()[0];
        out = layout.getOutputSlots()[0];
        row[0] = install(level, 0, -4, 1);
        row[1] = install(level, -6, -3, 1);
        row[2] = install(level, 6, -3, 1);
        for (int i = 0; i < batch.length; i++) {
            int x = (i % 4 + 3) * ((i & 8) == 0 ? -1 : 1);
            int z = (i / 4 % 2 + 6) * (i < 16 ? -1 : 1);
            batch[i] = install(level, x, z, 0);
            batchPositions[i] = batch[i].getBlockPos();
        }
    }

    private void plates(int i, int n) {
        if (!row[i].getItemHandler().getStackInSlot(in).isEmpty()) invalid = true;
        input(row[i], in, new ItemStack(mio_icif_resources.COPPER_PLATE.get(), n));
        fed += n;
    }

    // Carry one tick of reserve across item boundaries. Deliver the same total EU, draining
    // the reserve on the final paid tick, so only the intended side goes dark.
    private void power(int machine, int t, int start, int stop) {
        if (t >= start && t < stop - 1) supplied += supply(row[machine], t == start ? 100 : 50);
    }

    @Override Probe step(int t) {
        var center = row[0];
        switch (t) {
            case 0 -> { begin("normal", t); plates(0, 4); }
            case 300 -> { begin("run", t); plates(0, 7); }
            case 560 -> begin("restore", t);
            case 820 -> { begin("fill", t); plates(0, 13); }
            case 1360 -> {
                begin("clear", t);
                var stack = center.getItemHandler().extractItem(out, 64, false);
                if (stack.getCount() != 63 || !stack.is(mio_icif_blocks.WIRE_MV.get().asItem())) invalid = true;
                collected += stack.getCount();
            }
            case 1560 -> { begin("pair", t); plates(1, 12); plates(2, 12); }
            case 1720 -> begin("west", t);
            case 1860 -> begin("both", t);
            case 1960 -> begin("east", t);
            case 2100 -> begin("resume", t);
            case 2240 -> {
                begin("batch", t);
                for (var machine : batch) input(machine, in, new ItemStack(Items.COPPER_INGOT));
            }
            case 2260 -> begin("trip", t);
        }
        int reason = center.processStatus();
        if (t > 0 && t < 1500 && reason != previous) {
            if (t < 300 && reason == NO_INPUT) begin("empty", t);
            if (t < 560 && reason == NO_POWER && t >= 420) begin("outage", t);
            if (t >= 820 && reason == OUTPUT_FULL) begin("jam", t);
        }
        previous = reason;
        power(0, t, 0, 160);
        power(0, t, 300, 420);
        power(0, t, 560, 1500);
        power(1, t, 1560, 1720);
        power(1, t, 1860, 2200);
        power(2, t, 1560, 1960);
        power(2, t, 2100, 2200);
        int batchTrips = 0;
        if (t >= 2240) for (var machine : batch) {
            if (t < 2260) supply(machine, 50);
            batchTrips += machine.acousticTripCount();
            if (!machine.getItemHandler().getStackInSlot(out).isEmpty()) invalid = true;
        }
        int pending = 0, wire = collected, trips = 0;
        long stored = 0;
        for (var machine : row) {
            var bin = machine.getItemHandler().getStackInSlot(out);
            if (machine.isRemoved() || !bin.isEmpty() && !bin.is(mio_icif_blocks.WIRE_MV.get().asItem())) invalid = true;
            pending += machine.getItemHandler().getStackInSlot(in).getCount();
            wire += bin.getCount();
            stored += machine.getEnergyStorage().getAmount();
            trips += machine.acousticTripCount();
        }
        if ((fed - pending) * 3 != wire) invalid = true;
        var probe = new Probe(t, center.getItemHandler().getStackInSlot(in).getCount(),
            center.getItemHandler().getStackInSlot(out).getCount(), wire, center.getEnergyStorage().getAmount(),
            supplied - stored, reason, center.isWorking() ? 1 : 0, row[1].isWorking() ? 1 : 0,
            row[2].isWorking() ? 1 : 0, trips, batchTrips);
        if (t % 5 == 0) LOG.info("[trip_lab] trace {}", probe);
        return probe;
    }

    @Override void verify(String phase, Probe s, String diag, Map<String, Float> voices) {
        int t = s.tick;
        check(!invalid, phase + " item ledger");
        if (t < 1560) {
            boolean running = t < 160 || t >= 300 && t < 420 || t >= 560 && t < 720
                || t >= 820 && t < 1220 || t >= 1360 && t < 1480;
            check(s.main == (running ? 1 : 0), phase + " cutting state");
            if (running) check(!voices.isEmpty(), phase + " cutting sound");
            if (t >= 160 && t < 300)
                check(s.reason == NO_INPUT && s.input == 0 && s.wire == 12, "normal finish");
            if (t >= 420 && t < 560)
                check(s.reason == NO_POWER && s.stored == 0 && s.input == 4 && s.wire == 21, "energy stop");
            if (t >= 720 && t < 820) check(s.wire == 33 && s.input == 0, "restore");
            if (t >= 1220 && t < 1360)
                check(s.reason == OUTPUT_FULL && s.stock == 63 && s.input == 3, "full at 63");
            if (t >= 1480) check(s.wire == 72 && s.cost == 48000, "single ledger");
        } else if (t < 2180) {
            check(s.left == (t >= 1720 && t < 1860 ? 0 : 1), phase + " west state");
            check(s.right == (t >= 1960 && t < 2100 ? 0 : 1), phase + " east state");
        } else check(s.wire == 144 && s.cost == 96000, "combined ledger");
        int outage = (t >= 500 ? 1 : 0) + (t >= 1800 ? 1 : 0) + (t >= 2030 ? 1 : 0);
        int jam = t >= 1300 ? 1 : 0;
        check(s.trips == outage + jam && heard("jam") == jam && heard("bin") == 0, phase + " trip causes");
        if (t < 2240) {
            check(heard("release") == outage, phase + " release count");
            if (t >= 2210) WorkshopMetrics.begin("batch32");
        } else {
            WorkshopMetrics.end();
            int received = 0;
            for (var pos : batchPositions) {
                if (Minecraft.getInstance().level.getBlockEntity(pos) instanceof mio_icif_metal_former_advanced be
                        && be.acousticTrip() == (256 | NO_POWER)) received++;
            }
            LOG.info("[trip_lab] batch events={} delivered={} audible={}", s.batchTrips, received, heard("release") - outage);
            check(s.batchTrips == 32 && received == 32 && heard("release") > outage && heard("release") <= outage + 2, "batch limit");
        }
    }
}
