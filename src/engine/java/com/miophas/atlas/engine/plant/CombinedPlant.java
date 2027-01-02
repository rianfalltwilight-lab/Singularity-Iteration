// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import com.miophas.atlas.engine.motion.Spin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A combined cycle. A gas turbine turns 38 % of the fuel into electricity; its exhaust boils water for a steam turbine that gets 38 %
 * of the rest. So each bucket is used twice. It follows the load, and it can always be stopped and started at no cost. With a second gas
 * turbine the plant starts that one only when the first has no more to give, and both then share the work.
 */
public final class CombinedPlant implements Plant {
    public enum Phase { REST, PURGE, LIGHT, RUN, COOL }
    /** EU/t of one line at full load: two thirds from the gas turbine. */
    public static final double POWER = 12_288;
    private static final double GAS = 0.38, STEAM = 0.38, FUEL = POWER / (GAS + (1 - GAS) * STEAM) * 1.06, BOILER = FUEL * 400, G = 6e5, S = 4e5;
    private static final double DT = Ramp.TICK;
    /** A gas turbine with its burners. */
    private static final class Line { final Spin gas = new Spin(G, 0.01); Phase phase = Phase.REST; double time, load, flame; void go(Phase p) { phase = p; time = 0; } }
    private final Line[] lines; private final Spin steam = new Spin(S, 0.008); private final List<Channel> channels;
    private boolean run; private double boiler, lamps, electric, short_; private final double[] sums = new double[4];
    public CombinedPlant() { this(1); }
    public CombinedPlant(int n) {
        lines = new Line[n]; for (int i = 0; i < n; i++) lines[i] = new Line(); var c = new ArrayList<Channel>(List.of(Channel.state("phase"), Channel.value("time", 200), Channel.value("lamps", 1), Channel.spin("gas", 40), Channel.spin("steam", 30), Channel.value("flame", 1), Channel.value("heat", 1), Channel.value("load", 1)));
        for (int i = 2; i <= n; i++) { c.add(Channel.spin("gas" + i, 40)); c.add(Channel.value("flame" + i, 1)); } channels = List.copyOf(c);
    }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    public double[] sums() { return sums.clone(); }
    public double stored() { double s = steam.stored() + boiler; for (var l : lines) s += l.gas.stored(); return s; }
    public double load() { double s = 0; for (var l : lines) s += l.load; return s / lines.length; }
    public int running() { int n = 0; for (var l : lines) if (l.phase == Phase.RUN) n++; return n; }
    @Override public void step(Site s) {
        electric = short_ = 0; int n = lines.length; boolean go = run && s.zone("core"), room = s.capacity() - s.stored() > POWER * 2 * n; double burnt = 0, lost = 0, paid = 0;
        // the governor: what was used, and the account back to 80 %; counted in lines
        double level = s.capacity() > 0 ? (double) s.stored() / s.capacity() : 1, want = s.wantsMore() ? n : Math.clamp(s.delivered() / POWER + (0.8 - level) * 4 * n, 0, n); int on = running();
        for (int i = 0; i < n; i++) {
            var l = lines[i]; l.time += DT; var before = i == 0 ? null : lines[i - 1]; boolean first = i == 0, more = !first && before.phase == Phase.RUN && before.load > 0.95 && want > i + 0.05;
            switch (l.phase) {
                case REST -> { if (go && s.ready() && (first ? s.wantsMore() || s.stored() < s.capacity() * 0.7 : more)) l.go(Phase.PURGE); }
                case PURGE -> { if (!go) l.go(Phase.COOL); double got = s.consume((long) Math.min(1500, Math.max(0, G * 0.16 - l.gas.stored()))); paid += got; l.gas.add(got); if (l.gas.speed() > 0.38 || l.time > 12 && l.gas.speed() > 0.1) l.go(Phase.LIGHT); }
                case LIGHT -> { if (!go) l.go(Phase.COOL); else if (l.gas.speed() > 0.97) l.go(Phase.RUN); }
                case RUN -> { if (!go || (first ? !room && l.load < 0.06 : l.time > 20 && want < i - 0.2)) l.go(Phase.COOL); }
                case COOL -> { if (go && (first ? s.wantsMore() || s.stored() < s.capacity() * 0.5 : more)) l.go(l.gas.speed() > 0.38 ? Phase.LIGHT : Phase.PURGE); else if (l.gas.speed() < 0.02) l.go(Phase.REST); }
            }
            l.load += Math.clamp((l.phase == Phase.RUN ? Math.clamp(want / Math.max(1, on), 0, 1) : 0) - l.load, -DT / 6, DT / 8);
            double flow = l.phase == Phase.LIGHT ? FUEL * 0.22 * Math.min(1, l.time / 2) : l.phase == Phase.RUN ? FUEL * (0.05 + 0.95 * l.load) : 0, got = 0;
            if (flow > 0) { got = s.take("fuel", flow); if (got < flow * 0.99) short_ = 1; if (got <= 0 && l.phase == Phase.RUN && l.time > 1) l.go(Phase.COOL); }
            l.flame += (Math.min(1, got / FUEL) - l.flame) * 0.12; burnt += got; l.gas.add(got * GAS); boiler += got * (1 - GAS); lost += l.gas.coast();
            // told to stop: the brakes take the rotors, so that the halls close in minutes and not in a quarter of an hour
            if (!run) lost -= l.gas.add(-(l.gas.stored() * 0.045 * DT + 1)); lost += out(s, l.gas, G);
        }
        lost += steam.coast(); double pull = Math.min(Math.max(0, boiler - BOILER * 0.25) * 0.011, FUEL * (1 - GAS) * 1.1 * n); boiler -= pull; steam.add(pull * STEAM); lost += pull * (1 - STEAM);
        double cold = boiler * (run ? 0.0002 : 0.0002 + 0.03 * DT); boiler -= cold; lost += cold; if (!run) lost -= steam.add(-(steam.stored() * 0.045 * DT + 1)); lost += out(s, steam, S);
        boolean rest = true; for (var l : lines) rest &= l.phase == Phase.REST; lamps += Math.clamp((rest ? 0.15 : 1) - lamps, -DT / 4, DT / 3); sums[0] += burnt + paid; sums[1] += electric; sums[2] += lost;
    }
    /** What a rotor has above its speed becomes electricity. Returns what found no room. */
    private double out(Site s, Spin r, double most) { double over = r.stored() - most; if (over <= 0) return 0; long in = s.generate((long) over); electric += in; return -r.add(-over) - in; }
    /** The line that is furthest speaks for the plant. */
    private Line front() { var f = lines[0]; for (var l : lines) if (l.phase == Phase.RUN || f.phase == Phase.REST) f = f.phase == Phase.RUN ? f : l; return f; }
    @Override public List<Channel> channels() { return channels; }
    @Override public void read(float[] o) {
        var f = front(); o[0] = f.phase.ordinal(); o[1] = (float) Math.min(200, f.time); o[2] = (float) lamps; o[3] = (float) (lines[0].gas.speed() * 14); o[4] = (float) (steam.speed() * 9); o[5] = (float) lines[0].flame; o[6] = (float) Math.min(1, boiler / BOILER / 1.3 / lines.length); o[7] = (float) load();
        for (int i = 1; i < lines.length; i++) { o[6 + 2 * i] = (float) (lines[i].gas.speed() * 14); o[7 + 2 * i] = (float) lines[i].flame; }
    }
    @Override public double output() { return electric; }
    @Override public String phase() { return front().phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public String holdup() { return short_ > 0 ? "fuel" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("steam", steam.speed()); o.put("boiler", boiler); o.put("lamps", lamps); for (int i = 0; i < lines.length; i++) { var l = lines[i]; o.put("phase" + i, (double) l.phase.ordinal()); o.put("time" + i, l.time); o.put("gas" + i, l.gas.speed()); o.put("load" + i, l.load); } }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 0.0) > 0; steam.set(s.getOrDefault("steam", 0.0)); boiler = s.getOrDefault("boiler", 0.0); lamps = s.getOrDefault("lamps", 0.0); for (int i = 0; i < lines.length; i++) { var l = lines[i]; l.phase = Phase.values()[Math.clamp(s.getOrDefault("phase" + i, 0.0).intValue(), 0, 4)]; l.time = s.getOrDefault("time" + i, 0.0); l.gas.set(s.getOrDefault("gas" + i, 0.0)); l.load = s.getOrDefault("load" + i, 0.0); } }
}
