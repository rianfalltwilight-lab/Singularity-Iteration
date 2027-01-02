// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import com.miophas.atlas.engine.plan.Shop;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** DAEDALUS: six arms, two furnaces, a crane. Every movement belongs to a piece of work that is really done: no order, no movement. */
public final class FactoryPlant implements Plant {
    public final Shop shop = new Shop(); public Shop.Store store; public double speed = 1;
    private final Ramp[] busy = new Ramp[Shop.TABLES]; private final Ramp cx = new Ramp(9, 9, 30), cz = new Ramp(7, 8, 30), cy = new Ramp(6, 10, 40); private final double[] heat = new double[Shop.FURNACES]; private boolean run = true, short_, full; private double lamps, belt, used, hold; private int goal = -1; private final boolean[] was = new boolean[Shop.TABLES + Shop.FURNACES];
    public FactoryPlant() { for (int i = 0; i < busy.length; i++) busy[i] = new Ramp(1.5, 3, 12); }
    public static float tableX(int i) { return -15 + 15 * (i % 3); } public static float tableZ(int i) { return i < 3 ? -8 : 8; }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    @Override public void step(Site s) {
        used = 0; full = false; if (run && store != null && s.zone("core")) used = shop.step(store, eu -> s.consume((long) Math.ceil(eu)), speed); short_ = shop.wanting;
        boolean any = false; for (int i = 0; i < was.length; i++) { var q = shop.stations.get(i); boolean b = run && q.busy(); full |= q.blocked(); any |= b; if (b && !was[i]) { goal = i; hold = 1.2; } was[i] = b; if (i < busy.length) busy[i].step(b && !short_ ? 1 : 0); else heat[i - busy.length] += ((b ? 1 : 0) - heat[i - busy.length]) * 0.02; }
        // the crane goes to the place where work begins, lets its hook down, and waits above the racks when there is none
        double x = goal < 0 ? 0 : goal < busy.length ? tableX(goal) : 21, z = goal < 0 ? 0 : goal < busy.length ? tableZ(goal) * 0.62 : goal == busy.length ? -5 : 5; boolean there = cx.step(x) & cz.step(z); cy.step(there && hold > 0 ? 1 : 0); if (there) hold -= Ramp.TICK; if (hold < -3 && !any) goal = -1;
        belt += Math.clamp((any ? 1 : 0) - belt, -0.03, 0.03); lamps += Math.clamp((run ? 1 : 0.15) - lamps, -0.02, 0.02);
    }
    private static final List<Channel> CHANNELS;
    static { var c = new ArrayList<Channel>(List.of(Channel.state("phase"), Channel.value("lamps", 1), Channel.value("heat", 1), Channel.value("x", 26) , Channel.value("z", 12), Channel.value("y", 1), Channel.spin("belt", 4))); for (int i = 0; i < Shop.TABLES; i++) c.add(Channel.value("busy" + i, 1)); for (int i = 0; i < Shop.TABLES; i++) c.add(Channel.spin("beat" + i, 8)); CHANNELS = List.copyOf(c); }
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = belt > 0 ? 1 : 0; o[1] = (float) lamps; o[2] = (float) Math.max(heat[0], heat[1]); o[3] = (float) (cx.at() + 0) / 2 + 13; o[4] = (float) cz.at() / 2 + 6; o[5] = (float) cy.at(); o[6] = (float) belt * 2; for (int i = 0; i < busy.length; i++) { o[7 + i] = (float) busy[i].at(); o[13 + i] = (float) (busy[i].at() * (3.4 + 0.35 * i)); } }
    public double used() { return used; }
    @Override public String phase() { return belt > 0 ? "run" : "rest"; }
    @Override public String holdup() { return full ? "full" : short_ ? "power" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("lamps", lamps); o.put("x", cx.at()); o.put("z", cz.at()); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 1.0) > 0; lamps = s.getOrDefault("lamps", 0.0); cx.set(s.getOrDefault("x", 0.0)); cz.set(s.getOrDefault("z", 0.0)); }
}
