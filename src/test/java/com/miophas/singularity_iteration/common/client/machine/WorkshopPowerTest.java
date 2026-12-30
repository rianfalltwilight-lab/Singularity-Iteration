// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import java.util.EnumMap;
import org.junit.jupiter.api.Test;

class WorkshopPowerTest {
    @Test void disconnectedAndInvalidMetersStaySilent() {
        for (double ratio : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY})
            assertFalse(PlantSound.transformer("transformer", ratio).active());
        var low = PlantSound.transformer("transformer", .0625);
        var high = PlantSound.transformer("transformer", 3);
        assertTrue(low.active() && high.load() == 1 && low.load() < high.load());
        assertTrue(high.pitch() - low.pitch() < .021);
    }

    private EnumMap<Layer,Float> mix(double balance, double output, boolean pitch) {
        var mix = new WorkshopMix(WorkshopSource.Kind.ENGINE);
        mix.add(new WorkshopSource.Engine(1300, .7, .8, output, 6, balance));
        var values = new EnumMap<Layer,Float>(Layer.class);
        mix.emit(4, WorkshopPath.CLEAR, (layer, level, rate) -> values.put(layer, pitch ? rate : level));
        return values;
    }

    @Test void sameRpmDifferentReserveDirection() {
        var draw = mix(1, .8, false);
        var refill = mix(-1, .8, false);
        assertTrue(draw.get(Layer.CASING) > refill.get(Layer.CASING));
        assertTrue(draw.get(Layer.COMBUSTION) > refill.get(Layer.COMBUSTION));
        assertTrue(draw.get(Layer.FAN) < refill.get(Layer.FAN));
        assertEquals(mix(1, .8, true), mix(-1, .8, true));
    }

    @Test void noIgnitionWhileRunningFromStorage() {
        assertFalse(mix(1, 0, false).containsKey(Layer.COMBUSTION));
        assertEquals(mix(1, 0, false), mix(-1, 0, false));
    }
}
