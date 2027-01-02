// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Spin;
import java.util.List;
import java.util.Map;

/**
 * The drive array: a wheel in a ring of copper. It takes up what is left over and gives it back as fast as it is asked for; its speed
 * is what it holds. A wheel that turns loses a little to the air, so it is for minutes and not for days.
 */
public final class SpinPlant implements Plant {
    /** EU in one layer at full speed, and how much each layer moves in a tick. */
    public static final double HOLDS = 4_000_000, FLOW = 2_048;
    private final int layers; private final Spin wheel; private boolean run, ready; private double lamps, flow, made; private final double[] sums = new double[3];
    public SpinPlant(int layers) { this.layers = layers; wheel = new Spin(HOLDS * layers, 0.0006); }
    public double stored() { return wheel.stored(); } public double[] sums() { return sums.clone(); }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    @Override public boolean opens() { return run || wheel.speed() > 0.01; }
    @Override public void step(Site s) {
        made = 0; ready = s.ready(); double most = FLOW * layers, level = s.capacity() > 0 ? (double) s.stored() / s.capacity() : 1, f = 0, burnt = 0;   // burnt: what a full account does not take while the wheel stops goes into the brakes
        // full accounts fill the wheel, empty ones are filled by it; on the way to a stop all of it goes back
        if (ready && run && !s.wantsMore() && level > 0.55 && wheel.speed() < 1) { double got = s.consume((long) Math.min(most, Math.ceil(HOLDS * layers - wheel.stored()))); wheel.add(got); sums[0] += got; f = got / most; }
        else if (wheel.stored() > 0 && (s.wantsMore() || level < 0.45 || !run)) { double give = Math.floor(Math.min(most * (run ? 1 : 8), wheel.stored())); long in = s.generate((long) give); wheel.add(-in); made = in; sums[1] += in; f = -in / most; if (!run && in < give) { wheel.add(in - give); burnt = give - in; } }
        double lost = wheel.coast() + burnt; if (!run && wheel.speed() < 0.06) { lost += wheel.stored(); wheel.set(0); } sums[2] += lost; flow += (f - flow) * 0.1; lamps += Math.clamp((run ? 1 : 0.15) - lamps, -0.02, 0.02);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.spin("spin", 30), Channel.value("lamps", 1), Channel.value("level", 1), Channel.value("lift", 1), Channel.value("fall", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = opens() ? 1 : 0; o[1] = (float) (wheel.speed() * 9); o[2] = (float) lamps; o[3] = (float) (wheel.speed() * wheel.speed()); o[4] = (float) Math.clamp(flow, 0, 1); o[5] = (float) Math.clamp(-flow, 0, 1); }
    @Override public double output() { return made; }
    @Override public String phase() { return !opens() ? "rest" : !ready ? "open" : flow > 0.02 ? "lift" : flow < -0.02 ? "fall" : "hold"; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("wheel", wheel.speed()); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 0.0) > 0; wheel.set(s.getOrDefault("wheel", 0.0)); lamps = s.getOrDefault("lamps", 0.0); }
}
