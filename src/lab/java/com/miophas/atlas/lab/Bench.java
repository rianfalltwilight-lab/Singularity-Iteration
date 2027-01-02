// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lab;

import com.miophas.atlas.engine.plant.Site;

/** The world around a plant in the laboratory: an account, a demand, full tanks and a sun. */
final class Bench implements Site {
    double stored = 1e10, capacity = 2e12, demand, feed = 6e7, out; boolean more; float[] sun = {0.3f, 0.8f, 0.5f}; double light = 1; final java.util.Set<String> missing = new java.util.HashSet<>();
    /** Unfolded and locked; what the script wants, when it does not leave that to the plant. */
    boolean ready; Boolean open; @Override public boolean ready() { return ready; }
    /** Ticks of a day, 0: the sun does not move. */
    double day; void turn(int t) { if (day > 0) { double a = 2 * Math.PI * (t / day + 0.02); sun = new float[]{(float) Math.cos(a), (float) Math.sin(a), 0.18f}; light = Math.sin(a) > 0 ? 1 : 0; } }
    void outside() { stored += Math.min(feed, capacity - stored); out = Math.min(demand, stored); more = out < demand; stored -= out; }
    @Override public long stored() { return (long) stored; }
    @Override public long capacity() { return (long) capacity; }
    @Override public long consume(long eu) { long p = (long) Math.min(eu, Math.floor(stored)); stored -= p; return p; }
    @Override public long generate(long eu) { long p = (long) Math.min(eu, capacity - stored); stored += p; return p; }
    @Override public long delivered() { return (long) out; }
    @Override public boolean wantsMore() { return more; }
    @Override public boolean zone(String id) { return !missing.contains(id); }
    @Override public double take(String s, double n) { return n; }
    @Override public double give(String s, double n) { return n; }
    /** A station that first sends and then receives, in turn. */
    private boolean turn; private int since; private final com.miophas.atlas.engine.plant.Freight freight = new com.miophas.atlas.engine.plant.Freight() { @Override public double price() { return turn ? 0 : 1e6; } @Override public void launched() { turn = true; } @Override public boolean arriving() { return turn && ++since > 30; } @Override public double landed() { turn = false; since = 0; return 3e5; } @Override public boolean sky() { return true; } };
    @Override public com.miophas.atlas.engine.plant.Freight freight() { return freight; }
    @Override public float[] sun() { return sun; }
    @Override public double daylight() { return light; }
}
