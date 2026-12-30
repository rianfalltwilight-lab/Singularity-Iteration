// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

/** Amplitudes before the user's Blocks slider. Distance and wall loss are applied here exactly once. */
record MaceratorMix(float near, float group, float ambient) {
    static final double RANGE = 32;
    static final MaceratorMix SILENCE = new MaceratorMix(0, 0, 0);

    static MaceratorMix at(int machines, double distance, WorkshopPath path) {
        var base = at(machines, distance, path.blocked());
        double extra = path.extraLayers();
        if (extra == 0 && path.detail() == 1 && path.bed() == 1) return base;
        // Additional solid layers suppress rhythmic detail more strongly than the diffuse bed.
        float detail = (float)(Math.pow(.50, extra) * path.detail());
        return new MaceratorMix(base.near * detail, base.group * detail,
            base.ambient * (float)(Math.pow(.78, extra) * path.bed()));
    }

    static MaceratorMix at(int machines, double distance, double blocked) {
        if (machines <= 0 || distance >= RANGE) return SILENCE;
        double d = Math.max(1, distance);
        double density = smooth((machines - 1) / 6.0);
        double group = Math.max(smooth((d - 4) / 9), .69 * density);
        // A nearby wall softens the mechanism even if the listener has not reached the far field.
        double hall = Math.max(smooth((d - 11) / 12), .83 * blocked);
        double total = .6 * (1 + .15 * Math.log(Math.min(8, machines)) / Math.log(2))
            / (1 + .054 * (d - 1)) * (1 - .35 * blocked) * (1 - smooth((d - 28) / 4));
        double farDensity = .46 + .54 * Math.sqrt(Math.min(7, machines - 1) / 7.0);
        return new MaceratorMix((float)(total * Math.sqrt((1 - hall) * (1 - group))),
            (float)(total * Math.sqrt((1 - hall) * group)), (float)(total * Math.sqrt(hall) * farDensity));
    }

    static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
