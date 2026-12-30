// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.energy.EngineGovernor;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class EngineSignalTest {
    private static CompoundTag snapshot(WorkshopSignal.Engine engine, StateIO.Pass pass) {
        var tag = new CompoundTag();
        engine.state(new StateIO(pass, tag, null));
        return tag;
    }

    @Test void freshChunkCarriesCurrentReadingsWithoutSavingTheObserver() {
        var motor = new EngineGovernor(6);
        var server = WorkshopSignal.Engine.diesel();
        var client = WorkshopSignal.Engine.diesel();
        for (int t = 0; t < 9; t++) {
            motor.tick(0, 1000000, 120, 240, n -> n, v -> v);
            server.update(t, motor, 120);
        }
        assertTrue(snapshot(server, StateIO.Pass.SAVE).isEmpty());
        var tag = snapshot(server, StateIO.Pass.SEND);
        assertEquals(1, tag.size());
        client.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
        assertTrue(client.known());
        assertEquals(motor.rpm(), client.rpm(), .5);
        assertEquals(motor.load(), client.load(), .0005);
        assertEquals((motor.coolant() - 20) / 60, client.warmth(), .0005);
        assertEquals(motor.lastOutput() / 120, client.output(), .0005);
        client.state(new StateIO(StateIO.Pass.RECEIVE, new CompoundTag(), null));
        assertFalse(client.known());
        assertEquals(0, client.rpm());
    }

    @Test void deliveredPowerIsIndependentOfDemandAndTheLastFuelDrain() {
        var motor = new EngineGovernor(4);
        var source = WorkshopSignal.Engine.semifluid();
        for (int t = 0; t < 150; t++) {
            motor.tick(0, 32000, 32, 128, n -> n, v -> Math.min(2, v));
            source.update(t, motor, 32);
        }
        assertTrue(source.load() > .4);
        assertEquals(.0625, source.output());
        var delta = source.delta(BlockPos.ZERO);
        assertFalse(WorkshopSignal.Engine.diesel().receiveDelta(delta));
        assertFalse(WorkshopSignal.Engine.advancedSemifluid().receiveDelta(delta));
        assertFalse(new WorkshopSignal.Press().receiveDelta(delta));
        var client = WorkshopSignal.Engine.semifluid();
        assertTrue(client.receiveDelta(delta));
        assertEquals(.0625, client.output());
    }

    @Test void realGovernorSpoolsDownAndSendsNoCoolingTrafficAfterStopping() {
        var motor = new EngineGovernor(6);
        var server = WorkshopSignal.Engine.diesel();
        var client = WorkshopSignal.Engine.diesel();
        int previous = -10, packets = 0;
        for (int t = 0; t < 5000; t++) {
            double rated = t < 1600 ? 120 : 0;
            motor.tick(0, 1000000, rated, 240, n -> n, v -> v);
            if (server.update(t, motor, rated)) {
                assertTrue(t - previous >= 5);
                previous = t;
                packets++;
                assertTrue(client.receiveDelta(server.delta(BlockPos.ZERO)));
            }
            if (t == 1599) {
                assertTrue(client.rpm() > 1770 && client.output() > .95);
                assertTrue(client.warmth() > .93);
            }
            if (t == 1600) {
                assertEquals(0, client.output());
                assertTrue(client.rpm() > 1600 && client.load() > .9);
            }
        }
        assertEquals(0, client.rpm());
        assertTrue(previous < 1750);
        assertTrue(packets < 70);
    }

    @Test void aFullBufferStopsTheEngineAndTheRestartThresholdIsRespected() {
        var motor = new EngineGovernor(6);
        var server = WorkshopSignal.Engine.advancedSemifluid();
        var client = WorkshopSignal.Engine.advancedSemifluid();
        for (int t = 0; t < 420; t++) {
            int stored = t < 150 ? 0 : t < 160 ? 9800 : t < 400 ? 6000 : 5999;
            motor.tick(stored, 10000, 32, 160, n -> n, v -> v);
            if (server.update(t, motor, 32)) assertTrue(client.receiveDelta(server.delta(BlockPos.ZERO)));
            if (t == 149) assertTrue(client.output() > 0);
            if (t == 155) assertTrue(client.rpm() > 0 && client.output() == 0);
            if (t == 399) assertTrue(client.rpm() == 0 && client.output() == 0);
        }
        assertTrue(client.rpm() > 0 && client.output() > 0);
    }

    @Test void reserveDirectionUsesSpareBitsAndLeavesLegacyLanesAlone() {
        var motor = new EngineGovernor(6);
        var server = WorkshopSignal.Engine.diesel();
        var legacy = WorkshopSignal.Engine.diesel();
        var client = WorkshopSignal.Engine.diesel();
        for (int t = 0; t <= 200; t++) {
            motor.tick(0, 1000000, 120, 240, n -> n, v -> v);
            server.meter(t, 20000 - 60 * Math.min(t, 100) + 90 * Math.max(0, t-100), 120);
            server.update(t, motor, 120);
            legacy.update(t, motor, 120);
            assertEquals(legacy.sample(), server.sample() & ((1L << 44) - 1));
            assertEquals(0, legacy.discharge());
            if (t == 100) assertEquals(.5, server.discharge(), .01);
        }
        assertTrue(client.receiveDelta(server.delta(BlockPos.ZERO)));
        assertEquals(-.75, client.discharge(), .01);
        assertTrue(server.sample() >= 0);
        server.meter(220, 0, 120);
        server.update(220, motor, 120);
        assertEquals(0, server.discharge());
        server.meter(221, 20000, 0);
        server.update(221, motor, 0);
        assertEquals(0, server.discharge());
        assertEquals(0, server.output());
    }
}
