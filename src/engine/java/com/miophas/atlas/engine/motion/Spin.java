// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.motion;

/**
 * A heavy rotor: torque from one side, load and friction from the other. Its energy is that of its speed squared, in EU, so what
 * goes in and what comes out can be added up. Speed 1 is the rated speed.
 */
public final class Spin {
    private final double energy, windage;
    private double speed;
    /** {@code energy}: EU in the rotor at rated speed. {@code windage}: the part of it that air and bearings take each second at rated speed. */
    public Spin(double energy, double windage) { this.energy = energy; this.windage = windage; }
    public double speed() { return speed; }
    public void set(double speed) { this.speed = Math.max(0, speed); }
    public double stored() { return energy * speed * speed; }
    /** Adds (or with a negative number takes) EU; returns what really changed. */
    public double add(double eu) { double had = stored(), now = Math.max(0, had + eu); speed = Math.sqrt(now / energy); return now - had; }
    /** One tick of air and bearings: the loss grows with the cube of the speed, and a little with the speed itself. Returns the EU lost. */
    public double coast() { return -add(-Math.min(stored(), energy * windage * (speed * speed * speed * 0.9 + speed * 0.1 + 0.0005) * Ramp.TICK)); }
}
