// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import java.util.List;
import java.util.Map;

/**
 * PROMETHEUS: one narrow hole, kilometres deep, far below the last layer that a player can reach. Nothing on the surface is dug away.
 * One stand of pipe after the other: drill 24 blocks down, lift the drive, put the next pipe on. What comes up is ore, for as long as
 * there is power; each thousand EU brings the same, however fast it runs, so more power is only more speed.
 */
public final class DrillPlant implements Plant {
    public enum Phase { REST, DRILL, RAISE, JOIN, SET }
    public static final double MOST = 65_536, UNIT = 24_000;
    private static final double DT = Ramp.TICK;
    private final Ramp drive = new Ramp(0.35, 0.3, 0.6), arm = new Ramp(0.9, 1.2, 4); private Phase phase = Phase.REST; private boolean run; private double time, turn, work, depth, lamps, power, full;
    public DrillPlant() { drive.set(1); }
    @Override public void order(boolean run) { this.run = run; }
    @Override public boolean ordered() { return run; }
    public double depth() { return depth; }
    private void go(Phase p) { phase = p; time = 0; }
    @Override public void step(Site s) {
        time += DT; boolean ok = run && s.zone("core"); double got = ok ? s.consume((long) Math.min(MOST, s.stored())) : 0; power += (got / MOST - power) * 0.1; work += got;
        // the ore waits in the silo; when that is full the work waits too, and nothing is lost
        full = 0; if (work >= UNIT) { double n = Math.floor(work / UNIT), put = s.give("ore", n); work -= put * UNIT; if (put < n) { full = 1; work = Math.min(work, UNIT * 4); } }
        switch (phase) {
            case REST -> { if (ok && got > 0 && s.ready()) go(Phase.DRILL); }
            case DRILL -> { if (arm.at() > 0.001 && drive.at() > 0.999) break; double down = 0.012 * Math.sqrt(power) * DT * 4; drive.step(Math.max(0, drive.at() - Math.max(down * 30, 0.02))); depth += down * 24; if (!ok) go(Phase.REST); else if (drive.at() < 0.02) go(Phase.JOIN); }
            case JOIN -> { if (time > 1.2) go(Phase.RAISE); }
            case RAISE -> { if (drive.step(1)) go(Phase.SET); }
            case SET -> { if (arm.at() > 0.999) go(ok ? Phase.DRILL : Phase.REST); }
        }
        arm.step(phase == Phase.SET ? 1 : 0); turn += Math.clamp((phase == Phase.DRILL ? power : 0) - turn, -DT / 1.2, DT / 2); lamps += Math.clamp((run ? 1 : 0.15) - lamps, -DT / 4, DT / 3);
    }
    private static final List<Channel> CHANNELS = List.of(Channel.state("phase"), Channel.value("drive", 1), Channel.value("lamps", 1), Channel.spin("turn", 14), Channel.value("arm", 1), Channel.spin("pump", 8), Channel.value("power", 1), Channel.value("heat", 1));
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) { o[0] = phase.ordinal(); o[1] = (float) drive.at(); o[2] = (float) lamps; o[3] = (float) (turn * 11); o[4] = (float) arm.at(); o[5] = (float) (power * 5); o[6] = (float) power; o[7] = (float) (turn * 0.5); }
    @Override public String phase() { return phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public String holdup() { return full > 0 ? "full" : run && power < 0.02 ? "power" : ""; }
    @Override public void save(Map<String, Double> o) { o.put("phase", (double) phase.ordinal()); o.put("run", run ? 1.0 : 0); o.put("drive", drive.at()); o.put("arm", arm.at()); o.put("work", work); o.put("depth", depth); o.put("lamps", lamps); }
    @Override public void load(Map<String, Double> s) { phase = Phase.values()[Math.clamp(s.getOrDefault("phase", 0.0).intValue(), 0, 4)]; run = s.getOrDefault("run", 0.0) > 0; drive.set(s.getOrDefault("drive", 1.0)); arm.set(s.getOrDefault("arm", 0.0)); work = s.getOrDefault("work", 0.0); depth = s.getOrDefault("depth", 0.0); lamps = s.getOrDefault("lamps", 0.0); }
}
