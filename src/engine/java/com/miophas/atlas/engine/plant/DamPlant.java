// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.List;
import java.util.Map;

/**
 * ACHELOUS: a basin in the hills. What the country gives runs in all the time; what a power house far below asks for runs out through a funnel in its middle.
 * When nobody asks, it fills up, and then the gates open and the rest goes down the steps of the dam. The size of the basin is that of the drawing: a block
 * of water is a cubic metre.
 */
public final class DamPlant implements Plant {
    /** Blocks between the lip of the funnel and the top of the gates, cubic metres between them, and cubic metres a second that count as much. */
    public static final double DEEP = 11, HOLDS = 43 * 25 * DEEP, MUCH = 32; private static final double DT = Ramp.TICK, LOW = 12;
    private final Ramp pond = new Ramp(0.16, 0.08, 0.08), gate = new Ramp(0.35, 0.3, 0.6); private boolean run = true, on; private double water, stream, drawn, drain, spill, lamps; private final double[] sums = new double[3];
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    /** The basin is let out before the building closes. A dam that is only damaged keeps its water, but nothing runs in or out until it is whole. */
    @Override public boolean opens() { return run || pond.at() > 0.0005 || gate.at() > 0.0005; }
    public double water() { return water; } public double stream() { return stream; } public double level() { return water / HOLDS; } public double drain() { return drain; } public double spill() { return spill; }
    /** Whether its basin is open, so that water can be taken. */
    public boolean open() { return on && pond.at() >= 0.98; }
    /** It was away, and this is what is in the basin now. */
    public void fill(double water) { if (water >= 0) this.water = Math.min(HOLDS, water); }
    /** What has run in, gone to the wheels and gone over the steps, in cubic metres. */
    public double[] sums() { return sums.clone(); }
    /** A power house takes water. This may happen before or after the tick of the dam itself. */
    public double draw(double n) { if (!open() || !(n > 0)) return 0; double got = Math.min(n, water); water -= got; drawn += got; sums[1] += got; return got; }
    @Override public void step(Site s) {
        on = run && s.ready() && s.zone("core"); pond.step(on || run && water > 0 ? 1 : 0); drain += (drawn / DT - drain) * 0.05; drawn = 0; double want = on && s.zone("core") ? Math.max(0, s.stream()) : 0; stream += (want - stream) * 0.05; double over = 0;
        if (on && pond.at() > 0.98) { water += want * DT; sums[0] += want * DT; over = Math.max(0, water - HOLDS); water -= over; sums[2] += over; }
        else if (!run && water > 0) { double out = Math.min(water, HOLDS / LOW * DT); water -= out; sums[2] += out; }
        spill += (over / DT - spill) * 0.03; gate.step(on && spill > 0.4 ? Math.clamp(0.35 + 0.65 * spill / MUCH, 0, 1) : 0); lamps += Math.clamp((run ? 1 : 0.1) - lamps, -0.02, 0.02);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("level", 1), Channel.value("lamps", 1), Channel.value("pond", 1), Channel.value("drain", 1), Channel.value("spill", 1), Channel.value("gate", 1), Channel.spin("swirl", 8));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = spill > 0.4 ? 2 : drain > 0.2 ? 1 : 0; o[1] = (float) level(); o[2] = (float) lamps; o[3] = (float) pond.at(); o[4] = (float) Math.min(1, Math.sqrt(drain / MUCH)); o[5] = (float) (spill < 0.1 ? 0 : Math.min(1, Math.sqrt(spill / MUCH) * 1.2)); o[6] = (float) gate.at(); o[7] = (float) (drain < 0.05 ? 0 : 0.5 + 1.6 * Math.min(1, drain / MUCH)); }
    @Override public String phase() { return !opens() ? "rest" : !run ? "fold" : pond.at() < 0.98 ? "open" : spill > 0.4 ? "spill" : drain > 0.2 ? "run" : "fill"; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("water", water); o.put("pond", pond.at()); o.put("gate", gate.at()); o.put("spill", spill); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 1.0) > 0; water = Math.clamp(s.getOrDefault("water", 0.0), 0, HOLDS); pond.set(s.getOrDefault("pond", 0.0)); gate.set(s.getOrDefault("gate", 0.0)); spill = s.getOrDefault("spill", 0.0); lamps = s.getOrDefault("lamps", 0.0); }
}
