// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import java.util.List;
import java.util.Map;

/**
 * The battery: piles of plates with electrolyte between them, all in one circuit. What is stored is the account itself, so nothing can be in two places. The current has to go through the cells
 * and a part of it turns to heat: at full power {@link #LOSS} of it, at half power half as large a part, so a larger battery loses less at the same
 * load. Standing still costs nothing. The heat goes out through the louvres of the hall.
 */
public final class CellPlant implements Plant {
    /** EU in one row of eight piles, EU a tick that it takes or gives at most, and the part of that which becomes heat. */
    public static final double HOLDS = 40e9, FLOW = 16_777_216, LOSS = 0.06; private static final double WARM = 400, AIR = 0.0025, DT = 0.05;
    private final int rows; private boolean run, ready; private double last = -1, flow, heat, lamps, due, lost, level, shown;
    public CellPlant(int rows) { this.rows = rows; }
    public double most() { return FLOW * rows; } public double heat() { return heat; } public double lost() { return lost; } public double flow() { return flow; }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    /** The piles sink only when the light in them has gone down. */
    @Override public boolean opens() { return run || shown > 0.002; }
    /** Nothing goes in or out before every pile touches the bar above it. */
    @Override public boolean gate(int port) { return run && ready; }
    @Override public void step(Site s) {
        ready = s.ready(); double now = s.stored(); if (last < 0) last = now; double moved = run && ready ? Math.clamp(now - last, -most(), most()) : 0, part = Math.min(1, Math.abs(moved) / most());   // what went through the cells in the last tick, from the account itself
        due += Math.abs(moved) * LOSS * part; long pay = (long) due; if (pay > 0) { long p = s.consume(pay); due -= pay; lost += p; heat += p / (most() * LOSS) / WARM; }
        heat = Math.max(0, heat - heat * AIR - 0.00002); flow += (Math.signum(moved) * Math.sqrt(part) - flow) * 0.08; if (Math.abs(flow) < 1e-4) flow = 0; last = s.stored(); level = s.capacity() > 0 ? Math.clamp((double) s.stored() / s.capacity(), 0, 1) : 0;
        shown += Math.clamp((run && ready ? level : 0) - shown, -0.02, 0.02); lamps += Math.clamp((run ? 1 : 0.15) - lamps, -0.03, 0.03);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("level", 1), Channel.value("lamps", 1), Channel.value("lift", 1), Channel.value("fall", 1), Channel.value("heat", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = flow > 0.01 ? 1 : flow < -0.01 ? 2 : 0; o[1] = (float) shown; o[2] = (float) lamps; o[3] = (float) Math.max(0, flow); o[4] = (float) Math.max(0, -flow); o[5] = (float) Math.min(1, heat); }
    @Override public String phase() { return !opens() ? "rest" : !run ? "fold" : !ready ? "open" : flow > 0.01 ? "lift" : flow < -0.01 ? "fall" : level > 0.999 ? "full" : level < 0.001 ? "empty" : "hold"; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("heat", heat); o.put("lamps", lamps); o.put("shown", shown); o.put("due", due); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 0.0) > 0; heat = s.getOrDefault("heat", 0.0); lamps = s.getOrDefault("lamps", 0.0); shown = s.getOrDefault("shown", 0.0); due = s.getOrDefault("due", 0.0); last = -1; }
}
