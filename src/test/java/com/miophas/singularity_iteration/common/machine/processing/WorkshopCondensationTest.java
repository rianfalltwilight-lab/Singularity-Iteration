// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class WorkshopCondensationTest {
    @Test void everyVentTierStaysActiveAcrossRealBatchBoundaries() {
        for (int vents = 0; vents <= 4; vents++) {
            var source = new WorkshopCondensation();
            int nominal = 100 + 100 * vents;
            int tick = 0;
            for (int batch = 0; batch < 3; batch++) {
                int left = 10_000;
                while (left > 0) {
                    int debit = Math.min(nominal, left);
                    source.update(tick++, debit);
                    left -= debit;
                    assertTrue(source.active());
                    if (left == 10_000 - 5 * nominal) {
                        assertEquals(nominal, source.rate());
                        assertEquals(nominal / 500., source.load());
                    }
                }
                int before = source.rate();
                source.update(tick++, -10_000);
                // The final 300 mB/t step only debits the remaining 100 mB.
                assertEquals(vents == 2 ? 260 : nominal, before);
                assertEquals(before, source.rate());
            }
        }
    }

    @Test void deliveriesAloneNeverStartAndPartialSupplyIsMeasured() {
        var source = new WorkshopCondensation();
        assertFalse(source.known());
        assertFalse(source.update(0, -10_000));
        assertTrue(source.known());
        assertFalse(source.active());
        assertTrue(source.update(1, 0));
        for (int t = 2; t < 102; t++) {
            // 120 mB delivered once every five ticks averages 24 mB/t.
            assertEquals(t == 6, source.update(t, t % 5 == 2 ? 120 : 0));
            assertTrue(source.active());
            if (t >= 6) assertEquals(24, source.rate());
        }
        assertTrue(source.update(102, 0));
        assertFalse(source.active());
        assertEquals(0, source.load());
        for (int t = 103; t < 120; t++) assertFalse(source.update(t, 0));
        assertTrue(source.update(120, 1));
        assertEquals(1, source.rate());
    }

    @Test void midWindowListenerGetsCorrectionEvenIfTheRateReturnsToBaseline() {
        var source = new WorkshopCondensation();
        var listener = new WorkshopCondensation();
        assertFalse(source.update(0, 80));
        assertTrue(source.update(1, 80));
        assertFalse(source.update(2, 180));
        var tag = new CompoundTag();
        source.state(new StateIO(StateIO.Pass.SEND, tag, null));
        listener.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
        assertEquals(113, listener.rate());
        for (int t = 3; t < 11; t++) assertFalse(source.update(t, 80));
        assertTrue(source.update(11, 80));
        var packet = source.delta(BlockPos.ZERO);
        assertFalse(WorkshopSteam.turbine().receiveDelta(packet));
        assertTrue(listener.receiveDelta(packet));
        assertEquals(80, listener.rate());
        for (int t = 12; t < 16; t++) assertFalse(source.update(t, 0));
        assertTrue(source.update(16, 0));
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertFalse(listener.active());
    }

    @Test void transientObservationIsAbsentFromWorldSavesAndOldServerTags() {
        var source = new WorkshopCondensation();
        source.update(0, 500);
        assertTrue(source.update(1, 500));
        var tag = new CompoundTag();
        source.state(new StateIO(StateIO.Pass.SAVE, tag, null));
        assertTrue(tag.isEmpty());
        var listener = new WorkshopCondensation();
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertEquals(1, listener.load());
        listener.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
        assertFalse(listener.known());
        assertFalse(listener.active());
    }
}
