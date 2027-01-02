// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import com.miophas.atlas.engine.motion.Spin;
import java.util.List;
import java.util.Map;

/**
 * VULCAN: water goes down into hot rock and comes back as steam. It burns nothing and it never stops, but the rock has its own pace.
 * Heat comes back from below slowly; who takes more than that for a while gets four times the power, and then has to let the rock rest.
 * A place with lava under it is worth more than one without.
 */
public final class GeoPlant implements Plant {
    public enum Phase { REST, WARM, RUN, COOL }
    /** EU/t out of rested rock at full flow, seconds in which cold rock gets two thirds of its heat back, and how many times faster the full flow takes it. */
    public static final double FULL = 65_536, TAU = 1_200, DRAW = 1.5;
    /** What the full flow can take for ever: rock that stays at 1 / (1 + DRAW) of its heat. */
    public static final double STEADY = FULL * Math.pow(1 / (1 + DRAW), 1.5);
    private static final double DT = Ramp.TICK, GOOD = 0.16, TURBINE = 8e5;
    private final Spin wheel = new Spin(TURBINE, 0.008), fan = new Spin(1, 0.05); private Phase phase = Phase.REST; private boolean run; private double time, rock = 1, flow, lamps, electric, ground = 1, want; private final double[] sums = new double[2];
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    public double rock() { return rock; }
    public double flow() { return flow; }
    /** Heat taken out of the rock, and electricity made of it. */
    public double[] sums() { return sums.clone(); }
    private void go(Phase p) { phase = p; time = 0; }
    @Override public void step(Site s) {
        time += DT; electric = 0; ground = s.ground(); boolean go = run && s.zone("core") && ground > 0; double level = s.capacity() > 0 ? (double) s.stored() / s.capacity() : 1, best = FULL * ground * Math.pow(rock, 1.5);
        want = s.wantsMore() ? 2 : best > 0 ? Math.clamp(s.delivered() / best + (0.8 - level) * 3, 0, 1) : 0;
        switch (phase) {
            case REST -> { if (go && s.ready() && (want > 0.02)) go(Phase.WARM); }
            case WARM -> { if (!go) go(Phase.COOL); else if (wheel.speed() > 0.98) go(Phase.RUN); }
            case RUN -> { if (!go) go(Phase.COOL); }
            case COOL -> { if (go && want > 0.02) go(Phase.WARM); else if (wheel.speed() < 0.02 && flow < 0.001) go(Phase.REST); }
        }
        double to = phase == Phase.WARM ? 0.25 : phase == Phase.RUN ? Math.clamp(want, 0.03, 1) : 0; flow += Math.clamp(to - flow, -DT / 8, DT / 12);
        // hotter water carries more heat, and more of that heat becomes work
        double heat = flow * rock * FULL * ground / GOOD, work = heat * GOOD * Math.sqrt(rock); rock = Math.clamp(rock + ((1 - rock) - flow * rock * DRAW) / TAU * DT, 0, 1); sums[0] += heat; wheel.add(work);
        wheel.coast(); if (!run) wheel.add(-(wheel.stored() * 0.06 * DT + 1)); double over = wheel.stored() - TURBINE; if (over > 0) { electric = s.generate((long) over); wheel.add(-over); } sums[1] += electric;
        fan.set(fan.speed() + Math.clamp(Math.min(1, flow * 1.6) - fan.speed(), -DT / 9, DT / 7)); lamps += Math.clamp((phase == Phase.REST ? 0.15 : 1) - lamps, -DT / 4, DT / 3);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("rock", 1), Channel.value("lamps", 1), Channel.spin("spin", 30), Channel.value("flow", 1), Channel.spin("fan", 12), Channel.value("heat", 1), Channel.value("steam", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = phase.ordinal(); o[1] = (float) rock; o[2] = (float) lamps; o[3] = (float) (wheel.speed() * 9); o[4] = (float) flow; o[5] = (float) (fan.speed() * 5); o[6] = (float) Math.min(1, (0.25 + 0.75 * rock) * Math.min(1, lamps * 1.1)); o[7] = (float) Math.min(1, flow * Math.sqrt(rock) * 1.2); }
    @Override public double output() { return electric; }
    @Override public String phase() { return phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public String holdup() { return run && ground <= 0 ? "ground" : phase == Phase.RUN && flow > 0.95 && want > 1 && rock < 0.55 ? "rock" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("phase", (double) phase.ordinal()); o.put("run", run ? 1.0 : 0); o.put("time", time); o.put("rock", rock); o.put("flow", flow); o.put("wheel", wheel.speed()); o.put("fan", fan.speed()); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { phase = Phase.values()[Math.clamp(s.getOrDefault("phase", 0.0).intValue(), 0, 3)]; run = s.getOrDefault("run", 0.0) > 0; time = s.getOrDefault("time", 0.0); rock = Math.clamp(s.getOrDefault("rock", 1.0), 0, 1); flow = s.getOrDefault("flow", 0.0); wheel.set(s.getOrDefault("wheel", 0.0)); fan.set(s.getOrDefault("fan", 0.0)); lamps = s.getOrDefault("lamps", 0.0); }
}
