// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import net.minecraft.world.level.block.entity.BlockEntity;

/** Committed logistics moves and fermentation. No inventory, GUI or recipe data goes to the listener. */
public final class WorkshopActivity extends WorkshopSignal {
    public static final byte SORTER = 25, BUFFER = 26, DISTRIBUTOR = 27, BARREL = 28;
    public static final byte FLUID = 30, WEIGHTED_FLUID = 31, REGULATOR = 32;
    private static final int HOLD_TICKS = 12;
    private int tail;

    public WorkshopActivity(byte kind) {
        super("si_activity", kind);
    }

    public interface Source extends WorkshopSignalPacket.Receiver {
        WorkshopActivity workshopActivity();

        default double acousticActivity() { return workshopActivity().sample() == 1 ? 1 : 0; }

        @Override default void acceptAcousticSample(WorkshopSignalPacket packet) {
            if (packet.sample() <= 1) workshopActivity().receiveDelta(packet);
        }
    }

    /** Only completed transfers spin the motor. Hold across sparse client scans. */
    public void moved(int count) {
        moved(count, HOLD_TICKS);
    }

    /** A metered valve can run once per second. Keep a continuous stream between its scheduled transfers. */
    public void moved(int count, int interval) {
        if (count > 0) tail = Math.max(HOLD_TICKS, interval);
    }

    public void tick(BlockEntity machine) { observe(machine, false); }

    public void observe(BlockEntity machine, boolean brewing) {
        var level = machine.getLevel();
        if (level != null && update(level.getGameTime(), brewing)) publish(machine);
    }

    boolean update(long now, boolean brewing) {
        boolean active = brewing || tail > 0;
        if (tail > 0) tail--;
        if (!active && !known()) return false; // No baseline packet for untouched machines.
        long value = active ? 1 : 0;
        return due(now, value, value != sent(), false);
    }

    /** Menu selection and price refreshes are silent. A burst of writes yields one counter change. */
    public static final class PatternWrites extends WorkshopSignal {
        private static final byte PATTERN_WRITES = 29;
        private int commits;

        public PatternWrites() { super("si_pattern_writes", PATTERN_WRITES); }
        public void committed() { commits++; }
        public int operations() { return (int) sample(); }

        public void tick(BlockEntity machine) {
            var level = machine.getLevel();
            if (level != null && update(level.getGameTime())) publish(machine);
        }

        boolean update(long now) {
            if (commits == 0 && !known()) return false;
            long value = Integer.toUnsignedLong(commits);
            return due(now, value, value != sent(), false);
        }
    }
}
