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
    void outside() { if (yard != null) { lines(); return; } stored += Math.min(feed, capacity - stored); out = Math.min(demand, stored); more = out < demand; stored -= out; }
    /** The lines of a switchyard: {@code need}: EU a tick that a line brings (even) or takes (odd); {@code rank} and {@code off} as a player sets them. */
    com.miophas.atlas.engine.plant.SwitchPlant yard; final double[] need = new double[12], moved = new double[12]; final int[] rank = {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1}; final boolean[] off = new boolean[12];
    void lines() {
        double in = 0, want = 0; for (int i = 0; i < yard.lines(); i++) { moved[i] = 0; if (!yard.gate(i)) continue; if ((i & 1) == 0) { moved[i] = need[i]; in += need[i]; } else want += need[i]; } stored = Math.min(capacity, stored + in); double part = want > 0 ? Math.min(1, stored / want) : 1; for (int i = 1; i < yard.lines(); i += 2) if (yard.gate(i)) moved[i] = need[i] * part; stored -= want * part; out = want * part; more = part < 1;
    }
    private final com.miophas.atlas.engine.plant.Feeders feeders = new com.miophas.atlas.engine.plant.Feeders() { @Override public boolean gives(int i) { return (i & 1) == 1; } @Override public int rank(int i) { return rank[i]; } @Override public boolean wanted(int i) { return !off[i]; } @Override public boolean blocked(int i) { return false; } @Override public double moved(int i) { return moved[i]; } @Override public double free() { return stored; } };
    @Override public com.miophas.atlas.engine.plant.Feeders feeders() { return feeders; }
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
    /** Water: what runs into a dam, the height and the length of the tunnel for a power house, the seconds of a tide and the waves. */
    double drawn, stream = 14, height = 96, way = 40, tide = 0, strength = 1, waves = 0.35, pool = 6_000; private int clock;
    void water() { clock++; pool = Math.min(11_825, pool + stream * 0.05); }
    private final com.miophas.atlas.engine.plant.River river = new com.miophas.atlas.engine.plant.River() { @Override public long id() { return 7; } @Override public double height() { return height; } @Override public double way() { return way; } @Override public double draw(double n) { double g = Math.min(n, pool); pool -= g; return g; } };
    @Override public com.miophas.atlas.engine.plant.River river() { return river; } @Override public double stream() { return stream; } @Override public double waves() { return waves; }
    @Override public double tide() { return strength * Math.cbrt(3 * Math.PI / 4) * (tide > 0 ? Math.sin(2 * Math.PI * clock / 20.0 / tide + 0.5) : 1); }
    @Override public float[] sun() { return sun; }
    @Override public double daylight() { return light; }
}
