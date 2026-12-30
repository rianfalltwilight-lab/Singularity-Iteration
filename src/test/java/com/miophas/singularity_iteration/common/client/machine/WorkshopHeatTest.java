// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Plant;
import org.junit.jupiter.api.Test;

class WorkshopHeatTest {
    private static Plant at(double heat, boolean on) {
        return new Plant(WorkshopSource.Kind.HOT, "furnace", .2f, 1, on ? 1 : 0, 0, heat);
    }
    @Test void noMemoryReplayOrUnpaidExpansion() {
        assertNull(at(.8, true).metalSince(at(-1, false)));
        assertNull(at(.8, false).metalSince(at(.1, false)));
        assertNull(at(.8, false).metalSince(at(.8, true)));
        assertNull(at(.45, true).metalSince(at(.65, true)));
        assertFalse(at(.9, false).active());
    }
    @Test void actualCoolingAndReheatCrossings() {
        assertEquals(Layer.EXPAND, at(.15, true).metalSince(at(.1, true)));
        assertEquals(Layer.CONTRACT, at(.7, false).metalSince(at(.8, false)));
        assertNull(at(.6, false).metalSince(at(.7, false)));
        assertEquals(Layer.CONTRACT, at(.05, false).metalSince(at(.95, true)));
        assertNull(at(.02, false).metalSince(at(.04, false)));
    }
}
