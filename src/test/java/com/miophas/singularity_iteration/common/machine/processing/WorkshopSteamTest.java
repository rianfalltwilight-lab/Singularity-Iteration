// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class WorkshopSteamTest {
    @Test void wholeFuelUnitJitterIsQuietButAStableSmallChangeArrives() {
        var source = WorkshopSteam.turbine();
        assertFalse(source.update(0, true, 120, 120));
        assertTrue(source.update(1, true, 130, 130));
        for (int t = 2; t <= 100; t++) {
            int amount = t % 5 == 0 ? 120 : 130;
            assertFalse(source.update(t, true, amount, amount));
        }
        assertEquals(120, source.flow());
        var listener = WorkshopSteam.turbine();
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertEquals(130, listener.flow());
        assertEquals(1, listener.load());
        assertEquals(1, listener.vent());
        for (int t = 101; t < 109; t++) assertFalse(source.update(t, true, 120, 120));
        assertTrue(source.update(109, true, 120, 120));
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertEquals(120, listener.flow());
        assertFalse(source.update(200, true, 120, 120));
    }

    @Test void ventRouteChangesAndStopsSendTheirTrailingState() {
        var source = WorkshopSteam.turbine();
        var listener = WorkshopSteam.turbine();
        source.update(0, true, 80, 80);
        assertTrue(source.update(1, true, 80, 80));
        for (int t = 2; t < 6; t++) assertFalse(source.update(t, true, 80, 0));
        assertTrue(source.update(6, true, 80, 0));
        var delta = source.delta(BlockPos.ZERO);
        assertFalse(WorkshopSteam.reactor().receiveDelta(delta));
        assertFalse(WorkshopSignal.Engine.semifluid().receiveDelta(delta));
        assertTrue(listener.receiveDelta(delta));
        assertTrue(listener.active());
        assertEquals(80, listener.condensed());
        assertEquals(0, listener.vented());
        assertEquals(.625, listener.load());

        assertFalse(source.update(7, true, 80, 1));
        assertTrue(source.update(11, true, 80, 1));
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertEquals(79, listener.condensed());
        assertEquals(1.0 / 80, listener.vent());
        assertFalse(source.update(12, false, 80, 1));
        assertTrue(source.update(16, false, 80, 1));
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertFalse(listener.active());
        assertEquals(0, listener.flow());
        assertEquals(0, listener.vent());
    }

    @Test void shortBurstsDoNotLeaveLateListenersRunning() {
        var source = WorkshopSteam.turbine();
        var listener = WorkshopSteam.turbine();
        source.update(0, false, 0, 0);
        assertTrue(source.update(1, false, 0, 0));
        assertFalse(source.update(2, true, 40, 90));
        var tag = new CompoundTag();
        source.state(new StateIO(StateIO.Pass.SEND, tag, null));
        listener.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
        assertTrue(listener.active());
        assertEquals(40, listener.vented());
        assertEquals(0, listener.condensed());
        assertFalse(source.update(3, false, 0, 0));
        assertTrue(source.update(6, false, 0, 0));
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertFalse(listener.active());
        assertFalse(source.update(20, false, 0, 0));
    }

    @Test void aListenerEnteringDuringAFlowSpikeGetsTheSettledReading() {
        var source = WorkshopSteam.turbine();
        var listener = WorkshopSteam.turbine();
        source.update(0, true, 40, 40);
        assertTrue(source.update(1, true, 40, 40));
        assertFalse(source.update(2, true, 80, 80));
        var tag = new CompoundTag();
        source.state(new StateIO(StateIO.Pass.SEND, tag, null));
        listener.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
        assertEquals(80, listener.flow());
        for (int t = 3; t < 12; t++) assertFalse(source.update(t, true, 40, 40));
        assertTrue(source.update(12, true, 40, 40));
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertEquals(40, listener.flow());
        assertFalse(source.update(30, true, 40, 40));
    }

    @Test void reactorKeepsTheWholeCycleAndDistinguishesHeatFromSteam() {
        var source = WorkshopSteam.reactor();
        var listener = WorkshopSteam.reactor();
        source.update(0, true, 128_000, 0);
        assertTrue(source.update(1, true, 128_000, 0));
        assertTrue(listener.receiveDelta(source.delta(BlockPos.ZERO)));
        assertEquals(128_000, listener.flow());
        assertEquals(1, listener.load());
        assertEquals(0, listener.condensed());
        assertTrue(source.update(21, true, 1280, 0));
        assertEquals(.5, source.load());
        assertTrue(source.update(41, true, 0, 0));
        assertTrue(source.active());
        assertEquals(0, source.load());
        assertTrue(source.update(61, false, 0, 0));
        assertFalse(source.active());
    }
}
