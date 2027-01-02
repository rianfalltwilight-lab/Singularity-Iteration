// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import com.miophas.atlas.engine.motion.Spin;
import java.util.List;
import java.util.Map;

/**
 * A combined cycle. A gas turbine turns 38 % of the fuel into electricity; its exhaust boils water for a steam turbine that gets 38 %
 * of the rest. So each bucket is used twice. It follows the load, and it can always be stopped and started at no cost.
 */
public final class CombinedPlant implements Plant {
    public enum Phase { REST, PURGE, LIGHT, RUN, COOL }
    /** EU/t at full load: two thirds from the gas turbine. */
    public static final double POWER = 12_288;
    private static final double GAS = 0.38, STEAM = 0.38, FUEL = POWER / (GAS + (1 - GAS) * STEAM) * 1.06, BOILER = FUEL * 400, G = 6e5, S = 4e5;
    private static final double DT = Ramp.TICK;
    private final Spin gas = new Spin(G, 0.01), steam = new Spin(S, 0.008);
    private Phase phase = Phase.REST; private boolean run; private double time, load, boiler, flame, lamps, electric, short_; private final double[] sums = new double[4];
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    private void go(Phase p) { phase = p; time = 0; }
    public double[] sums() { return sums.clone(); }
    public double stored() { return gas.stored() + steam.stored() + boiler; }
    public double load() { return load; }
    @Override public void step(Site s) {
        time += DT; electric = 0; boolean go = run && s.zone("core"), room = s.capacity() - s.stored() > POWER * 2; double burnt = 0, lost = 0, paid = 0;
        switch (phase) {
            case REST -> { if (go && s.ready() && (s.wantsMore() || s.stored() < s.capacity() * 0.7)) go(Phase.PURGE); }
            case PURGE -> { if (!go) go(Phase.COOL); double eu = Math.min(1500, Math.max(0, G * 0.16 - gas.stored())); double got = s.consume((long) eu); paid += got; gas.add(got); if (gas.speed() > 0.38 || time > 12 && gas.speed() > 0.1) go(Phase.LIGHT); }
            case LIGHT -> { if (!go) go(Phase.COOL); else if (gas.speed() > 0.97) go(Phase.RUN); }
            case RUN -> { if (!go || !room && load < 0.06) go(Phase.COOL); }
            case COOL -> { if (go && (s.wantsMore() || s.stored() < s.capacity() * 0.5)) go(gas.speed() > 0.38 ? Phase.LIGHT : Phase.PURGE); else if (gas.speed() < 0.02) go(Phase.REST); }
        }
        // the governor: what was used, and the account back to 80 %
        double level = s.capacity() > 0 ? (double) s.stored() / s.capacity() : 1, ask = phase != Phase.RUN ? 0 : s.wantsMore() ? 1 : Math.clamp(s.delivered() / POWER + (0.8 - level) * 4, 0, 1);
        load += Math.clamp(ask - load, -DT / 6, DT / 8);
        double flow = phase == Phase.LIGHT ? FUEL * 0.22 * Math.min(1, time / 2) : phase == Phase.RUN ? FUEL * (0.05 + 0.95 * load) : 0;
        if (flow > 0) { double got = s.take("fuel", flow); burnt = got; short_ = got < flow * 0.99 ? 1 : 0; if (got <= 0 && phase == Phase.RUN && time > 1) go(Phase.COOL); }
        flame += (Math.min(1, burnt / FUEL) - flame) * 0.12;
        gas.add(burnt * GAS); boiler += burnt * (1 - GAS); lost += gas.coast() + steam.coast();
        double pull = Math.max(0, boiler - BOILER * 0.25) * 0.011; pull = Math.min(pull, FUEL * (1 - GAS) * 1.1); boiler -= pull; steam.add(pull * STEAM); lost += pull * (1 - STEAM);
        double cold = boiler * 0.0002; boiler -= cold; lost += cold;
        // told to stop: the steam goes past the turbine and the brakes take the rotors, so that the halls close in minutes and not in a quarter of an hour
        if (!run) { double off = boiler * 0.03 * DT; boiler -= off; lost += off; for (var r : new Spin[]{gas, steam}) lost -= r.add(-(r.stored() * 0.045 * DT + 1)); }
        for (var r : new Spin[]{gas, steam}) { double most = r == gas ? G : S, over = r.stored() - most; if (over > 0) { long in = s.generate((long) over); electric += in; double off = -r.add(-over); lost += off - in; } }
        lamps += Math.clamp((phase == Phase.REST ? 0.15 : 1) - lamps, -DT / 4, DT / 3);
        sums[0] += burnt + paid; sums[1] += electric; sums[2] += lost;
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("time", 200), Channel.value("lamps", 1), Channel.spin("gas", 40), Channel.spin("steam", 30), Channel.value("flame", 1), Channel.value("heat", 1), Channel.value("load", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = phase.ordinal(); o[1] = (float) Math.min(200, time); o[2] = (float) lamps; o[3] = (float) (gas.speed() * 14); o[4] = (float) (steam.speed() * 9); o[5] = (float) flame; o[6] = (float) Math.min(1, boiler / BOILER / 1.3); o[7] = (float) load; }
    @Override public double output() { return electric; }
    @Override public String phase() { return phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public String holdup() { return short_ > 0 ? "fuel" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("phase", (double) phase.ordinal()); o.put("time", time); o.put("run", run ? 1.0 : 0); o.put("gas", gas.speed()); o.put("steam", steam.speed()); o.put("boiler", boiler); o.put("load", load); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { phase = Phase.values()[Math.clamp(s.getOrDefault("phase", 0.0).intValue(), 0, 4)]; time = s.getOrDefault("time", 0.0); run = s.getOrDefault("run", 0.0) > 0; gas.set(s.getOrDefault("gas", 0.0)); steam.set(s.getOrDefault("steam", 0.0)); boiler = s.getOrDefault("boiler", 0.0); load = s.getOrDefault("load", 0.0); lamps = s.getOrDefault("lamps", 0.0); }
}
