// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import org.junit.jupiter.api.Test;

class WorkshopMixerTest {
    @Test void quietSpacesStayUntouched() {
        var mix = new WorkshopMixer();
        mix.add(Layer.ROTOR, .2f);
        mix.add(Layer.GRIND, .1f);
        mix.add(Layer.AMBIENT, .05f);
        mix.commit();
        for (var layer : Layer.values()) assertEquals(1f, mix.factor(layer));
    }

    @Test void noGainJumpWhenOneRowStops() {
        var mix = new WorkshopMixer();
        for (int i = 0; i < 2; i++) {
            mix.add(Layer.ROTOR, .6f);
            mix.add(Layer.GRIND, .63f);
        }
        mix.commit();
        double old = mix.factor(Layer.GRIND);
        for (int i = 0; i < 30; i++) {
            mix.add(Layer.GRIND, .3f);
            mix.commit();
            double now = mix.factor(Layer.GRIND);
            assertTrue(now >= old && now <= old * 1.04401);
            old = now;
        }
        assertEquals(1, old);
    }

    @Test void existingTotalPowerLimitSurvivesAllBusCombinations() {
        for (int bits = 1; bits < 64; bits++) {
            var mix = new WorkshopMixer();
            Layer[] layers = {Layer.GRIND,Layer.AMBIENT,Layer.ROTOR,Layer.CASING,Layer.CUT,Layer.PROCESS};
            for (int i=0; i<6; i++) if ((bits & 1<<i)!=0) mix.add(layers[i], .72f);
            mix.commit();
            double total = 0;
            for (int i=0; i<6; i++) if ((bits & 1<<i)!=0)
                total += Math.pow(.72 * mix.factor(layers[i]), 2);
            assertTrue(total <= .87*.87 + 1e-6);
        }
    }

    @Test void diagnosticAttenuatesDetailMoreThanTheRoom() {
        var mix = new WorkshopMixer();
        mix.interrupt();
        mix.add(Layer.PROCESS,.2f);
        mix.commit();
        assertTrue(mix.factor(Layer.GRIND)<mix.factor(Layer.ROTOR));
        assertTrue(mix.factor(Layer.ROTOR)<mix.factor(Layer.AMBIENT));
        mix.add(Layer.PROCESS,.2f);
        mix.commit();
        assertTrue(mix.factor(Layer.PROCESS)>.85f);
        mix.commit();
        assertEquals(1f,mix.factor(Layer.GRIND));
        mix.interrupt();
        mix.reset();
        mix.add(Layer.GRIND,.1f);
        mix.commit();
        assertEquals(1f,mix.factor(Layer.GRIND));
    }

    @Test void faultRetainsDistanceAndWallLossButNotUnboundedCountLoss() {
        float five = WorkshopMixer.cueGain(true,5,4,1);
        assertEquals(five, WorkshopMixer.cueGain(true,50,4,1));
        assertEquals(five/2, WorkshopMixer.cueGain(true,50,4,.5));
        assertEquals(0f, WorkshopMixer.cueGain(true,100,12,1));
        assertTrue(five>3*WorkshopMixer.cueGain(false,50,4,1));
    }
}
