// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.List;
import java.util.Map;

/**
 * HYPERION: a synchrotron. The magnets get cold, bunches are let in, and then field and energy rise together, because the way round
 * stays the same: as fast as there is power for it. When the beam has all its energy, the bunches meet on the target and the nuclei
 * there change. What the beam carries is never lost: if the machine is stopped, the coils keep it for the next start.
 */
public final class RingPlant implements Plant {
    public enum Phase { REST, COOL, FILL, RAMP, HIT, SLOW }
    /** EU in a full beam, and the most that the cavities can pass on in a tick. */
    public static final double BEAM = 24_000_000, MOST = 524_288;
    private static final double DT = Ramp.TICK, SPEND = BEAM / 100;
    private Phase phase = Phase.REST; private boolean run; private double time, energy, fill, field, lamps, speed, hit, beat, heat, power; private String why = "";
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    public double energy() { return energy; }
    private void go(Phase p) { phase = p; time = 0; }
    @Override public void step(Site s) {
        time += DT; boolean ok = run && s.zone("core") && s.ready(); double got = 0; hit = Math.max(0, hit - DT * 3); why = "";
        if (!ok && phase != Phase.REST && phase != Phase.SLOW) go(Phase.SLOW);
        switch (phase) {
            case REST -> { if (ok) go(Phase.COOL); }
            case COOL -> { if (time > 3) go(Phase.FILL); }
            case FILL -> { fill = Math.min(1, fill + DT / 3); if (fill >= 1) go(Phase.RAMP); }
            case RAMP -> { got = s.consume((long) Math.min(Math.min(MOST, s.stored()), Math.ceil(BEAM - energy))); energy += got; if (energy >= BEAM) go(Phase.HIT); else if (got < 1) why = "power"; }
            case HIT -> { double want = Math.min(energy, SPEND), used = s.give("beam", want); energy -= used; if (used < 1) why = "target"; else if ((beat += DT) >= 0.5) { beat -= 0.5; hit = 1; } if (energy < 1) { energy = 0; fill = 0.35; go(Phase.FILL); } }
            case SLOW -> { fill = Math.max(0, fill - DT / 1.5); if (fill <= 0 && speed < 0.05) go(Phase.REST); }
        }
        boolean on = phase != Phase.REST && phase != Phase.SLOW; double e = energy / BEAM; field += Math.clamp((on ? 0.12 + 0.88 * e : 0) - field, -DT / 1.5, DT / 1.2); speed += Math.clamp((on && fill > 0.02 ? 0.35 + 0.65 * e : 0) - speed, -DT / 1.4, DT / 1.5);
        power += (got / MOST - power) * 0.15; heat += ((phase == Phase.HIT && why.isEmpty() ? 1 : 0.3 * power) - heat) * DT / 2; lamps += Math.clamp((run ? 1 : 0.15) - lamps, -DT / 4, DT / 3);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("lamps", 1), Channel.value("beam", 1), Channel.spin("bunch", 8), Channel.value("field", 1), Channel.value("hit", 1), Channel.value("heat", 1), Channel.spin("wheel", 4), Channel.value("power", 1), Channel.value("fill", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = phase.ordinal(); o[1] = (float) lamps; o[2] = (float) (energy / BEAM); o[3] = (float) (speed * 7.5); o[4] = (float) field; o[5] = (float) hit; o[6] = (float) heat; o[7] = (float) (Math.min(1, field * 3) * 3.2); o[8] = (float) power; o[9] = (float) fill; }
    @Override public String phase() { return phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public String holdup() { return why; }
    @Override public void save(Map<String, Double> o) { o.put("phase", (double) phase.ordinal()); o.put("run", run ? 1.0 : 0); o.put("energy", energy); o.put("fill", fill); o.put("field", field); o.put("speed", speed); o.put("lamps", lamps); o.put("time", time); }
    @Override public void load(Map<String, Double> s) { phase = Phase.values()[Math.clamp(s.getOrDefault("phase", 0.0).intValue(), 0, 5)]; run = s.getOrDefault("run", 0.0) > 0; energy = Math.clamp(s.getOrDefault("energy", 0.0), 0, BEAM); fill = Math.clamp(s.getOrDefault("fill", 0.0), 0, 1); field = Math.clamp(s.getOrDefault("field", 0.0), 0, 1); speed = Math.clamp(s.getOrDefault("speed", 0.0), 0, 1); lamps = s.getOrDefault("lamps", 0.0); time = s.getOrDefault("time", 0.0); }
}
