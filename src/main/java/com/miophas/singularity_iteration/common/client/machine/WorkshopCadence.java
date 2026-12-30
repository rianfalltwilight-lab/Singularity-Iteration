// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

/** Decaying count of actual audible completion batches. Excludes trips and all player input. */
final class WorkshopCadence {
    private int last;
    private double recent;

    float hit(int tick) {
        int delta = tick - last;
        last = tick;
        recent = delta < 0 || delta >= 300 ? 0 : recent * Math.exp(-delta / 70.);
        float factor = (float)(1 - .37 * MaceratorMix.smooth((recent - .15) / 2.8));
        recent = Math.min(12, recent + 1);
        return factor;
    }
}
