// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/** Cache distinct cells encountered while joining machines. No world references survive a scan. */
final class WorkshopBarriers {
    static final int POLL = 256, NEW_CELLS = 1024;
    /** Bound cell reads per client scan, even if every production line plays a different recording.
     * Each multi-machine series retains one guaranteed slot. Unseen links stay closed until polled. */
    record Allowance(int poll, int fresh) {
        static final Allowance FULL = new Allowance(POLL, NEW_CELLS);
        static Allowance share(int size, int total, int groups) {
            if (size < 2) return new Allowance(0, 0);
            if (groups <= 1) return FULL;
            return new Allowance(1 + (POLL - groups) * size / total, 1 + (NEW_CELLS - groups) * size / total);
        }
    }

    private static final class Sample {
        final BlockPos pos;
        boolean blocked = true, used;
        Sample(BlockPos pos) { this.pos = pos; }
    }

    private final Map<BlockPos, Sample> byPos = new HashMap<>();
    private final ArrayDeque<Sample> watch = new ArrayDeque<>();
    private int remaining;

    void clear() {
        byPos.clear();
        watch.clear();
    }

    boolean refresh(Set<BlockPos> mills, Predicate<BlockPos> barrier, Allowance budget) {
        boolean changed = false;
        int limit = Math.min(budget.poll, watch.size());
        for (int i = 0; i < limit; i++) {
            Sample sample = watch.removeFirst();
            boolean blocked = !mills.contains(sample.pos) && barrier.test(sample.pos);
            changed |= sample.blocked != blocked;
            sample.blocked = blocked;
            watch.addLast(sample);
        }
        return changed;
    }

    void begin(Allowance budget) {
        remaining = budget.fresh;
        for (var sample : watch) sample.used = false;
    }

    void finish() {
        watch.removeIf(sample -> {
            if (sample.used) return false;
            byPos.remove(sample.pos);
            return true;
        });
    }

    private boolean blocked(BlockPos p, Predicate<BlockPos> barrier) {
        Sample sample = byPos.get(p);
        if (sample == null) {
            sample = new Sample(p);
            byPos.put(p, sample);
            if (remaining > 0) {
                remaining--;
                sample.blocked = barrier.test(p);
                watch.addLast(sample);
            } else {
                // A large sparse build may take several scans. Keep unknown links closed until polled.
                watch.addFirst(sample);
            }
        }
        sample.used = true;
        return sample.blocked;
    }

    /** Supercover traversal between block centres. At ties check every cell touched at the corner. */
    boolean connected(BlockPos from, BlockPos to, Set<BlockPos> mills, Predicate<BlockPos> barrier) {
        int x = from.getX(), y = from.getY(), z = from.getZ();
        int dx = to.getX() - x, dy = to.getY() - y, dz = to.getZ() - z;
        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1) return true;
        int sx = Integer.signum(dx), sy = Integer.signum(dy), sz = Integer.signum(dz);
        // Crossings occur at odd multiples of 1/(2*abs(delta)). Use one integer denominator.
        int unit = Math.max(1, Math.abs(dx)) * Math.max(1, Math.abs(dy)) * Math.max(1, Math.abs(dz));
        int ax = dx == 0 ? Integer.MAX_VALUE : unit / Math.abs(dx);
        int ay = dy == 0 ? Integer.MAX_VALUE : unit / Math.abs(dy);
        int az = dz == 0 ? Integer.MAX_VALUE : unit / Math.abs(dz);
        int tx = ax, ty = ay, tz = az;
        while (x != to.getX() || y != to.getY() || z != to.getZ()) {
            int next = Math.min(tx, Math.min(ty, tz));
            int axes = (tx == next ? 1 : 0) | (ty == next ? 2 : 0) | (tz == next ? 4 : 0);
            for (int mask = axes; mask != 0; mask = (mask - 1) & axes) {
                var cell = new BlockPos(x + ((mask & 1) != 0 ? sx : 0),
                    y + ((mask & 2) != 0 ? sy : 0), z + ((mask & 4) != 0 ? sz : 0));
                if (!mills.contains(cell) && blocked(cell, barrier)) return false;
            }
            if (tx == next) { x += sx; tx += 2 * ax; }
            if (ty == next) { y += sy; ty += 2 * ay; }
            if (tz == next) { z += sz; tz += 2 * az; }
        }
        return true;
    }
}
