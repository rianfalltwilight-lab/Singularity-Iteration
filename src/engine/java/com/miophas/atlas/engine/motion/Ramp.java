// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.motion;

/**
 * A heavy thing that goes to a place. Its speed, its acceleration and the change of its acceleration (the jolt) are limited, it
 * arrives exactly and never runs past the end. It may be sent somewhere else at any moment, also while it moves.
 *
 * <p>Two steps: a point that moves with limited acceleration and can always still brake in time, and then the mean of that point over
 * the last {@code pull / jerk} seconds. The mean of a way without overshoot has none either, and it smooths every corner of the speed.
 */
public final class Ramp {
    /** Seconds of one step: a tick of the game. */
    public static final double TICK = 0.05;
    private final double speed, pull;
    private final double[] past;
    private int next;
    private double x, v, sum, out, last, before;

    /** Limits: {@code speed} units/s, {@code pull} units/s², {@code jerk} units/s³. */
    public Ramp(double speed, double pull, double jerk) {
        if (!(speed > 0 && pull > 0 && jerk > 0)) throw new IllegalArgumentException("Limits must be positive");
        this.speed = speed; this.pull = pull; past = new double[Math.clamp((int) Math.ceil(pull / jerk / TICK), 1, 400)];
    }
    public double at() { return out; }
    /** Units per second in the last tick. */
    public double speed() { return (out - last) / TICK; }
    public double pull() { return (out - 2 * last + before) / (TICK * TICK); }
    public boolean rests() { return out == last && v == 0; }
    public void set(double x) { this.x = out = last = before = x; v = 0; java.util.Arrays.fill(past, x); sum = x * past.length; }

    /** One tick towards {@code goal}; true when it stands there. */
    public boolean step(double goal) {
        double way = goal - x, side = Math.signum(way), b = pull * TICK;
        // the speed from which the brakes, one tick at a time, stop exactly at the goal: k ticks, each one b slower than the one before
        double need = Math.abs(way) / TICK, k = Math.ceil(Math.sqrt(0.25 + 2 * need / b) - 0.5 - 1e-9);
        double want = side * (k < 1 ? 0 : Math.min(speed, need / k + b * (k - 1) / 2)); v += Math.clamp(want - v, -b, b);
        x += v * TICK; if (Math.abs(goal - x) < 1e-12 * (1 + Math.abs(goal))) { x = goal; if (Math.abs(v) < 1e-9 * b) v = 0; }
        before = last; last = out;
        sum += x - past[next]; past[next] = x; next = (next + 1) % past.length;
        if (next == 0) { sum = 0; for (double p : past) sum += p; }   // rounding errors do not add up
        boolean still = v == 0 && x == goal;
        if (still) for (double p : past) if (p != goal) { still = false; break; }
        out = still ? goal : sum / past.length;
        return still;
    }
}
