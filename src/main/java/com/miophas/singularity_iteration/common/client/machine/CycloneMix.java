// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static com.miophas.singularity_iteration.common.client.machine.MaceratorMix.smooth;

/** A common rotor, an independently gated feed and the existing distant industrial bed. */
record CycloneMix(float rotor, float grind, float ambient, float rotorPitch, float grindPitch, float bedPitch) {
    private static final CycloneMix SILENCE = new CycloneMix(0, 0, 0, 1, 1, 1);

    /** Speed is RMS over spinning rotors. Load is the mean speed contributed by fed rotors only. */
    static CycloneMix at(int count, double speed, double load, double distance, WorkshopPath path) {
        if (count <= 0 || speed <= 0 || distance >= MaceratorMix.RANGE) return SILENCE;
        double v = Math.min(speed, 1);
        double feed = Math.clamp(load, 0, v);
        double d = Math.max(1, distance);
        double hall = Math.max(smooth((d - 11) / 12), .83 * path.blocked());
        double level = (1 + .2 * smooth((count - 1) / 7.0)) * (1 - .35 * path.blocked())
            * (1 - smooth((d - 28) / 4)) / (1 + .054 * (d - 1));
        double detail = level * Math.sqrt(1 - hall) * path.detail() * Math.pow(.50, path.extraLayers());
        // A quiet foundation up close grows into the entire signal outside. One shared bed per bank.
        double floor = .18 + .30 * Math.sqrt(hall);
        double bed = level * floor * (.62 * v + .38 * feed) * path.bed() * Math.pow(.78, path.extraLayers());
        // rotor.ogg is printed at 56% speed so a 28% start fits the game's 0.5 pitch floor.
        return new CycloneMix((float)(.60 * Math.pow(v, .74) * detail), (float)(.63 * Math.sqrt(feed) * detail),
            (float)bed, (float)((.28 + .72 * v) / .56), (float)(.5 + .5 * v), (float)(.57 + .58 * v));
    }
}
