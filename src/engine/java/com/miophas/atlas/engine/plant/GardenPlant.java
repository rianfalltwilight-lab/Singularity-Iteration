// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import com.miophas.atlas.engine.motion.Spin;
import java.util.List;
import java.util.Map;

/**
 * The sunflower field: mirrors that send the sun to one place on a tower. Melted salt carries the heat down into a tank and waits
 * there, so the turbine runs by what people need and not by where the sun is, through the whole night as well.
 */
public final class GardenPlant implements Plant {
    public enum Phase { REST, AIM, TRACK, STORE, NIGHT }
    /** Heat of one mirror in full sun, EU/t, and what the turbine makes of heat. */
    public static final double MIRROR = 360, TURBINE = 0.44;
    private static final double DT = Ramp.TICK;
    private final int mirrors; private final double most, tank, rotor; private final Spin spin; private final Ramp aim = new Ramp(0.12, 0.05, 0.05);
    private Phase phase = Phase.REST; private boolean run = true; private double hot, face, lamps, electric, load, seen; private final double[] sums = new double[3];
    public GardenPlant(int mirrors) { this.mirrors = mirrors; most = mirrors * MIRROR * TURBINE; tank = mirrors * MIRROR * 9000; rotor = most * 60; spin = new Spin(rotor, 0.006); }
    public double power() { return most; }
    public double level() { return hot / tank; }
    public double stored() { return hot + spin.stored(); }
    public double[] sums() { return sums.clone(); }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    @Override public void step(Site s) {
        electric = 0; double lost = 0, high = Math.max(0, s.sun()[1]), light = s.daylight() * Math.min(1, high * 3.5); boolean up = run && s.zone("core") && light > 0.03;
        boolean full = hot > tank * 0.995; aim.step(up ? full ? 0.72 : 1 : 0);   // full tank: the mirrors look past the tower, they do not fold
        double on = aim.at() > 0.9 ? (aim.at() - 0.9) * 10 : 0, field = s.zone("field") ? 1 : 0, in = mirrors * MIRROR * light * on * field * (0.72 + 0.28 * high);
        in = Math.min(in, tank - hot); hot += in; face += ((in > 0 ? Math.min(1, light * on) : 0) - face) * 0.03;
        double level = s.capacity() > 0 ? (double) s.stored() / s.capacity() : 1, ask = !run ? 0 : s.wantsMore() ? 1 : Math.clamp(s.delivered() / most + (0.8 - level) * 3, 0, 1);
        load += Math.clamp(ask - load, -DT / 10, DT / 10); double take = Math.min(hot, most / TURBINE * load * Math.min(1, hot / (tank * 0.02))); hot -= take; spin.add(take * TURBINE); lost += take * (1 - TURBINE);
        double over = spin.stored() - rotor; if (over > 0) { long g = s.generate((long) over); electric = g; spin.add(-over); lost += over - g; } lost += spin.coast(); double cool = hot * 2e-7; hot -= cool; lost += cool;
        phase = !run ? Phase.REST : up ? aim.at() < 0.9 && !full ? Phase.AIM : full ? Phase.STORE : Phase.TRACK : load > 0.01 && hot > 0 ? Phase.NIGHT : Phase.REST; seen = light;
        lamps += Math.clamp((run ? 1 : 0.15) - lamps, -DT / 4, DT / 3); sums[0] += in; sums[1] += electric; sums[2] += lost;
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("aim", 1), Channel.value("lamps", 1), Channel.value("heat", 1), Channel.value("level", 1), Channel.spin("spin", 12), Channel.value("load", 1), Channel.value("light", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = phase.ordinal(); o[1] = (float) aim.at(); o[2] = (float) lamps; o[3] = (float) face; o[4] = (float) (hot / tank); o[5] = (float) (spin.speed() * 9); o[6] = (float) load; o[7] = (float) seen; }
    @Override public double output() { return electric; }
    @Override public String phase() { return phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("hot", hot / tank); o.put("aim", aim.at()); o.put("spin", spin.speed()); o.put("load", load); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 1.0) > 0; hot = s.getOrDefault("hot", 0.0) * tank; aim.set(s.getOrDefault("aim", 0.0)); spin.set(s.getOrDefault("spin", 0.0)); load = s.getOrDefault("load", 0.0); lamps = s.getOrDefault("lamps", 0.0); }
}
