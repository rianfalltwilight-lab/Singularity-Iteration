// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import org.junit.jupiter.api.Test;

class WorkshopMotionTest {
    private static WorkshopMotion.Frame sample(long... keys) {
        var frame = new WorkshopMotion.Frame();
        for (long key : keys) frame.add(key, new WorkshopSource.Cyclone(1, true, false));
        return frame;
    }

    @Test void physicalKeysSurviveReorderingAndSeparateDimensions() {
        long a = WorkshopMotion.identity(1, 12, "MACHINE", "drill");
        long b = WorkshopMotion.identity(1, 13, "MACHINE", "drill");
        assertEquals(a, WorkshopMotion.identity(1, 12, "MACHINE", "drill"));
        assertNotEquals(a, b);
        assertNotEquals(a, WorkshopMotion.identity(2, 12, "MACHINE", "drill"));
        assertNotEquals(a, WorkshopMotion.identity(1, 12, "MACHINE", "pump"));
        var x = new WorkshopMotion();
        var y = new WorkshopMotion();
        x.update(sample(a,b), 0);
        y.update(sample(b,a), 2500);
        for (Layer layer : Layer.values()) {
            assertEquals(x.pitch(layer, 1), y.pitch(layer, 1));
            assertEquals(x.gain(layer, .5f), y.gain(layer, .5f));
        }
    }

    @Test void releaseAndReengagePreserveTheRotorWithoutInventingFeed() {
        var m = new WorkshopMotion();
        var unloaded = new WorkshopMotion.Frame();
        unloaded.add(1, new WorkshopSource.Cyclone(1, false, true));
        m.update(sample(1), 5);
        assertEquals(1, m.load());
        m.update(unloaded, 15);
        double held = m.load();
        assertTrue(held > 0 && held < 1);
        assertEquals(0f, m.gain(Layer.GRIND, 0));
        m.update(sample(1), 15);
        assertEquals(held, m.load());
        m.update(sample(1), 25);
        assertTrue(m.load() > held && m.load() < 1);
        m.update(unloaded, 100);
        assertEquals(0, m.load());
    }

    @Test void silenceAndReplacementDiscardHistory() {
        var m = new WorkshopMotion();
        m.update(sample(12345), 0);
        var empty = new WorkshopMotion.Frame();
        empty.add(124, new WorkshopSource.Mill(false));
        m.update(empty, 10);
        assertEquals(0, m.load());
        assertEquals(1f, m.pitch(Layer.ROTOR, 1));
        m.update(sample(25), 20);
        var fresh = new WorkshopMotion();
        fresh.update(sample(25), 0);
        assertEquals(fresh.pitch(Layer.ROTOR, 1), m.pitch(Layer.ROTOR, 1));
    }

    @Test void allLayersStayWithinLimitsAndKeepZeroGain() {
        for (long id : new long[]{0x7fff00007fffL, 0x800000008000L}) {
            var m = new WorkshopMotion();
            m.update(sample(id), 0);
            for (Layer layer : Layer.values()) {
                assertTrue(m.pitch(layer, .5f) >= .5f && m.pitch(layer, 2) <= 2);
                assertTrue(Math.abs(m.pitch(layer, 1)-1) < .03);
                assertEquals(0f, m.gain(layer, 0));
                assertTrue(Math.abs(m.gain(layer, 1)-1) < .10);
            }
        }
    }

    @Test void fallbackPowerStaysProportional() {
        var f = new WorkshopMotion.Frame();
        f.add(1, new WorkshopSource.Plant(WorkshopSource.Kind.DRIVE, "p", .5f, 1, .25, 0));
        f.add(2, new WorkshopSource.Engine(.8, .75, 1, 1, 4));
        f.add(3, new WorkshopSource.Mill(false));
        var m = new WorkshopMotion();
        m.update(f, 1);
        assertEquals(.5, m.load());
    }

    private static WorkshopMotion.Frame timed(int tick, boolean loaded, long... ids) {
        var f = new WorkshopMotion.Frame();
        for (long id : ids) f.add(id, new WorkshopSource.Cyclone(1, loaded, !loaded), tick);
        return f;
    }

    @Test void housingSurvivesJoinsButResetsAfterRest() {
        var m = new WorkshopMotion();
        m.update(timed(200, true, 65536), 0);
        assertEquals(1, m.casing());
        m.update(timed(210, true, 65536, 131072), 10);
        assertEquals(1, m.casing());
        m.update(new WorkshopMotion.Frame(), 20);
        assertEquals(0, m.bearing());
        m.update(timed(250, true, 131072), 30);
        assertEquals(2, m.casing());
        m.update(new WorkshopMotion.Frame(), 40);
        m.update(timed(888, true, 65536), 50);
        assertEquals(1, m.casing());
    }

    @Test void opposingBearingsCancelAndHoldRelaxes() {
        var a = new WorkshopMotion();
        var b = new WorkshopMotion();
        var pair = new WorkshopMotion();
        long key = 1L << 62;
        a.update(timed(0, true, key), 0);
        b.update(timed(0, false, key), 0);
        pair.update(timed(0, true, key, -key), 0);
        assertEquals(1, a.bearing(), 1e-8);
        assertEquals(.24, b.bearing(), 1e-8);
        assertEquals(0, pair.bearing(), 1e-8);
        assertEquals(0f, b.gain(Layer.GRIND, 0));
    }

    @Test void independentPhasesStayBoundedAndRepeatAcrossClients() {
        var a = new WorkshopMotion();
        var b = new WorkshopMotion();
        for (int t = 0; t < 24000; t += 10) {
            a.update(timed(t, true, 14544751, -51882419), t);
            b.update(timed(t, true, -51882419, 14544751), t + 700);
            assertEquals(a.bearing(), b.bearing(), 1e-8);
            assertEquals(a.casing(), b.casing());
            assertTrue(Math.abs(a.pitch(Layer.ROTOR, 1) - 1) < .03);
            assertTrue(Math.abs(a.gain(Layer.ROTOR, 1) - 1) < .10);
        }
    }
}
