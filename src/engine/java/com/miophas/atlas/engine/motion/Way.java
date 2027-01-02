// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.motion;

/** How a part moves from one end to the other. All of them can be run backwards. */
public enum Way {
    /** Tons: slow to start, slow to stop. */ HEAVY { @Override public double of(double u) { return u * u * u * (u * (6 * u - 15) + 10); } },
    /** A carriage on a rail: short ramps, an even speed between them. */ GLIDE { @Override public double of(double u) { double a = 0.2, v = 1 / (1 - a); return u < a ? v * u * u / (2 * a) : u > 1 - a ? 1 - v * (1 - u) * (1 - u) / (2 * a) : v * (u - a / 2); } },
    /** A spring behind it and a hard stop. */ SNAP { @Override public double of(double u) { return u * u * (1.6 - 0.6 * u); } },
    /** A gear: the same speed all the way. */ EVEN { @Override public double of(double u) { return u; } };
    public abstract double of(double u);
}
