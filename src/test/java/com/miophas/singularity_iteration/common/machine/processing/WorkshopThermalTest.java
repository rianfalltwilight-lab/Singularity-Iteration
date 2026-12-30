// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class WorkshopThermalTest {
    @Test void storedHeatAndUnpaidThroughputAreSilent() {
        var sensor = WorkshopThermal.induction();
        sensor.update(0, 1, 0, false, 1);
        assertTrue(sensor.known());
        assertFalse(sensor.active());
        assertEquals(0, sensor.load());
        assertEquals(1, sensor.heat());
        sensor.update(1, 1, .01, false, 1);
        assertTrue(sensor.active());
        assertTrue(sensor.load() > 0 && sensor.load() <= .2);
        sensor.update(2, .5, 1, false, 1);
        assertEquals(.2, sensor.load());
        sensor.update(3, .5, .5, true, .5);
        assertEquals(.65, sensor.load());
        assertEquals(.5, sensor.heat());
        sensor.update(4, 2, 2, true, 2);
        assertEquals(1, sensor.load());
        assertEquals(1, sensor.heat());
    }

    @Test void deliveredSteamAndStopAreEdgesEvenAtUnchangedTemperature() {
        var boiler = WorkshopThermal.boiler();
        var listener = WorkshopThermal.boiler();
        assertFalse(boiler.update(0, .25, .5, false, 0));
        assertTrue(boiler.update(1, .25, .5, false, 0));
        assertTrue(listener.receiveDelta(boiler.delta(BlockPos.ZERO)));
        assertEquals(.1, listener.load());
        assertFalse(boiler.update(2, .25, .5, true, .5));
        assertTrue(boiler.update(6, .25, .5, true, .5));
        var packet = boiler.delta(BlockPos.ZERO);
        assertFalse(WorkshopThermal.induction().receiveDelta(packet));
        assertFalse(WorkshopThermal.furnace().receiveDelta(packet));
        assertFalse(new WorkshopSignal.Thermal().receiveDelta(packet));
        assertTrue(listener.receiveDelta(packet));
        assertEquals(.65, listener.load());
        assertFalse(boiler.update(7, .25, 0, false, 0));
        assertTrue(boiler.update(11, .25, 0, false, 0));
        assertTrue(listener.receiveDelta(boiler.delta(BlockPos.ZERO)));
        assertFalse(listener.active());
        assertEquals(.25, listener.heat());
    }

    @Test void aHotFurnaceDoesNotLeaveALateListenerRunning() {
        var furnace = WorkshopThermal.furnace();
        var client = WorkshopThermal.furnace();
        furnace.update(0, .9, 1, true, 1);
        furnace.update(1, .9, 1, true, 1);
        assertTrue(client.receiveDelta(furnace.delta(BlockPos.ZERO)));
        assertEquals(1, client.load());
        assertFalse(furnace.update(2, .9, 0, false, 0));
        var tag = new CompoundTag();
        furnace.state(new StateIO(StateIO.Pass.SAVE, tag, null));
        assertTrue(tag.isEmpty());
        furnace.state(new StateIO(StateIO.Pass.SEND, tag, null));
        client.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
        assertTrue(client.known());
        assertEquals(.9, client.heat());
        assertFalse(client.active());
        client.state(new StateIO(StateIO.Pass.RECEIVE, new CompoundTag(), null));
        assertFalse(client.known());
        assertTrue(furnace.update(6, .9, 0, false, 0));
    }

    @Test void continuousHeatCurvesAreQuantisedAndIdleCoolingIsSparse() {
        var furnace = WorkshopThermal.furnace();
        int previous = -10, warm = 0, cold = 0;
        for (int t = 0; t <= 3000; t++) {
            boolean paid = t < 1000;
            double heat = paid ? t / 1000.0 : (3000 - t) / 2000.0;
            if (furnace.update(t, heat, paid ? 1 : 0, false, 0)) {
                assertTrue(t - previous >= 5);
                previous = t;
                if (paid) warm++; else cold++;
            }
        }
        assertTrue(warm > 0 && warm <= 42);
        assertTrue(cold > 0 && cold <= 12);
        assertFalse(furnace.active());
        assertEquals(0, furnace.heat());
        assertFalse(furnace.update(4000, 0, 0, false, 0));
    }

    @Test void valveOnlyWithDeliveredSteamAndNoSaveData() {
        var b = WorkshopThermal.boiler();
        var old = WorkshopThermal.boiler();
        b.update(0, .4, 1, false, 0, 220);
        assertEquals(0, b.steamSetting());
        b.update(10, .4, 1, true, .1, 110);
        old.update(10, .4, 1, true, .1);
        assertEquals(110, b.steamSetting());
        assertEquals(old.sample(), b.sample() & 4095);
        var listener = WorkshopThermal.boiler();
        assertTrue(listener.receiveDelta(b.delta(BlockPos.ZERO)));
        assertEquals(110, listener.steamSetting());
        var save = new CompoundTag();
        b.state(new StateIO(StateIO.Pass.SAVE, save, null));
        assertTrue(save.isEmpty());
        b.update(20, .4, 0, false, 0, 110);
        assertFalse(b.active());
        assertEquals(0, b.steamSetting());
    }
}
