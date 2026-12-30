// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class CycloneMixTest {
    @Test void lossOfFeedDropsOnlyTheGrinderAndSoftensTheBed() {
        var working = CycloneMix.at(1, .5, .5, 5, WorkshopPath.CLEAR);
        var holding = CycloneMix.at(1, .5, 0, 5, WorkshopPath.CLEAR);
        assertTrue(working.grind() > 0 && working.ambient() > holding.ambient());
        assertEquals(0, holding.grind());
        assertEquals(working.rotor(), holding.rotor());
        assertEquals(working.rotorPitch(), holding.rotorPitch());
        assertTrue(holding.ambient() > 0);
    }

    @Test void smoothRunUpWithinPitchRangeAndCompleteStop() {
        var last = CycloneMix.at(1, 0, 0, 5, WorkshopPath.CLEAR);
        assertEquals(0, last.rotor() + last.grind() + last.ambient());
        for (int i = 1; i <= 400; i++) {
            double v = i / 400.0;
            var mix = CycloneMix.at(1, v, v, 5, WorkshopPath.CLEAR);
            assertTrue(mix.rotor() > last.rotor() && mix.grind() > last.grind());
            assertTrue(mix.rotorPitch() >= .5 && mix.rotorPitch() <= 2);
            assertTrue(i == 1 || mix.rotorPitch() > last.rotorPitch());
            last = mix;
        }
        assertEquals(1, last.rotorPitch() * .56, .00001);
    }

    @Test void distantBanksBecomeAmbienceWithBoundedDensity() {
        var far = CycloneMix.at(8, 1, 1, 23, WorkshopPath.CLEAR);
        assertEquals(0, far.rotor() + far.grind());
        assertTrue(far.ambient() > 0);
        assertEquals(far, CycloneMix.at(2048, 1, 1, 23, WorkshopPath.CLEAR));
        assertEquals(0, CycloneMix.at(8, 1, 1, 32, WorkshopPath.CLEAR).ambient());
    }

    @Test void wallsPreferTheBedOverTheMechanism() {
        var wall = new WorkshopPath(1, 1, null, 0, WorkshopMaterial.STONE, .8, .9, .4);
        var solid = new WorkshopPath(1, 2, null, 0, WorkshopMaterial.STONE, .8, .9, .4);
        var open = CycloneMix.at(1, 1, 1, 5, WorkshopPath.CLEAR);
        var one = CycloneMix.at(1, 1, 1, 5, wall);
        var two = CycloneMix.at(1, 1, 1, 5, solid);
        assertTrue(open.grind() > one.grind() && one.grind() > two.grind());
        assertTrue(one.ambient() > two.ambient());
        assertTrue(two.ambient() / one.ambient() > two.grind() / one.grind());
    }
}
