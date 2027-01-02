// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.List;
import java.util.Map;

/**
 * TETHYS: two basins and a machine between them that is pump and turbine. What is stored is the account itself, and the water stands as
 * high as that number says. Rain and a river bring water of their own, and that is energy for nothing.
 */
public final class PumpPlant implements Plant {
    private static final double DT = Ramp.TICK;
    private final Ramp level = new Ramp(0.05, 0.02, 0.02), low = new Ramp(0.05, 0.02, 0.02), gate = new Ramp(0.4, 0.4, 0.8); private boolean run = true; private double flow, turn, lamps, last = -1, rain, came;
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    /** Both basins are let out before the building closes. */
    @Override public boolean opens() { return run || level.at() > 0.0005 || low.at() > 0.0005 || Math.abs(turn) > 0.01 || gate.at() > 0.0005; }
    public double level() { return level.at(); }
    @Override public void step(Site s) {
        double full = s.capacity() > 0 ? Math.clamp((double) s.stored() / s.capacity(), 0, 1) : 0; if (last < 0) last = full; boolean on = run && s.ready() && s.zone("core");
        rain = on ? s.inflow() : 0; came = rain >= 1 ? s.generate((long) rain) : 0;
        level.step(on ? Math.round(full * 4096) / 4096.0 : 0); low.step(on ? 0.15 + 0.7 * (1 - Math.round(full * 4096) / 4096.0) : 0); gate.step(on ? 1 : 0);
        double by = full - last - (s.capacity() > 0 ? came / s.capacity() : 0), f = Math.signum(by) * Math.min(1, Math.sqrt(Math.abs(by) * 4000)); flow += ((on ? f : 0) - flow) * 0.06; last = full; double to = Math.abs(flow) < 0.01 ? came > 0 ? -0.12 : 0 : Math.signum(flow) * (0.3 + 0.7 * Math.abs(flow)); turn += Math.clamp(to - turn, -DT / 3, DT / 3);
        lamps += Math.clamp((s.zone("core") && run ? 1 : 0.1) - lamps, -0.02, 0.02);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("level", 1), Channel.value("lamps", 1), Channel.spin("turn", 12), Channel.value("low", 1), Channel.value("lift", 1), Channel.value("fall", 1), Channel.value("gate", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = flow > 0.02 ? 1 : flow < -0.02 ? 2 : came > 0 ? 3 : 0; o[1] = (float) level.at(); o[2] = (float) lamps; o[3] = (float) (turn * 7); o[4] = (float) low.at(); o[5] = (float) Math.max(0, turn); o[6] = (float) Math.max(0, -turn); o[7] = (float) gate.at(); }
    @Override public double output() { return came; }
    @Override public String phase() { return flow > 0.02 ? "lift" : flow < -0.02 ? "fall" : came > 0 ? "rain" : "hold"; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("level", level.at()); o.put("low", low.at()); o.put("gate", gate.at()); o.put("turn", turn); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 1.0) > 0; level.set(s.getOrDefault("level", 0.0)); low.set(s.getOrDefault("low", 0.0)); gate.set(s.getOrDefault("gate", 0.0)); turn = s.getOrDefault("turn", 0.0); lamps = s.getOrDefault("lamps", 0.0); }
}
