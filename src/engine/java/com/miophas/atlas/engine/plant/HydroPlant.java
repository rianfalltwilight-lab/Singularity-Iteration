// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import com.miophas.atlas.engine.motion.Spin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ALPHEUS: water comes out of a tunnel under the pressure of all the height above it, and jets drive wheels of buckets. Power is water times height, and
 * nothing else. First the tunnel to the dam has to be bored; that takes energy and time, more for a longer way.
 *
 * <p>It follows the load: as few wheels as can do the work run, all with the same share, because a wheel that gets little water is a poor one. What is not
 * needed stays in the basin.
 */
public final class HydroPlant implements Plant {
    /** Cubic metres a second for one wheel; EU a tick that one cubic metre a second makes for each block of height. */
    public static final double EACH = 8, WORTH = 20;
    /** EU for a block of tunnel, and blocks a second. */
    public static final double PRICE = 20_000, PACE = 4;
    private static final double DT = Ramp.TICK, WHEEL = 4e5; private static final int HASTE = 40;
    /** Wheels stand in pairs, one at each side of the tower; each pair is a zone of its own. */
    private final int n; private final Spin[] wheel; private final double[] valve, jet; private boolean run, hungry = true, dry, poor; private long from; private double bored, way, height, want, can, lamps, electric, used; private int count, last; private final double[] sums = new double[3];
    public HydroPlant(int wheels) {
        n = wheels; can = n * EACH; wheel = new Spin[n]; valve = new double[n]; jet = new double[n]; for (int i = 0; i < n; i++) wheel[i] = new Spin(WHEEL, 0.004); var c = new ArrayList<>(List.of(Channel.state("phase"), Channel.value("lamps", 1), Channel.value("bore", 1)));
        for (int i = 0; i < n; i++) { c.add(Channel.value("valve" + i, 1)); c.add(Channel.value("jet" + i, 1)); c.add(Channel.spin("spin" + i, 12)); } channels = List.copyOf(c);
    }
    public int wheels() { return n; } public int running() { return count; } public double height() { return height; } public double way() { return way; } public double bored() { return bored; } public double used() { return used; } public boolean through() { return from != 0 && bored >= way; }
    /** Cubic metres used, EU that were in them, EU made. */
    public double[] sums() { return sums.clone(); }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    @Override public boolean opens() { if (run) return true; for (int i = 0; i < n; i++) if (wheel[i].speed() > 0.01 || valve[i] > 0) return true; return false; }
    /** Until the tunnel is through, its ports bring energy in instead of out: there is nothing to give yet, and boring costs much. */
    @Override public boolean hungry() { return hungry; }

    @Override public void step(Site s) {
        var r = s.river(); boolean there = r != null && r.id() != 0, on = run && s.ready() && s.zone("core") && there; electric = used = 0; if (there) { if (r.id() != from) { from = r.id(); bored = 0; } way = r.way(); height = r.height(); } else if (from != 0) lost();
        if (on && bored < way) { double eu = PRICE * PACE * DT; double paid = s.consume((long) eu); poor = paid < eu * 0.5; bored = Math.min(way, bored + PACE * DT * paid / eu); } else poor = false; hungry = !there || bored < way;
        int able = 0; while (able < n && s.zone("pair/" + able / 2)) able += 2; boolean goes = on && able > 0 && bored >= way; double most = EACH * able, best = WORTH * height * most, level = s.capacity() > 0 ? (double) s.stored() / s.capacity() : 1; want = !goes || best <= 0 ? 0 : s.wantsMore() ? 1 : Math.clamp(s.delivered() / best + (0.8 - level) * 3, 0, 1);
        double ask = Math.min(want * most, can); if (ask < 0.05) ask = 0; last++;
        // one more wheel as soon as it is needed, one less only when the others can well do without it
        int to = count; if (ask > EACH * count + 1e-6) to = Math.min(able, count + 1); else if (ask <= 0) to = Math.max(0, count - 1); else if (count > 1 && ask < EACH * (count - 1) * 0.85) to = count - 1; to = Math.min(to, able); if (to != count && (last >= HASTE || count > able)) { count = to; last = 0; }
        double share = count > 0 ? Math.min(1, ask / count / EACH) : 0, asks = 0; for (int i = 0; i < n; i++) { boolean go = goes && i < count; valve[i] = Math.clamp(valve[i] + (go || jet[i] > 0 ? DT / 3 : -DT / 3), 0, 1); double open = go && valve[i] >= 1 ? Math.max(0.1, share) : 0; jet[i] = Math.max(0, jet[i] + Math.clamp(open - jet[i], -DT / 1.5, DT / 3)); asks += jet[i] * EACH; }
        double got = asks > 0 && there ? r.draw(asks * DT) / DT : 0, part = asks > 0 ? got / asks : 0; used = got; sums[0] += got * DT; dry = goes && asks > 0 && part < 0.98 || goes && can < 0.5; if (asks > 0 && part < 0.98) can += (got - can) * 0.05; else can = Math.min(most, can + most * DT / 20);
        // a bucket takes the whole force of the water when it runs half as fast as the jet
        for (int i = 0; i < n; i++) { double eu = WORTH * height * jet[i] * EACH * part, u = wheel[i].speed(); sums[1] += eu; wheel[i].add(eu * Math.max(0.2, 1 - (1 - u) * (1 - u))); wheel[i].coast(); if (!(goes && i < count)) wheel[i].add(-(wheel[i].stored() * 0.25 * DT + WHEEL * 2e-5)); double over = wheel[i].stored() - WHEEL; if (over > 0) { long e = s.generate((long) over); electric += e; wheel[i].add(-over); } }
        sums[2] += electric; lamps += Math.clamp((run ? 1 : 0.12) - lamps, -DT / 2, DT / 2);
    }
    private final List<Channel> channels;
    @Override public List<Channel> channels() { return channels; }
    @Override public void read(float[] o) { o[0] = opens() ? 1 : 0; o[1] = (float) lamps; o[2] = (float) (way > 0 ? bored / way : 0); for (int i = 0; i < n; i++) { o[3 + 3 * i] = (float) valve[i]; o[4 + 3 * i] = (float) jet[i]; o[5 + 3 * i] = (float) (wheel[i].speed() * 7); } }
    @Override public double output() { return electric; }
    @Override public String phase() { return !opens() ? "rest" : !run ? "fold" : from != 0 && bored < way ? "bore" : from == 0 ? "wait" : used > 0 ? dry ? "dry" : "run" : dry ? "dry" : "idle"; }
    @Override public String holdup() { return !run ? "" : from == 0 ? "river" : hungry && poor ? "power" : dry ? "dry" : ""; }
    /** The dam to which the tunnel goes, 0: there is none yet. */
    public long from() { return from; }
    /** The dam is gone, and the tunnel with it. */
    private void lost() { from = 0; bored = way = height = 0; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("from_low", (double) (from & 0xffffffffL)); o.put("from_high", (double) (from >> 32)); o.put("bored", bored); o.put("way", way); o.put("height", height); o.put("count", (double) count); o.put("can", can); o.put("lamps", lamps); for (int i = 0; i < n; i++) { o.put("wheel" + i, wheel[i].speed()); o.put("valve" + i, valve[i]); o.put("jet" + i, jet[i]); } }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 0.0) > 0; from = s.getOrDefault("from_high", 0.0).longValue() << 32 | s.getOrDefault("from_low", 0.0).longValue(); bored = s.getOrDefault("bored", 0.0); way = s.getOrDefault("way", 0.0); height = s.getOrDefault("height", 0.0); count = Math.clamp(s.getOrDefault("count", 0.0).intValue(), 0, n); can = s.getOrDefault("can", n * EACH); lamps = s.getOrDefault("lamps", 0.0); for (int i = 0; i < n; i++) { wheel[i].set(s.getOrDefault("wheel" + i, 0.0)); valve[i] = Math.clamp(s.getOrDefault("valve" + i, 0.0), 0, 1); jet[i] = Math.clamp(s.getOrDefault("jet" + i, 0.0), 0, 1); } }
}
