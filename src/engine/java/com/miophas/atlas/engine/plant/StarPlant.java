// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import com.miophas.atlas.engine.motion.Ramp;
import com.miophas.atlas.engine.motion.Spin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * HELIOS: a star that is held by light.
 *
 * <p><b>Why it can exist.</b> A real star is held by its weight. This one is far too light for that, so its own light does the work:
 * 24 coherent emitters on twelve arms make a standing wave around it, and that wave is a mirror. Light that wants to leave is thrown
 * back and presses on the gas. The only invented thing is the one that the whole mod is built on, coherent confinement.
 * <p><b>Why it must be large.</b> What it makes grows with its volume, what it loses with its surface. A small one goes out.
 * <p><b>Why it cannot destroy anything.</b> It holds about as much energy as it makes in one second. Without the mirror it grows, gets
 * cold and stops burning; the basin below is made to take that one second.
 * <p><b>How it is steered.</b> The hotter the gas, the more light the mirror lets through, so the temperature holds itself. How much
 * hydrogen is in it sets the power. That changes slowly; the account and the flywheels bridge the seconds in between.
 */
public final class StarPlant implements Plant {
    public enum Phase { REST, CHECK, CHARGE, CLOSE, LOCK, SEED, SQUEEZE, IGNITE, RISE, RUN, COOL, OPEN, DUMP }

    /** EU/t of fusion, at the design point. 49 % of it becomes electricity in the cells on the arms, and with four halls another 26 %. */
    public static final double FUSION = 1.344e9;
    public static final double LIGHT = 0.75, CELLS = 0.65, TURBINES = 0.5;
    /** EU in the gas at the design point: what it makes in one second. */
    public static final double HEAT = FUSION * 20;
    /** EU in the flywheels below the basin: one ignition. */
    public static final double FLYWHEELS = 3e10;
    private static final double CHARGE_RATE = 6e7, FIELD_COST = 1.2e7, BASIN = 6e10, SEED = 0.34;
    public static final int ARMS = 12, HALLS = 4;
    private static final double DT = Ramp.TICK;

    private Phase phase = Phase.REST;
    private double time, pace = 1;
    private boolean run, lit;
    private final Ramp[] arms = new Ramp[ARMS / 2];
    private final double[] held = new double[ARMS / 2];      // how well each pair of emitters is in step, 0..1
    private final Ramp needle = new Ramp(0.9, 1.5, 5);      // the needle that feeds and lights it: 0 down in the basin, 1 near the middle
    private final Spin wheels = new Spin(FLYWHEELS, 0.00004);
    private final Spin[] halls = new Spin[HALLS];
    private double gas, heat, radius, swell, basin, lamps, want, flash = 99, water = 1;
    private double hold, made, electric, bridge, cells, turbines, spilled, lost, paid;
    private final double[] sums = new double[6];             // fusion, electric, spilled, lost to air, paid in, left in the account

    public StarPlant() {
        for (int i = 0; i < arms.length; i++) { arms[i] = new Ramp(0.085, 0.03, 0.03); arms[i].set(0); }
        for (int i = 0; i < halls.length; i++) halls[i] = new Spin(4e8, 0.004);
    }

    @Override public void order(boolean run) { if (run != this.run) { this.run = run; if (run && phase == Phase.COOL && gas > 0.2) go(Phase.RUN); } }
    @Override public boolean ordered() { return run; }
    @Override public void trip() { run = false; if (phase.ordinal() >= Phase.SEED.ordinal() && phase.ordinal() <= Phase.COOL.ordinal()) go(Phase.DUMP); }
    /** It stays unfolded until the last wheel stands still. */
    @Override public boolean opens() { if (run || phase != Phase.REST || wheels.speed() > 0.001) return true; for (var h : halls) if (h.speed() > 0.02) return true; return false; }
    public Phase state() { return phase; }
    private void go(Phase next) { phase = next; time = 0; }

    /** The mirror: 1 when every pair is in step. */
    public double coherence() { double s = 0; for (double h : held) s += h; return s / held.length; }
    public double temperature() { return gas < 1e-6 ? 0 : heat / (gas * HEAT); }
    public double radius() { return radius; }
    public double gas() { return gas; }
    public double stored() { double s = heat + basin + hold + wheels.stored(); for (var h : halls) s += h.stored(); return s; }
    public double[] sums() { return sums.clone(); }
    public double charge() { return wheels.stored() / FLYWHEELS; }
    public double arm(int pair) { return arms[pair].at(); }
    public double basin() { return basin / BASIN; }
    public double hall(int i) { return halls[i].speed(); }

    /** How fast hydrogen burns at temperature {@code x} (1: the design point), from the shape of the Gamow peak. */
    static double burn(double x) { return x < 0.05 ? 0 : Math.pow(x, -2 / 3.0) * Math.exp(-6 * (Math.pow(x, -1 / 3.0) - 1)); }

    @Override public void step(Site site) {
        time += DT; flash += DT; made = electric = cells = turbines = spilled = lost = paid = 0; double back = 0;
        boolean whole = site.zone("core") && site.zone("arms");
        if (!whole && phase.ordinal() > Phase.REST.ordinal()) { if (phase.ordinal() >= Phase.SEED.ordinal() && phase.ordinal() <= Phase.COOL.ordinal()) go(Phase.DUMP); else if (phase != Phase.OPEN && phase != Phase.DUMP) go(Phase.OPEN); }
        pace = lit ? 1.8 : 1;
        boolean closed = true, open = true;
        for (var a : arms) { closed &= a.at() == 1; open &= a.at() == 0; }
        int lock = 0;
        switch (phase) {
            case REST -> { if (run && whole) go(Phase.CHECK); }
            case CHECK -> { if (!run) go(Phase.OPEN); else if (time * pace > 6 && site.ready()) go(Phase.CHARGE); }
            case CHARGE -> { if (!run) go(Phase.OPEN); else if (charge() > 0.985) go(Phase.CLOSE); }
            case CLOSE -> { if (!run) go(Phase.OPEN); else if (closed) go(Phase.LOCK); }
            case LOCK -> { if (!run) go(Phase.OPEN); lock = (int) (time * pace / 1.1) + 1; if (coherence() > 0.985) go(Phase.SEED); }
            case SEED -> { lock = 9; if (!run) go(Phase.DUMP); else if (gas >= SEED * 0.995) go(Phase.SQUEEZE); }
            case SQUEEZE -> { lock = 9; if (!run || charge() < 0.02 && temperature() < 0.8) go(Phase.DUMP); else if (temperature() > 0.96 && radius < 0.42) { go(Phase.IGNITE); flash = 0; } }
            case IGNITE -> { lock = 9; if (time > 3) go(Phase.RISE); }
            case RISE -> { lock = 9; lit = true; if (!run) go(Phase.COOL); else if (time > 24) go(Phase.RUN); }
            case RUN -> { lock = 9; if (!run || gas < 0.2) go(Phase.COOL); }
            case COOL -> { lock = 9; if (gas < 0.02) go(Phase.OPEN); }
            case DUMP -> { if (radius < 0.02 && time > 4) go(Phase.OPEN); }
            case OPEN -> { if (run && whole) go(Phase.CHECK); else if (open) go(Phase.REST); }
        }
        // ---- lights, arms, emitters
        double bright = phase == Phase.REST ? 0.12 : 1; lamps += Math.clamp(bright - lamps, -DT / 6, DT / 5);
        boolean shut = phase.ordinal() >= Phase.CLOSE.ordinal() && phase != Phase.OPEN;
        for (int i = 0; i < arms.length; i++) {
            // opposite arms always move together, so the foundation is never pushed to one side; the pairs follow one another
            if (!shut || time > i * 0.9 / pace || phase != Phase.CLOSE) arms[i].step(shut ? 1 : 0);
        }
        needle.step(switch (phase) { case LOCK -> 0.55; case SEED, SQUEEZE, IGNITE -> Math.clamp(1.03 - 0.45 * radius, 0, 0.96); default -> 0; });
        double field = 0;
        for (int i = 0; i < held.length; i++) {
            boolean on = i < lock;
            // an oscillator that is pulled into step: slow at first, then it snaps in
            held[i] = on ? Math.min(1, held[i] + (0.02 + held[i] * (1 - held[i]) * 3.2) * DT * pace + (held[i] > 0.97 ? DT : 0)) : Math.max(0, held[i] - DT * (phase == Phase.DUMP ? 6 : 0.8));
            field += held[i];
        }
        field /= held.length;
        // ---- own needs: first from what it made itself, then from the account, then from the flywheels; a blackout outside does not reach the star
        double need = FIELD_COST * field + (phase == Phase.REST ? 0 : 2e5), own = Math.min(hold, need), bought = own < need ? site.consume((long) Math.ceil(need - own)) : 0, got = own + Math.min(bought, need - own);
        hold += bought - got; paid += bought; double rest = need - got; if (rest > 0) rest += wheels.add(-rest);
        lost += need - Math.max(0, rest);
        double mirror = field * (rest > need * 0.02 ? 0.5 : 1);
        if (rest > need * 0.02 && gas > 0.01 && phase != Phase.DUMP) go(Phase.DUMP);
        // ---- flywheels: filled before the start, and again as soon as the star can spare it
        boolean fill = phase == Phase.CHECK || phase == Phase.CHARGE || phase == Phase.RUN && gas > 0.3 && site.stored() > site.capacity() * 0.45;
        if (fill && charge() < 1) { double eu = Math.min(CHARGE_RATE, FLYWHEELS * 1.0001 - wheels.stored()), in = site.consume((long) eu); wheels.add(in); paid += in; }
        // asked to stand still: what is left in the wheels goes back to its owner, and only then can they be folded
        if (phase == Phase.REST && !run && wheels.stored() > 0) { if (wheels.speed() < 0.02) { lost += wheels.stored(); wheels.set(0); } else back = -wheels.add(-CHARGE_RATE * 2); }
        lost += wheels.coast();
        // ---- hydrogen
        double target = switch (phase) { case SEED, SQUEEZE, IGNITE -> SEED; case RISE, RUN -> want; default -> 0; };
        double up = phase == Phase.SEED ? SEED / 5 : 1 / 15.0, down = phase == Phase.COOL ? 1 / 14.0 : phase == Phase.DUMP ? 1 / 3.0 : 1 / 30.0;
        double add = Math.clamp(target - gas, -down * DT, up * DT);
        if (phase.ordinal() >= Phase.SEED.ordinal() && phase.ordinal() <= Phase.RUN.ordinal()) { double ask = 100 * Math.max(0.05, gas * gas); water += Math.clamp(site.take("water", ask) / ask - water, -0.02, 0.05); if (water < 0.5) add = Math.min(add, -down * DT * (0.5 - water)); }
        double before = gas; gas = Math.max(0, gas + add); if (gas < before) { double out = heat * (before - gas) / before; heat -= out; basin += out; }
        // ---- the gas, in four small steps
        for (int k = 0; k < 4; k++) {
            double x = temperature(), push = 0;
            if (phase == Phase.SQUEEZE) { push = Math.min(wheels.stored(), FUSION * 0.9 / 4 * Math.clamp((0.86 - radius) / 0.4, 0.04, 1)); wheels.add(-push); heat += push; } // the field presses first; the pulse grows as the gas gets small enough to hold its heat
            double fusion = phase == Phase.DUMP ? 0 : FUSION / 4 * gas * gas * burn(Math.min(x, 1.6)) * mirror;
            double leak = heat / 20 / 4 * Math.max(0.2, 1 + 3 * (x - 1)) / Math.max(0.05, mirror);
            leak = Math.min(heat + fusion, phase == Phase.DUMP ? Math.max(leak, heat * 0.06) : leak);
            heat += fusion - leak; made += fusion;
            if (phase == Phase.DUMP) { basin += leak; continue; }
            // light falls on the cells of the arms; what they cannot use, and everything that is not light, warms the basin
            double light = leak * LIGHT * arms[0].at(); cells += light * CELLS; basin += leak - light * CELLS;
        }
        // ---- halls: steam from the basin, as long as it is hot
        double warm = Math.min(1, basin / (BASIN * 0.35));
        for (int i = 0; i < halls.length; i++) {
            var h = halls[i]; boolean there = site.zone("hall/" + i);
            double most = FUSION * (1 - LIGHT * CELLS) / HALLS * 1.15, take = there && phase != Phase.REST ? Math.min(basin * 0.01, most * warm * Math.min(1, 0.25 + h.speed())) : 0;
            basin -= take; double work = take * TURBINES; spilled += take - work;
            h.add(work); double over = h.stored() - 4e8; // the generator takes all that would make it run faster than its rated speed
            if (over > 0) { h.add(-over); turbines += over; }
            if (phase == Phase.REST && !run) turbines -= h.add(-Math.min(h.stored(), 2.5e6)); // asked to stand still: the generator brakes, and what was in the rotor is sold
            lost += h.coast();
        }
        double away = Math.min(basin, basin * (basin > BASIN * 0.5 ? 0.012 : 0.0009)); basin -= away; spilled += away;   // the cooling towers
        // a sudden load: the star needs some seconds to grow, the flywheels give them, but never what the next ignition needs most
        double low = site.capacity() > 0 ? (double) site.stored() / site.capacity() : 1;
        bridge = phase == Phase.RUN && low < 0.25 && charge() > 0.3 ? -wheels.add(-FUSION * 0.5 * Math.min(1, (0.25 - low) * 8)) : 0;
        double offer = cells + turbines + bridge + back, keep = Math.clamp(FIELD_COST * 1.2 - hold, 0, offer); hold += keep; offer -= keep; double sold = offer > 0 ? site.generate((long) offer) : 0; electric = sold; spilled += offer - sold;
        // ---- the governor: what was used, and the account brought to one half
        double use = site.delivered() + paid, level = site.capacity() > 0 ? (double) site.stored() / site.capacity() : 1;
        double ask = site.wantsMore() || level < 0.2 ? 1 : Math.clamp((use + (0.6 - level) * site.capacity() / 400) / (FUSION * 0.7), 0, 1);
        want += Math.clamp(Math.clamp(Math.sqrt(ask), 0.34, 1) - want, -DT / 20, DT / 8);
        if (phase == Phase.IGNITE || phase == Phase.SQUEEZE) want = SEED;
        // ---- the size that is seen: pressure against the mirror, with the inertia of the gas: it breathes after the ignition
        double even = gas < 1e-4 ? 0 : switch (phase) {
            case SEED -> 0.95; case SQUEEZE -> Math.max(0.16, 0.95 - 0.79 * smooth(time / 3.6)); case DUMP -> 1.15;
            default -> Math.cbrt(Math.max(0.004, heat / HEAT));
        };
        double stiff = phase == Phase.SEED ? 1.2 : phase == Phase.DUMP ? 1.6 : 3.4, damp = phase == Phase.SQUEEZE || phase == Phase.SEED ? 1 : 0.34;
        if (gas < 1e-4) { radius = Math.max(0, radius - DT * 0.5); swell = 0; } else { swell += (stiff * stiff * (even - radius) - 2 * damp * stiff * swell) * DT; radius = Math.clamp(radius + swell * DT, 0, 1.22); }
        sums[0] += made; sums[1] += electric; sums[2] += spilled; sums[3] += lost; sums[4] += paid;
    }
    private static double smooth(double t) { t = Math.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    private static final List<Channel> CHANNELS;
    static {
        var c = new ArrayList<Channel>(List.of(Channel.state("phase"), Channel.value("time", 200), Channel.value("lamps", 1), Channel.value("radius", 1.25), Channel.value("temp", 1.6), Channel.value("gas", 1), Channel.value("power", 1.2),
            Channel.value("basin", 1.5), Channel.value("charge", 1), Channel.spin("wheels", 8), Channel.value("flash", 99), Channel.value("field", 1), Channel.value("needle", 1)));
        for (int i = 0; i < ARMS / 2; i++) c.add(Channel.value("arm" + i, 1));
        for (int i = 0; i < ARMS / 2; i++) c.add(Channel.value("held" + i, 1));
        for (int i = 0; i < HALLS; i++) c.add(Channel.spin("hall" + i, 6));
        CHANNELS = List.copyOf(c);
    }
    @Override public List<Channel> channels() { return CHANNELS; }
    @Override public void read(float[] o) {
        int i = 0; o[i++] = phase.ordinal(); o[i++] = (float) Math.min(200, time); o[i++] = (float) lamps; o[i++] = (float) radius; o[i++] = (float) Math.min(1.6, temperature()); o[i++] = (float) gas; o[i++] = (float) ((cells + turbines) / (FUSION * 0.744));
        o[i++] = (float) Math.min(1.5, basin()); o[i++] = (float) Math.min(1, charge()); o[i++] = (float) (wheels.speed() * 8); o[i++] = (float) Math.min(99, flash); o[i++] = (float) coherence(); o[i++] = (float) needle.at();
        for (var a : arms) o[i++] = (float) a.at();
        for (double h : held) o[i++] = (float) h;
        for (var h : halls) o[i++] = (float) (h.speed() * 6);
    }
    @Override public double output() { return electric; }
    @Override public String phase() { return phase.name().toLowerCase(java.util.Locale.ROOT); }
    @Override public String holdup() { return phase == Phase.CHARGE && paid < CHARGE_RATE * 0.05 ? "power" : water < 0.8 && phase.ordinal() >= Phase.SEED.ordinal() && phase != Phase.OPEN ? "water" : ""; }

    @Override public void save(Map<String, Double> o) {
        o.put("phase", (double) phase.ordinal()); o.put("time", time); o.put("run", run ? 1.0 : 0); o.put("lit", lit ? 1.0 : 0); o.put("gas", gas); o.put("heat", heat); o.put("hold", hold); o.put("needle", needle.at()); o.put("radius", radius); o.put("basin", basin); o.put("lamps", lamps); o.put("want", want); o.put("wheels", wheels.speed());
        for (int i = 0; i < arms.length; i++) { o.put("arm" + i, arms[i].at()); o.put("held" + i, held[i]); }
        for (int i = 0; i < halls.length; i++) o.put("hall" + i, halls[i].speed());
    }
    @Override public void load(Map<String, Double> s) {
        phase = Phase.values()[Math.clamp(s.getOrDefault("phase", 0.0).intValue(), 0, Phase.values().length - 1)]; time = s.getOrDefault("time", 0.0); run = s.getOrDefault("run", 0.0) > 0; lit = s.getOrDefault("lit", 0.0) > 0;
        gas = s.getOrDefault("gas", 0.0); heat = s.getOrDefault("heat", 0.0); hold = s.getOrDefault("hold", 0.0); needle.set(s.getOrDefault("needle", 0.0)); radius = s.getOrDefault("radius", 0.0); basin = s.getOrDefault("basin", 0.0); lamps = s.getOrDefault("lamps", 0.0); want = s.getOrDefault("want", 0.0); wheels.set(s.getOrDefault("wheels", 0.0)); swell = 0;
        for (int i = 0; i < arms.length; i++) { arms[i].set(s.getOrDefault("arm" + i, 0.0)); held[i] = s.getOrDefault("held" + i, 0.0); }
        for (int i = 0; i < halls.length; i++) halls[i].set(s.getOrDefault("hall" + i, 0.0));
    }
}
