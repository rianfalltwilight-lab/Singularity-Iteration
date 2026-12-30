// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static com.miophas.singularity_iteration.common.processing.ProcessStatus.*;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class CycloneTripTest {
    private final WorkshopTrip trip = new WorkshopTrip(WorkshopSignalPacket.CYCLONE_TRIP);

    @Test void aSwitchWhileConfirmingMustRearm() {
        spin(0, 12);
        trip.observe(12, false, OUTPUT_FULL);
        trip.disarm();
        for (int i = 13; i <= 80; i++) assertEquals(0, trip.observe(i, false, OUTPUT_FULL));
        assertEquals(0, trip.count());
        spin(81, 8);
        for (int i = 89; i < 93; i++) assertEquals(0, trip.observe(i, false, NO_POWER));
        assertEquals(256 | NO_POWER, trip.observe(93, false, NO_POWER));
    }

    @Test void independentObserversFilterOldDeltasAndOtherMachines() {
        byte[] kinds = {WorkshopSignalPacket.CYCLONE_TRIP, WorkshopSignalPacket.FORMER_TRIP,
            WorkshopSignalPacket.FAST_FORMER_TRIP, WorkshopSignalPacket.MILL_TRIP,
            WorkshopSignalPacket.PRESS_TRIP, WorkshopSignalPacket.HYDRAULIC_TRIP};
        for (byte kind : kinds) {
            var first = new WorkshopTrip(kind);
            var second = new WorkshopTrip(kind);
            var baseline = new WorkshopSignal.Former(true);
            var one = new WorkshopSignalPacket(BlockPos.ZERO, kind, 256 | NO_POWER);
            var two = new WorkshopSignalPacket(BlockPos.ZERO, kind, 512 | OUTPUT_FULL);
            assertFalse(baseline.receiveDelta(one));
            assertFalse(baseline.known());
            first.receive(one);
            assertEquals(0, second.received());
            first.receive(two);
            second.receive(two);
            first.receive(one);
            for (byte other : kinds) if (other != kind)
                first.receive(new WorkshopSignalPacket(BlockPos.ZERO, other, 768 | NO_POWER));
            assertEquals(two.sample(), first.received());
            assertEquals(first.received(), second.received());
        }
    }

    private void spin(int start, int duration) {
        for (int i = 0; i < duration; i++) assertEquals(0, trip.observe(start + i, true, RUNNING));
    }

    @Test void oneStableCauseAfterSustainedWork() {
        spin(0, 8);
        for (int i = 8; i < 12; i++) assertEquals(0, trip.observe(i, false, OUTPUT_FULL));
        assertEquals(OUTPUT_FULL, trip.observe(12, false, OUTPUT_FULL) & 255);
        for (int i = 13; i < 800; i++) assertEquals(0, trip.observe(i, false, NO_POWER));
        assertEquals(1, trip.count());
    }

    @Test void noAlarmOnStarvationControlStopCauseChangeOrTickGap() {
        int t = 0;
        for (int reason : new int[]{NO_INPUT, REDSTONE_OFF, NO_RECIPE, RUNNING, 999}) {
            spin(t, 12);
            t += 12;
            for (int i = 0; i < 10; i++) trip.observe(t++, false, reason);
        }
        spin(t, 10);
        trip.observe(t + 10, false, NO_POWER);
        for (int i = 11; i < 20; i++) trip.observe(t + i, false, OUTPUT_FULL);
        spin(t + 20, 10);
        for (int i = 31; i < 40; i++) trip.observe(t + i, false, NO_POWER);
        assertEquals(0, trip.count());
    }

    @Test void rapidInterruptionAndRecoveryAreBounded() {
        spin(0, 7);
        for (int i = 7; i < 20; i++) trip.observe(i, false, NO_POWER);
        assertEquals(0, trip.count());
        for (int t = 20; t < 120; t += 20) {
            spin(t, 15);
            for (int i = 15; i < 20; i++) trip.observe(t + i, false, NO_POWER);
        }
        assertEquals(2, trip.count());
    }

    @Test void onlyAcceptThisMachineAndKnownEvents() {
        long value = 256 + NO_POWER;
        trip.receive(new WorkshopSignalPacket(BlockPos.ZERO, WorkshopSignalPacket.DIESEL, value));
        trip.receive(new WorkshopSignalPacket(BlockPos.ZERO, WorkshopSignalPacket.CYCLONE_TRIP, -1));
        trip.receive(new WorkshopSignalPacket(BlockPos.ZERO, WorkshopSignalPacket.CYCLONE_TRIP, 256 + REDSTONE_OFF));
        assertEquals(0, trip.received());
        trip.receive(new WorkshopSignalPacket(BlockPos.ZERO, WorkshopSignalPacket.CYCLONE_TRIP, value));
        assertEquals(value, trip.received());
    }
}
