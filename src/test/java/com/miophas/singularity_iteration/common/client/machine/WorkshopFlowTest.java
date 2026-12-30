// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import org.junit.jupiter.api.Test;

class WorkshopFlowTest {
    private final WorkshopFlow flow = new WorkshopFlow();
    private final WorkshopSource busy = new WorkshopSource.Cyclone(1, true, false);
    private final WorkshopSource idle = new WorkshopSource.Cyclone(1, false, true);
    private final WorkshopSource rest = new WorkshopSource.Cyclone(0, false, false);

    private void frame(WorkshopSource now, WorkshopSource before, int tick) {
        flow.add(now, before);
        flow.commit(now.active() ? 1 : 0, tick);
    }

    @Test void onlyVerifiedWorkCounts() {
        assertEquals(0, WorkshopFlow.effort(idle));
        assertEquals(0, WorkshopFlow.effort(new WorkshopSource.Press(true, false, true, .8, 3)));
        assertEquals(0, WorkshopFlow.effort(new WorkshopSource.Centrifuge(.7, .6, true, false)));
        assertEquals(.7, WorkshopFlow.effort(new WorkshopSource.Centrifuge(.7, .6, false, true)));
        assertEquals(0, WorkshopFlow.effort(new WorkshopSource.Engine(1, .8, 1, 0, 4)));
        assertEquals(.8, WorkshopFlow.effort(new WorkshopSource.Engine(1, .8, 1, 8, 4)));
        assertEquals(0, WorkshopFlow.effort(new WorkshopSource.Cyclone(Double.NaN, true, false)));
    }

    @Test void arrivalsAndGapsCannotTriggerAnAttack() {
        frame(busy, null, 0);
        assertEquals(1, flow.fullness());
        assertEquals(0, flow.onset());
        frame(idle, busy, 10);
        frame(busy, null, 20);
        assertEquals(0, flow.onset());
        frame(busy, idle, 90);
        assertEquals(0, flow.onset());
    }

    @Test void naturalHandoffThenRelease() {
        frame(rest, null, 0);
        frame(busy, rest, 10);
        double attack = flow.priority(.5f);
        assertEquals(1, attack);
        assertEquals(0, flow.priority(.005f));
        assertEquals(1, flow.trim(Layer.GRIND, attack, 0));
        frame(busy, busy, 20);
        assertTrue(flow.onset() > 0 && flow.onset() < attack);
        double high = flow.fullness();
        frame(idle, busy, 30);
        assertTrue(flow.fullness() > .5 && flow.fullness() < high);
        assertEquals(0, flow.onset());
        assertTrue(flow.trim(Layer.AMBIENT, 0, 0) < flow.trim(Layer.ROTOR, 0, 0));
        frame(rest, idle, 40);
        assertEquals(0, flow.fullness());
    }

    @Test void adjacentWorkOnlyAttenuatesExistingLayers() {
        frame(idle, null, 10);
        for (Layer l : Layer.values()) {
            double local = flow.trim(l, 1, 2);
            assertTrue(local >= .51 && local <= 1);
            assertEquals(flow.trim(l, 0, 0), flow.trim(l, 1, 19));
        }
        assertEquals(1, flow.trim(Layer.PUMP, 0, 0));
        assertEquals(1, flow.trim(Layer.HEATER, 0, 0));
    }

    @Test void swappedMembersDoNotPulseAStableBank() {
        flow.commit(0, 10);
        flow.add(idle, busy);
        flow.add(busy, idle);
        flow.commit(2, 20);
        assertEquals(0, flow.onset());
        assertTrue(flow.fullness() > 0 && flow.fullness() < .5);
    }
}
