// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * NEREUS: a platform at sea. Wheels in the water turn with the tide, one way with the flood and the other way with the ebb, and stand still in between; floats
 * at its sides make a little of the waves. Racks of plates that hold lithium hang in the same water: when they are full they are lifted out, washed in a tank
 * and go back. A tower takes heavy water out of what the pumps bring up.
 *
 * <p>The tide is that of the main mod: two floods and two ebbs a day, strongest at full and new moon, and power grows with the cube of the speed.
 */
public final class SeaPlant implements Plant {
    /** EU a tick of one wheel as a mean over the tides, and of the floats beside it in the worst weather. */
    public static final double EACH = 4_096, WAVES = 1_536;
    /** Small heaps of lithium from one rack, EU to wash it; millibuckets of heavy water a tick for each section, and EU for one. */
    public static final int LITHIUM = 4; public static final double WASH = 32_000, HEAVY = 1, PUMP = 200;
    /** What a rack does, and the seconds for it; in the water it takes as long as the sea needs to fill it. */
    private enum Rack { HOME, DOWN, SOAK, UP, OVER, DIP, WASH, LIFT, BACK } private static final double[] TAKES = {0, 4, 14, 4, 3, 2, 5, 2, 3};
    private static final double DT = Ramp.TICK; private final int n; private final Rack[] rack; private final double[] at; private final int[] rich; private boolean run, full, poor; private double turn, lamps, tide, waves, sea = 1, electric, tower; private final double[] sums = new double[4];
    public SeaPlant(int sections) { n = sections; rack = new Rack[n]; java.util.Arrays.fill(rack, Rack.HOME); at = new double[n]; rich = new int[n]; var c = new ArrayList<>(List.of(Channel.state("phase"), Channel.value("lamps", 1), Channel.spin("turn", 12), Channel.value("waves", 1), Channel.value("tower", 1))); for (int i = 0; i < n; i++) { c.add(Channel.value("drop" + i, 1)); c.add(Channel.value("over" + i, 1)); c.add(Channel.value("dip" + i, 1)); c.add(Channel.value("wash" + i, 1)); } channels = List.copyOf(c); }
    public int sections() { return n; } public double tide() { return tide; } public double turn() { return turn; } public double sea() { return sea; }
    /** EU made, EU used, lithium, millibuckets of heavy water. */
    public double[] sums() { return sums.clone(); }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    @Override public boolean opens() { if (run || Math.abs(turn) > 0.01) return true; for (var r : rack) if (r != Rack.HOME) return true; return false; }
    private double part(int i) { return TAKES[rack[i].ordinal()] <= 0 ? 0 : Math.clamp(at[i] / TAKES[rack[i].ordinal()], 0, 1); }
    private void go(int i, Rack r) { rack[i] = r; at[i] = 0; }

    @Override public void step(Site s) {
        boolean on = run && s.ready() && s.zone("core"); int able = 0; while (able < n && s.zone("span/" + able / 2)) able += 2; on &= able > 0; tide = on ? s.tide() : 0; waves += ((run ? s.waves() : 0) - waves) * 0.02; sea = Math.clamp(s.sea(), 0, 1); double v = on ? tide * Math.min(1, sea * 1.2) : 0; turn += Math.clamp(v - turn, -DT / 4, DT / 4); electric = 0;
        // the wheels follow the water slowly; what they give is what is in the water, and less than a third of its speed is not enough to start
        double power = on && Math.abs(turn) > 0.25 ? EACH * able * sea * Math.pow(Math.min(Math.abs(turn), Math.abs(v)), 3) : 0, swell = on ? WAVES * able * waves * waves : 0; electric = s.generate((long) (power + swell)); sums[0] += electric;
        full = poor = false; boolean wet = on && sea > 0.3;
        for (int i = 0; i < n; i++) { at[i] += rack[i] == Rack.SOAK ? DT * (0.35 + 0.65 * Math.min(1, Math.abs(v))) : DT; double p = part(i); switch (rack[i]) {
            case HOME -> { if (wet && i < able && at[i] > 1 + 3 * i) { if (rich[i] > 0) go(i, Rack.OVER); else go(i, Rack.DOWN); } }
            case DOWN -> { if (p >= 1) go(i, Rack.SOAK); } case SOAK -> { if (p >= 1) { rich[i] = LITHIUM; go(i, Rack.UP); } else if (!run) go(i, Rack.UP); } case UP -> { if (p >= 1) go(i, run && rich[i] > 0 ? Rack.OVER : Rack.HOME); }
            case OVER -> { if (p >= 1) go(i, Rack.DIP); } case DIP -> { if (p >= 1) go(i, Rack.WASH); }
            // it is paid for while it is washed, and it stays in the tank until there is room for what comes of it
            case WASH -> { double eu = WASH / TAKES[Rack.WASH.ordinal()] * DT; if (p < 1) { double paid = s.consume((long) eu); sums[1] += paid; if (paid < eu * 0.5) { at[i] -= DT; poor = true; } } else { double got = s.give("lithium", rich[i]); sums[2] += got; rich[i] -= (int) got; if (rich[i] <= 0) go(i, Rack.LIFT); else full = true; } if (!run && p < 1 && poor) go(i, Rack.LIFT); if (!run && full) go(i, Rack.LIFT); }
            case LIFT -> { if (p >= 1) go(i, Rack.BACK); } case BACK -> { if (p >= 1) go(i, Rack.HOME); } } }
        double flow = 0; if (wet) { double want = HEAVY * able * (0.35 + 0.65 * Math.min(1, Math.abs(v))), room = s.give("heavy", 0) < 0 ? 0 : want; long eu = (long) (room * PUMP); double paid = eu > 0 ? s.consume(eu) : 0; sums[1] += paid; if (eu > 0 && paid < eu * 0.5) poor = true; double got = paid > 0 ? s.give("heavy", room * paid / eu) : 0; sums[3] += got; flow = got / (HEAVY * n); if (paid > 0 && got <= 0) full = true; }
        tower += (Math.min(1, flow) - tower) * 0.02; lamps += Math.clamp((run ? 1 : 0.12) - lamps, -DT / 2, DT / 2);
    }
    private final List<Channel> channels;
    @Override public List<Channel> channels() { return channels; }
    @Override public void read(float[] o) { o[0] = opens() ? 1 : 0; o[1] = (float) lamps; o[2] = (float) (turn * 4.5); o[3] = (float) waves; o[4] = (float) tower; for (int i = 0; i < n; i++) { float p = (float) part(i); var r = rack[i]; o[5 + 4 * i] = r == Rack.DOWN ? p : r == Rack.SOAK ? 1 : r == Rack.UP ? 1 - p : 0; o[6 + 4 * i] = r == Rack.OVER ? p : r == Rack.DIP || r == Rack.WASH || r == Rack.LIFT ? 1 : r == Rack.BACK ? 1 - p : 0; o[7 + 4 * i] = r == Rack.DIP ? p : r == Rack.WASH ? 1 : r == Rack.LIFT ? 1 - p : 0; o[8 + 4 * i] = r == Rack.WASH ? 1 : 0; } }
    @Override public double output() { return electric; }
    @Override public String phase() { return !opens() ? "rest" : !run ? "fold" : sea < 0.3 ? "wait" : Math.abs(turn) < 0.25 ? "slack" : turn > 0 ? "flood" : "ebb"; }
    @Override public String holdup() { return !run ? "" : sea < 0.3 ? "sea" : full ? "full" : poor ? "power" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("turn", turn); o.put("waves", waves); o.put("tower", tower); o.put("lamps", lamps); for (int i = 0; i < n; i++) { o.put("rack" + i, (double) rack[i].ordinal()); o.put("at" + i, at[i]); o.put("rich" + i, (double) rich[i]); } }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 0.0) > 0; turn = s.getOrDefault("turn", 0.0); waves = s.getOrDefault("waves", 0.0); tower = s.getOrDefault("tower", 0.0); lamps = s.getOrDefault("lamps", 0.0); for (int i = 0; i < n; i++) { rack[i] = Rack.values()[Math.clamp(s.getOrDefault("rack" + i, 0.0).intValue(), 0, 8)]; at[i] = s.getOrDefault("at" + i, 0.0); rich[i] = Math.clamp(s.getOrDefault("rich" + i, 0.0).intValue(), 0, LITHIUM); } }
}
