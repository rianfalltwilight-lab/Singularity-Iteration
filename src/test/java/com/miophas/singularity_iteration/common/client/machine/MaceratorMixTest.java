// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MaceratorMixTest {
    @Test void nearMachineAndBank() {
        var one = MaceratorMix.at(1, 2, 0);
        var eight = MaceratorMix.at(8, 2, 0);
        assertTrue(one.near() > .5);
        assertEquals(0f, one.group());
        assertEquals(0f, one.ambient());
        assertTrue(eight.near() > 0 && eight.group() > eight.near());
        assertEquals(eight, MaceratorMix.at(500, 2, 0));
    }

    @Test void closedDoorAndOutside() {
        var open = MaceratorMix.at(8, 8, 0);
        var closed = MaceratorMix.at(8, 8, 1);
        assertTrue(open.near() > closed.near() && open.group() > closed.group());
        assertTrue(closed.ambient() > open.ambient());
        var outside = MaceratorMix.at(8, 28, 1);
        assertEquals(0f, outside.group());
        assertEquals(0f, outside.near());
        assertEquals(.23, outside.ambient(), .01);
        assertTrue(outside.ambient() > MaceratorMix.at(1, 28, 1).ambient());
        assertEquals(MaceratorMix.SILENCE, MaceratorMix.at(0, 2, 0));
        assertEquals(MaceratorMix.SILENCE, MaceratorMix.at(8, 32, 1));
    }

    @Test void continuousDistanceEnvelope() {
        for (int n : new int[]{1, 2, 8, 84}) for (int b = 0; b <= 3; b++) {
            var previous = MaceratorMix.at(n, 0, b / 3.0);
            for (int i = 1; i <= 3300; i++) {
                var current = MaceratorMix.at(n, i / 100.0, b / 3.0);
                assertEquals(previous.near(), current.near(), .005);
                assertEquals(previous.group(), current.group(), .005);
                assertEquals(previous.ambient(), current.ambient(), .005);
                previous = current;
            }
        }
    }
}
