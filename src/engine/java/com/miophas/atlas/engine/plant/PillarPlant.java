// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.List;
import java.util.Map;

/**
 * The pillar: a mountain of concrete that is lifted when there is power to spare and let down when it is needed. What is stored is the
 * account itself; the height of the weight is that number, so one sees from far away how much is left.
 */
public final class PillarPlant implements Plant {
    private final Ramp height = new Ramp(0.06, 0.02, 0.02); private double flow, lamps, last = -1; private boolean run = true;
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    /** The weight goes down to its foot before the pillar closes. */
    @Override public boolean opens() { return run || height.at() > 0.0005; }
    @Override public void step(Site s) {
        double level = s.capacity() > 0 ? Math.clamp((double) s.stored() / s.capacity(), 0, 1) : 0; if (last < 0) last = level;
        height.step(run && s.ready() ? Math.round(level * 4096) / 4096.0 : 0); double f = Math.signum(level - last) * Math.min(1, Math.sqrt(Math.abs(level - last) * 4000)); flow += (f - flow) * 0.06; last = level;
        lamps += Math.clamp((s.zone("core") ? 1 : 0.1) - lamps, -0.02, 0.02);
    }
    public double height() { return height.at(); }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("height", 1), Channel.value("lamps", 1), Channel.value("lift", 1), Channel.value("fall", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = flow > 0.02 ? 1 : flow < -0.02 ? 2 : 0; o[1] = (float) height.at(); o[2] = (float) lamps; o[3] = (float) Math.max(0, flow); o[4] = (float) Math.max(0, -flow); }
    @Override public String phase() { return flow > 0.02 ? "lift" : flow < -0.02 ? "fall" : "hold"; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("height", height.at()); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 1.0) > 0; height.set(s.getOrDefault("height", 0.0)); last = height.at(); lamps = s.getOrDefault("lamps", 0.0); }
}
