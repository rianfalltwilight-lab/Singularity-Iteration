// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Cyclone;
import org.junit.jupiter.api.Test;

class CycloneLifeTest {
    final Cyclone rest = new Cyclone(0, false, false);
    final Cyclone busy = new Cyclone(1, true, false);
    final Cyclone idle = new Cyclone(1, false, true);
    final Cyclone coast = new Cyclone(.7, false, false);

    @Test void oneStartOneStop() {
        assertEquals(Layer.ENGAGE, busy.motionSince(rest));
        assertNull(busy.motionSince(busy));
        assertNull(coast.motionSince(busy));
        assertEquals(Layer.LATCH, rest.motionSince(coast));
        assertNull(rest.motionSince(rest));
    }

    @Test void onlyRenewedLoadBites() {
        assertNull(idle.motionSince(busy));
        assertNull(coast.motionSince(idle));
        assertNull(idle.motionSince(coast));
        assertEquals(Layer.FEED, busy.motionSince(idle));
        assertEquals(Layer.FEED, busy.motionSince(coast));
    }

    @Test void mixedBanksKeepOneGrindAndIgnoreIdleMembers() {
        var mix = new WorkshopMix(WorkshopSource.Kind.CYCLONE);
        mix.add(new Cyclone(1, true, false, 0, 106));
        mix.add(new Cyclone(1, true, false, 0, 107));
        mix.add(new Cyclone(1, false, true, 0, 106));
        assertEquals(0, mix.texture());
        mix.add(new Cyclone(1, true, false, 0, 107));
        assertEquals(3, mix.texture());
    }
}
