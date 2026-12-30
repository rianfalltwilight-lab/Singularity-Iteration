// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;

/** Control-rate mixer. Estimates power from selected loop gains, never from machine count.
 * Does not touch game settings, other mods, UI audio or layer admission. */
final class WorkshopMixer {
    private enum Bus {
        DRIVE(.69, .90), PROCESS(.55, .72), BED(.48, .96);
        final double ceiling, duck;
        Bus(double ceiling, double duck) { this.ceiling = ceiling; this.duck = duck; }
    }
    private static final Bus[] BUSES = Bus.values();
    private final double[] power = new double[BUSES.length];
    private final double[] multiplier = new double[BUSES.length];
    private double attention;
    private boolean trip;

    WorkshopMixer() { reset(); }

    static float cueGain(boolean fault, int running, double distance, double transmission) {
        // A single confirmed trip is already coalesced per physical bank at the caller.
        double clustering = Math.sqrt(Math.max(1, (fault ? Math.min(5, running) : running) * .45));
        return (float)(.6 * Math.max(0, 1 - distance / 12) * transmission / clustering);
    }

    private static Bus bus(Layer layer) {
        return switch (layer) {
            case AMBIENT -> Bus.BED;
            case ROTOR, CASING, COMBUSTION, SPINDLE, FAN, HEATER, PUMP, GROUP -> Bus.DRIVE;
            default -> Bus.PROCESS;
        };
    }

    void reset() {
        java.util.Arrays.fill(power, 0);
        java.util.Arrays.fill(multiplier, 1);
        attention = 0;
        trip = false;
    }

    void interrupt() { trip = true; }

    void add(Layer layer, float gain) {
        power[bus(layer).ordinal()] += (double)gain * gain;
    }

    // One commit per 10-tick observation. Silent frames release all memory.
    void commit() {
        double total = 0;
        for (double p : power) total += p;
        if (total == 0) { reset(); return; }
        double target = WorkshopBudget.scale(total);
        // Limit immediately, recover by at most 0.38 dB per scan. Removed loops cannot
        // make remaining machines jump in level on the next frame.
        attention = trip ? 1 : attention * .36;
        for (Bus b : BUSES) {
            int i = b.ordinal();
            double ceiling = b.ceiling / Math.sqrt(Math.max(b.ceiling * b.ceiling, power[i]));
            double trim = Math.min(target, ceiling);
            // Track both the group and the global limiter. Only attenuation, no make-up.
            double prior = multiplier[i];
            multiplier[i] = Math.min(trim, prior * 1.044);
            power[i] = 0;
        }
        trip = false;
    }

    float factor(Layer layer) {
        Bus b = bus(layer);
        return (float)(multiplier[b.ordinal()] * (1 - attention * (1 - b.duck)));
    }
}
