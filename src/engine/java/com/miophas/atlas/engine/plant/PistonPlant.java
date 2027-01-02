// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.List;
import java.util.Map;

/**
 * The free-piston generator, one block. Two pistons fly towards each other, squeeze the charge until it burns by itself, and are thrown
 * apart; magnets on them pass through coils. No crank, no oil, no start-up time worth a word. It burns only what somebody uses: when
 * the store is full the pistons stand still and the fuel stays in the slot.
 */
public final class PistonPlant implements Plant {
    public static final double POWER = 48;
    private final Ramp stroke = new Ramp(1.4, 3, 12);
    private boolean run = true; private double heat, made, dry;
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    @Override public void step(Site s) {
        made = 0; boolean want = run && s.capacity() - s.stored() >= POWER; double eu = 0;
        if (want) { eu = s.take("fuel", POWER); dry = eu < POWER ? 1 : 0; }
        stroke.step(eu > 0 ? 1 : 0); if (eu > 0) made = s.generate(Math.round(eu));
        heat += ((eu > 0 ? 1 : 0) - heat) * 0.02;
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.spin("beat", 40), Channel.value("stroke", 1), Channel.value("heat", 1), Channel.value("lamps", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = made > 0 ? 1 : 0; o[1] = (float) (stroke.at() * 22); o[2] = (float) stroke.at(); o[3] = (float) heat; o[4] = run ? 1 : 0.3f; }
    @Override public double output() { return made; }
    @Override public String phase() { return made > 0 ? "run" : "rest"; }
    @Override public String holdup() { return dry > 0 ? "fuel" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("run", run ? 1.0 : 0); o.put("heat", heat); o.put("stroke", stroke.at()); }
    @Override public void load(Map<String, Double> s) { run = s.getOrDefault("run", 1.0) > 0; heat = s.getOrDefault("heat", 0.0); stroke.set(s.getOrDefault("stroke", 0.0)); }
}
