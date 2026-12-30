// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class WorkshopLiquidTest {
    @Test void baselineSilenceAndAbsence() {
        var t = new WorkshopLiquid();
        assertNull(t.sample(0, 2400, 16000));
        assertNotNull(t.sample(5, 3000, 16000));
        assertNull(t.sample(20, 3000, 16000));
        assertNull(t.sample(60, 8000, 16000));
        assertNull(t.sample(1, 0, 16000));
    }
    @Test void cavityAndDirection() {
        var t = new WorkshopLiquid();
        t.sample(0, 0, 16000);
        var low = t.sample(5, 200, 16000);
        var high = t.sample(10, 14000, 16000);
        assertTrue(high.pitch() > low.pitch() && high.volume() < low.volume());
        assertTrue(high.load() > low.load());
        assertEquals("machine.loop.tank_drain", t.sample(15, 12000, 16000).event());
    }
}
