// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser.BASE_CONDENSE_RATE;
import static com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser.VENT_BONUS;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Steam actually debited by the condenser, independent of turbine delivery and lamp persistence. */
public final class WorkshopCondensation extends WorkshopSignal {
    private static final byte CONDENSER = 22;
    private static final int RATED = BASE_CONDENSE_RATE + 4 * VENT_BONUS;
    private final int[] debits = new int[5];
    private int next, count, sum;
    private boolean dirty;

    public WorkshopCondensation() { super("si_condensation", CONDENSER); }

    public int rate() { return Math.clamp(sample(), 0, RATED); }
    public boolean active() { return rate() > 0; }
    /** Fraction of the four-vent ceiling, so installing a vent only changes the sound if more steam flows. */
    public double load() { return rate() / (double) RATED; }

    public void observe(BlockEntity machine, long creditDelta) {
        var level = machine.getLevel();
        if (level != null && update(level.getGameTime(), creditDelta)) publish(machine);
    }

    boolean update(long now, long creditDelta) {
        // A completed batch spends one tick delivering water. Hold the window across that handoff.
        // Failed transactions roll back to zero delta and age out just like an empty or blocked tank.
        if (creditDelta >= 0 && (creditDelta > 0 || sum > 0)) {
            int debit = Math.clamp(creditDelta, 0, RATED);
            sum += debit - debits[next];
            debits[next] = debit;
            next = (next + 1) % debits.length;
            count = sum == 0 ? 0 : Math.min(count + 1, debits.length);
        }
        int value = sum == 0 ? 0 : Math.max(1, (sum + count / 2) / count);
        // A chunk snapshot may have caught a brief change even if the rate has since returned to sent().
        dirty |= rate() != value;
        if (!due(now, value, active() != (value > 0), dirty)) return false;
        dirty = false;
        return true;
    }
}
