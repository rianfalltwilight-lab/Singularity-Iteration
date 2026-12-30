// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class WorkshopFlowTest {
    @Test void noIdleSpamAndOneStop() {
        var f = new WorkshopFlow();
        assertFalse(f.update(0, 120));
        f.moved(600, 1000);
        assertFalse(f.update(1, 120));
        assertTrue(f.update(11, 120));
        assertEquals(.5, f.rate());
        f.moved(600, 1000);
        assertFalse(f.update(21, 120));
        assertTrue(f.update(31, 120));
        assertEquals(0, f.rate());
        assertFalse(f.update(41, 120));
    }
    @Test void thinDenseAndReplacement() {
        var f = new WorkshopFlow();
        var listener = new WorkshopFlow();
        f.moved(1200, 6000);
        f.update(0, 120);
        assertTrue(f.update(10, 120));
        assertTrue(listener.receiveDelta(f.delta(BlockPos.ZERO)));
        assertEquals(2, listener.medium());
        assertEquals(1, listener.rate());
        f.moved(1800, 20);
        assertTrue(f.update(20, 120));
        assertEquals(1, f.medium());
        assertEquals(1, f.rate());
        assertFalse(WorkshopThermal.boiler().receiveDelta(f.delta(BlockPos.ZERO)));
    }
}
