// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import net.minecraft.world.level.block.entity.BlockEntity;

/** Actual accepted mB per pipe. Quantised ten-tick windows suppress balancing jitter. */
public final class WorkshopFlow extends WorkshopSignal {
    private long next = Long.MIN_VALUE, amount;
    private int viscosity;
    public WorkshopFlow() { super("si_flow", (byte)40); }

    public double rate() { return (sample() & 15) / 12.; }
    public int medium() { return (int)(sample() >> 4) & 3; }

    public void moved(int mb, int visc) {
        if (mb <= 0) return;
        amount += mb;
        viscosity = visc;
    }

    public void tick(BlockEntity machine, int rated) {
        if (update(machine.getLevel().getGameTime(), rated)) publish(machine);
    }

    boolean update(long now, int rated) {
        if (next == Long.MIN_VALUE) {
            if (amount == 0) return false;
            due(now, 0, false, false);
            next = now + 10;
        }
        if (now < next) return false;
        next = now + 10;
        int band = amount == 0 ? 0 : Math.clamp(Math.round(12. * amount / (10. * Math.max(1, rated))), 1, 12);
        int medium = viscosity > 2000 ? 2 : viscosity < 300 ? 1 : 0;
        long value = band == 0 ? 0 : band | (medium << 4);
        amount = 0;
        return due(now, value, (sample() == 0) != (value == 0), value != sent());
    }
}
