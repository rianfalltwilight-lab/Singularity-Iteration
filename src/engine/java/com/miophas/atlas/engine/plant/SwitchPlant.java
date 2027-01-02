// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The switchyard: many lines on one account, each with a breaker of two copper arms. A line carries current only while its arms meet.
 *
 * <p>When less comes in than is asked for, the yard does not let everything starve together. It opens one line after another, the least
 * important first and among those the one that draws most, until the important ones have enough. It never opens the last rank that is there:
 * lines of one rank share what there is. A line that was left out comes back when the account could feed it for ten seconds; each time that was too early,
 * it waits twice as long before the next try, as a breaker on a real line does.
 */
public final class SwitchPlant implements Plant {
    /** What a line is doing: not wanted, connected, its arms on their way, left out for others, or kept open because its cable would burn. */
    public enum State { OFF, ON, MOVES, SHED, BLOCKED }
    /** EU a tick for control and cooling. Seconds for the arms to close and to open; ticks between two that begin. */
    public static final long OWN = 128; public static final double CLOSE = 1.5, OPEN = 0.7; private static final double DT = 0.05;
    private static final int STEP = 10, PATIENCE = 20, WAIT = 100, AHEAD = 200, GOOD = 1_200, MOST = 268_435_456;
    private final int n; private final double[] arm, spark, flow, drew, wait, tries, calm; private final boolean[] shed, goal, gives; private final State[] state; private boolean run, ready, paid = true; private double lamps, total; private int lack, last, back;
    public SwitchPlant(int lines) { n = lines; arm = new double[n]; spark = new double[n]; flow = new double[n]; drew = new double[n]; wait = new double[n]; tries = new double[n]; calm = new double[n]; shed = new boolean[n]; goal = new boolean[n]; gives = new boolean[n]; state = new State[n]; java.util.Arrays.fill(state, State.OFF); var c = new ArrayList<>(List.of(Channel.state("phase"), Channel.value("lamps", 1), Channel.value("load", 1))); for (int i = 0; i < n; i++) { c.add(Channel.value("arm" + i, 1)); c.add(Channel.value("flow" + i, 1)); c.add(Channel.value("spark" + i, 1)); } channels = List.copyOf(c); }
    public int lines() { return n; } public State state(int i) { return state[i]; } public double flow(int i) { return flow[i]; } public double arm(int i) { return arm[i]; }
    /** Which way line {@code i} is connected now. After an order to turn round this is the old way until its arms are open; its port must follow this and not the order. */
    public boolean gives(int i) { return gives[i]; }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    @Override public boolean opens() { if (run) return true; for (double a : arm) if (a > 0) return true; return false; }
    /** A port behind open arms is a dead end. A line that is turned round opens first, so no port changes sides under load. */
    @Override public boolean gate(int i) { return i >= 0 && i < n && arm[i] >= 1; }

    @Override public void step(Site s) {
        var f = s.feeders(); ready = s.ready(); boolean on = run && ready && f != null; total = 0; last++; back++; if (on) paid = s.consume(OWN) >= OWN;
        for (int i = 0; i < n; i++) { double m = f == null || arm[i] < 1 ? 0 : f.moved(i); flow[i] += (m - flow[i]) * 0.1; if (flow[i] < 0.5 && m == 0) flow[i] = 0; total += flow[i]; if (f != null && arm[i] <= 0) gives[i] = f.gives(i); wait[i] = Math.max(0, wait[i] - 1); spark[i] = Math.max(0, spark[i] - DT / 0.5); if (arm[i] >= 1 && ++calm[i] >= GOOD) tries[i] = 0; }
        if (on) leaveOut(s, f); else lack = 0;
        // who is to be connected; the lines that feed the yard come first, then the important ones
        int next = -1; for (int i = 0; i < n; i++) { boolean want = on && f.wanted(i); if (!want || !f.gives(i)) { shed[i] = false; tries[i] = 0; } goal[i] = want && !f.blocked(i) && !shed[i] && gives[i] == f.gives(i); if (goal[i] && arm[i] <= 0 && (next < 0 || order(f, i) < order(f, next))) next = i; state[i] = !want ? State.OFF : f.blocked(i) ? State.BLOCKED : shed[i] ? State.SHED : State.MOVES; }
        for (int i = 0; i < n; i++) {
            if (!goal[i]) { if (arm[i] >= 1) { spark[i] = flow[i] > 1 ? 1 : 0; calm[i] = 0; } arm[i] = Math.max(0, arm[i] - DT / OPEN); }
            else if (arm[i] > 0 || i == next && last >= STEP) { if (arm[i] <= 0) last = 0; arm[i] = Math.min(1, arm[i] + DT / CLOSE); } if (goal[i] && arm[i] >= 1) state[i] = State.ON; }
        lamps += Math.clamp((run && paid ? 1 : 0.15) - lamps, -0.03, 0.03);
    }
    private static int order(Feeders f, int i) { return (f.gives(i) ? 100 + 100 * f.rank(i) : 0) + i; }
    private void leaveOut(Site s, Feeders f) {
        lack = s.wantsMore() ? Math.min(lack + 1, 2 * PATIENCE) : Math.max(0, lack - 1); int low = -1, top = 3; for (int i = 0; i < n; i++) if (f.wanted(i) && f.gives(i) && !f.blocked(i)) { top = Math.min(top, f.rank(i)); if (arm[i] >= 1 && !shed[i] && (low < 0 || f.rank(i) > f.rank(low) || f.rank(i) == f.rank(low) && flow[i] > flow[low])) low = i; }
        if (lack >= PATIENCE && back >= PATIENCE && low >= 0 && f.rank(low) > top) { shed[low] = true; drew[low] = flow[low]; wait[low] = WAIT * Math.pow(2, Math.min(4, tries[low]++)); back = 0; lack = 0; }
        else if (lack == 0 && back >= PATIENCE) { int best = -1; for (int i = 0; i < n; i++) if (shed[i] && wait[i] <= 0 && f.free() >= drew[i] * AHEAD && (best < 0 || f.rank(i) < f.rank(best))) best = i; if (best >= 0) { shed[best] = false; back = 0; } }
    }
    /** Small and very large flows on one scale, 0 to 1. */
    public static double scale(double eu) { return eu <= 0 ? 0 : Math.min(1, Math.log1p(eu / 32) / Math.log1p(MOST / 32.0)); }

    private final List<Channel> channels;
    @Override public List<Channel> channels() { return channels; }
    @Override public void read(float[] o) { o[0] = opens() ? 1 : 0; o[1] = (float) lamps; o[2] = (float) scale(total); for (int i = 0; i < n; i++) { o[3 + 3 * i] = (float) arm[i]; o[4 + 3 * i] = (float) (gives[i] ? scale(flow[i]) : -scale(flow[i])); o[5 + 3 * i] = (float) spark[i]; } }
    private boolean any(State q) { for (var t : state) if (t == q) return true; return false; }
    @Override public String phase() { return !opens() ? "rest" : !run ? "fold" : !ready ? "open" : any(State.MOVES) ? "switch" : any(State.SHED) ? "shed" : total > 1 ? "run" : "idle"; }
    @Override public String holdup() { return !run || !ready ? "" : any(State.BLOCKED) ? "volt" : lack >= PATIENCE ? "short" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("lamps", lamps); for (int i = 0; i < n; i++) { o.put("arm" + i, arm[i]); if (gives[i]) o.put("gives" + i, 1.0); if (shed[i]) { o.put("shed" + i, 1.0); o.put("drew" + i, drew[i]); o.put("wait" + i, wait[i]); } if (tries[i] > 0) o.put("tries" + i, tries[i]); } }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 0.0) > 0; lamps = s.getOrDefault("lamps", 0.0); for (int i = 0; i < n; i++) { arm[i] = Math.clamp(s.getOrDefault("arm" + i, 0.0), 0, 1); gives[i] = s.getOrDefault("gives" + i, 0.0) > 0; shed[i] = s.getOrDefault("shed" + i, 0.0) > 0; drew[i] = s.getOrDefault("drew" + i, 0.0); wait[i] = s.getOrDefault("wait" + i, 0.0); tries[i] = s.getOrDefault("tries" + i, 0.0); } }
}
