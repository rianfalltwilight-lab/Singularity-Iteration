// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.List;
import java.util.Map;

/**
 * HERMES: coils throw a capsule out of a tower, and the coils of another tower catch it. There are two capsules in each station. Each
 * of them has one number for its way: 0 in the pit, 1 in the hall, 2 under the coils, 3 out of sight, and 4 is the pit again. It is
 * counted up for a start and down for a landing and never jumps, so the picture between two messages is always right.
 */
public final class FreightPlant implements Plant {
    public enum Phase { REST, IDLE, LOAD, CHARGE, LAUNCH, RELOAD, CLEAR, CATCH, DOCK, UNLOAD }
    public static final double FLOW = 262_144;
    private static final double DT = Ramp.TICK;
    private Phase phase = Phase.REST; private boolean run; private double time, price, charge, lamps, field; private String hold = ""; private final double[] pod = {1, 0}; private int first;
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    /** EU that wait in the coils for the next start. */
    public double charge() { return charge; }
    public double way(int i) { return pod[i]; }
    private void go(Phase p) { phase = p; time = 0; }
    /** Moves a capsule to the next whole number in so many seconds. */
    private boolean move(int i, int by, double seconds) { double to = by > 0 ? Math.floor(pod[i] + 1e-9) + 1 : Math.ceil(pod[i] - 1e-9) - 1; if (time <= DT * 1.5) goal = to; pod[i] += Math.signum(goal - pod[i]) * Math.min(Math.abs(goal - pod[i]), DT / seconds); if (Math.abs(goal - pod[i]) > 1e-9) return false; pod[i] = goal; return true; }
    private double goal;
    @Override public void step(Site s) {
        time += DT; var f = s.freight(); boolean go = run && s.zone("core") && s.ready(); int a = first, b = 1 - first; hold = "";
        switch (phase) {
            case REST -> { pod[0] -= 4 * Math.floor(pod[0] / 4); pod[1] -= 4 * Math.floor(pod[1] / 4); if (go) go(Phase.IDLE); }
            case IDLE -> { if (!go) { if (!run) go(Phase.REST); } else if (f == null) { } else if (!f.sky()) hold = "sky"; else if (f.arriving()) { pod[b] -= 1; go(Phase.CLEAR); } else if (f.price() > 0) go(Phase.LOAD); }
            case LOAD -> { if (move(a, 1, 1.6)) { charge = 0; go(Phase.CHARGE); } }
            case CHARGE -> { price = f == null || !run || !f.sky() ? 0 : f.price(); if (price <= 0) go(Phase.UNLOAD); else { double got = s.consume((long) Math.min(FLOW, Math.ceil(price - charge))); charge += got; if (charge >= price - 1e-6 && time > 0.8) go(Phase.LAUNCH); else if (got < 1 && charge < price) hold = "power"; } }
            case LAUNCH -> { if (move(a, 1, 1.8)) { if (f != null) f.launched(); charge = 0; go(Phase.RELOAD); } }
            case RELOAD -> { if (move(b, 1, 2.2)) { pod[a] += 1; first = b; go(Phase.IDLE); } }
            case CLEAR -> { if (move(a, -1, 2.2)) go(Phase.CATCH); }
            case CATCH -> { if (move(b, -1, 2.2)) go(Phase.DOCK); }
            case DOCK -> { if (move(b, -1, 1.6)) { first = b; if (f != null) { double back = f.landed(); if (back >= 1) s.generate((long) back); } go(Phase.IDLE); } }
            // called off: the capsule goes back and the energy too
            case UNLOAD -> { if (charge >= 1) charge -= s.generate((long) charge); if (move(a, -1, 1.6)) go(Phase.IDLE); }
        }
        double to = phase == Phase.LAUNCH || phase == Phase.CATCH ? 1 : phase == Phase.CHARGE && price > 0 ? 0.15 + 0.55 * charge / price : 0; field += Math.clamp(to - field, -DT / 0.7, DT / 0.3); lamps += Math.clamp((phase == Phase.REST ? 0.15 : 1) - lamps, -DT / 4, DT / 3);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("pod0", 4), Channel.value("lamps", 1), Channel.spin("wheel", 20), Channel.value("pod1", 4), Channel.value("field", 1), Channel.value("move", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = phase.ordinal(); o[1] = (float) pod[0]; o[2] = (float) lamps; o[3] = (float) (phase == Phase.REST ? 0 : 2 + field * 5); o[4] = (float) pod[1]; o[5] = (float) field; o[6] = phase == Phase.LOAD || phase == Phase.DOCK || phase == Phase.RELOAD || phase == Phase.CLEAR || phase == Phase.UNLOAD ? 1 : 0; }
    @Override public String phase() { return phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public String holdup() { return hold; }
    @Override public void save(Map<String, Double> o) { o.put("phase", (double) phase.ordinal()); o.put("run", run ? 1.0 : 0); o.put("time", time); o.put("goal", goal); o.put("charge", charge); o.put("price", price); o.put("pod0", pod[0]); o.put("pod1", pod[1]); o.put("first", (double) first); o.put("field", field); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { phase = Phase.values()[Math.clamp(s.getOrDefault("phase", 0.0).intValue(), 0, 9)]; run = s.getOrDefault("run", 0.0) > 0; time = s.getOrDefault("time", 0.0); goal = s.getOrDefault("goal", 0.0); charge = s.getOrDefault("charge", 0.0); price = s.getOrDefault("price", 0.0); pod[0] = s.getOrDefault("pod0", 1.0); pod[1] = s.getOrDefault("pod1", 0.0); first = s.getOrDefault("first", 0.0) > 0.5 ? 1 : 0; field = s.getOrDefault("field", 0.0); lamps = s.getOrDefault("lamps", 0.0); }
}
