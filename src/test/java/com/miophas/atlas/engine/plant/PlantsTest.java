package com.miophas.atlas.engine.plant;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.atlas.engine.works.*;
import java.util.*;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PlantsTest {
    @Test void thePistonBurnsOnlyWhatIsUsed() {
        var y = new Yard(0, 10_000); var p = new PistonPlant(); y.tanks.put("fuel", 1e6);
        for (int t = 0; t < 4000; t++) { y.outside(); p.step(y); } double left = y.tanks.get("fuel"); assertEquals(1e6 - left, y.generated, 1e-6); assertTrue(y.stored > 10_000 - 48);
        for (int t = 0; t < 4000; t++) { y.outside(); p.step(y); } assertEquals(left, y.tanks.get("fuel"), 0, "it stands still when the store is full");
    }

    @Test void theCombinedCycleKeepsItsBooks() {
        for (int seed = 0; seed < 8; seed++) { var r = new Random(seed); var y = new Yard(4e5, 3e6); var p = new CombinedPlant(1 + seed % 2); p.order(true);
            for (int t = 0; t < 20_000; t++) { if (r.nextInt(900) == 0) p.order(r.nextInt(4) > 0); if (r.nextInt(400) == 0) y.demand = r.nextDouble() * 13_000 * (1 + seed % 2); if (r.nextInt(3000) == 0) y.tanks.put("fuel", r.nextInt(3) == 0 ? 0 : 1e12); y.outside(); p.step(y); }
            double[] q = p.sums(); assertEquals(q[0], q[1] + q[2] + p.stored(), 1e-6 * q[0] + 1, "seed " + seed); }
        var y = new Yard(1e5, 4e6); var p = new CombinedPlant(); p.order(true); y.demand = 1e9; double f0 = 0, g0 = 0; y.tanks.put("fuel", 1e15); int first = -1;
        for (int t = 0; t < 6000; t++) { y.outside(); if (y.stored < 2000) y.stored = 2000; p.step(y); if (first < 0 && p.output() > 0) first = t; if (t == 4000) { f0 = y.tanks.get("fuel"); g0 = y.generated; } }
        double eff = (y.generated - g0) / (f0 - y.tanks.get("fuel")); System.out.printf("combined cycle: first power after %.0f s, %.0f EU/t, %.1f %% of the fuel%n", first / 20.0, p.output(), eff * 100); assertEquals(CombinedPlant.POWER, p.output(), 400); assertTrue(eff > 0.58 && eff < 0.63, "" + eff); assertTrue(first < 800);
    }

    /** The second line comes when it is needed, goes when it is not, and a load between the two does not make it start again and again. */
    @Test void theSecondLineHelpsWhenItIsNeeded() {
        var y = new Yard(6e6, 8e6); y.tanks.put("fuel", 1e15); var p = new CombinedPlant(2); p.order(true); double[] load = {0.5, 1.7, 2, 0.95, 1.1, 0.3}; int[] on = {1, 2, 2, -1, -1, 1};
        for (int k = 0; k < load.length; k++) { y.demand = load[k] * CombinedPlant.POWER; int turns = 0, was = p.running(); double sent = 0; for (int t = 0; t < 12_000; t++) { y.outside(); p.step(y); if (t > 2400) { if (p.running() != was) turns++; sent += y.delivered; } was = p.running(); } System.out.printf("two lines at %.2f: %d run, %d changes in 8 minutes, %.0f of %.0f EU/t, account %.0f %%%n", load[k], p.running(), turns, sent / 9600, y.demand, 100 * y.stored / y.capacity); if (on[k] > 0) assertEquals(on[k], p.running(), "at " + load[k]); assertTrue(turns <= 4, turns + " changes at " + load[k]); assertTrue(sent / 9600 > y.demand * 0.97, "at " + load[k]); }
    }

    @Test void theGardenWorksThroughTheNight() {
        var y = new Yard(1e7, 1e8); var p = new GardenPlant(270); y.demand = p.power() * 0.38; int dark = 0; double in = 0;
        for (int t = 0; t < 24_000 * 3; t++) { double a = 2 * Math.PI * t / 24_000; y.sun = new float[]{(float) Math.cos(a), (float) Math.sin(a), 0}; y.light = Math.sin(a) > 0 ? 1 : 0; y.outside(); if (t > 24_000 && y.more) dark++; p.step(y); }
        double[] q = p.sums(); assertEquals(q[0], q[1] + q[2] + p.stored(), 1e-6 * q[0] + 1); System.out.printf("garden of 270: turbine %.0f EU/t, %.0f EU/t as a mean over day and night%n", p.power(), q[1] / 72_000); assertEquals(0, dark, "no light in the night");
    }

    /** Each mirror sends the middle of the sun to the middle of the head, at every hour; none looks into the ground, and no two can touch however they turn. */
    @Test void theMirrorsMeetTheTower() {
        for (int l = 0; l < 3; l++) { float[] at = Garden.places(l); assertEquals(0, at.length % 3); float near = Float.MAX_VALUE;
            for (int i = 0; i < at.length; i += 3) for (int j = 0; j < i; j += 3) near = Math.min(near, (float) Math.hypot(at[i] - at[j], at[i + 2] - at[j + 2])); assertTrue(near > 3 * Math.sqrt(2), "mirrors " + near + " apart");
            for (double h = 0.1; h < 3.1; h += 0.25) { var sun = new Vector3f((float) Math.cos(h), (float) Math.sin(h), 0);
                for (int i = 0; i < at.length; i += 3) { var to = new Vector3f(0.5f - at[i], Garden.head(l) - at[i + 1] - Mirror.PIVOT, 0.5f - at[i + 2]); var a = Mirror.aim(to, sun, 1); var n = new org.joml.Matrix4f().rotateY(a[0]).rotateX(a[1]).transformDirection(new Vector3f(0, 1, 0)); var ray = new Vector3f(sun).negate(); ray.sub(new Vector3f(n).mul(2 * ray.dot(n))); assertTrue(ray.dot(new Vector3f(to).normalize()) > 0.99999f, "mirror " + i + " misses at " + h); assertTrue(n.y > 0); } } }
    }

    @Test void theDrillGivesWhatItWasPaid() {
        var y = new Yard(1e9, 1e9); var p = new DrillPlant(); p.order(true); for (int t = 0; t < 12_000; t++) { y.outside(); p.step(y); } double ore = y.made.get("ore"); assertEquals(y.consumed / DrillPlant.UNIT, ore, 1.01); System.out.printf("drill: %.0f ore in ten minutes, %.0f m deep%n", ore, p.depth());
    }

    /** What goes into the beam comes out at the target or is still in it, through power cuts, an empty target, stops and saves; and nothing is paid for a beam that has nowhere to go. */
    @Test void theRingKeepsItsBeam() {
        var r = new Random(3); var y = new Yard(1e9, 1e9) { boolean target = true; double hit; @Override public double give(String s, double n) { if (!target) return 0; hit += n; return n; } }; var p = new RingPlant(); p.order(true);
        for (int t = 0; t < 40_000; t++) { if (r.nextInt(300) == 0) y.target = !y.target; if (r.nextInt(500) == 0) y.stored = r.nextBoolean() ? 0 : 1e9; if (r.nextInt(700) == 0) p.order(!p.ordered()); if (r.nextInt(900) == 0) { var m = new HashMap<String, Double>(); p.save(m); p = new RingPlant(); p.load(m); } p.step(y); assertEquals(y.consumed, y.hit + p.energy(), 1, "tick " + t); }
        y.target = false; y.stored = 1e9; p.order(true); for (int t = 0; t < 2000; t++) p.step(y); double paid = y.consumed; for (int t = 0; t < 4000; t++) p.step(y); assertEquals(paid, y.consumed); assertEquals("target", p.holdup());
        y.target = true; y.stored = 1e12; y.capacity = 1e12; y.hit = 0; double e = p.energy(); for (int t = 0; t < 12_000; t++) p.step(y); System.out.printf("ring: %.0f EU a tick on the target over ten minutes, %.1f iridium a minute%n", y.hit / 12_000, y.hit / 8e6 / 10);
    }
    /** A full silo: the work that is paid for waits in the machine, and no more is paid. */
    @Test void aFullSiloCostsNothing() {
        var y = new Yard(1e9, 1e9) { @Override public double give(String s, double n) { return 0; } }; var p = new DrillPlant(); p.order(true); for (int t = 0; t < 600; t++) p.step(y); double paid = y.consumed; for (int t = 0; t < 6000; t++) p.step(y); assertEquals(paid, y.consumed); assertEquals("full", p.holdup()); assertTrue(paid <= DrillPlant.UNIT * 4 + 1e6, "paid ahead: " + paid);
    }
    /** What is told to stop closes within a few minutes, whatever it holds and however full the account is, so that it can be repaired and taken down. */
    @Test void everythingCanBeStopped() {
        for (var w : Works.ALL) for (int l = 0; l < w.layouts().size(); l++) for (double level : new double[]{0, 0.5, 1}) {
            var y = new Yard(level * 1e10, 1e10); var p = w.plant(l); p.order(true); for (int t = 0; t < 6000; t++) { p.step(y); if (level < 1) y.stored = level * 1e10; else y.stored = 1e10; } p.order(false); int t = 0; while (p.opens() && t < 20 * 900) { p.step(y); t++; if (level == 1) y.stored = 1e10; } assertFalse(p.opens(), w.id() + " " + l + " at " + level + " never closes: " + p.phase());
            if (t > 20 * 200) System.out.printf("%s %s closes %d s after the order, account at %.0f %%%n", w.id(), w.layouts().get(l), t / 20, level * 100);
        }
    }

    /** Every plant can be saved at any moment and goes on from there. */
    @Test void saving() {
        for (var w : Works.ALL) for (int l = 0; l < w.layouts().size(); l++) { var r = new Random(5); var y = new Yard(5e9, 1e10); y.tanks.put("fuel", 1e15); y.feed = 1e7; var p = w.plant(l); p.order(true);
            for (int t = 0; t < 2000; t++) { y.outside(); p.step(y); if (r.nextInt(80) == 0) { var m = new HashMap<String, Double>(); p.save(m); var q = w.plant(l); q.load(m); var m2 = new HashMap<String, Double>(); q.save(m2); for (var e : m.entrySet()) assertEquals(e.getValue(), m2.get(e.getKey()), 1e-9 * Math.abs(e.getValue()) + 1e-9, w.id() + "." + e.getKey()); p = q; } float[] o = new float[p.channels().size()]; p.read(o); for (int i = 0; i < o.length; i++) assertTrue(Math.abs(o[i]) <= p.channels().get(i).most() * 1.0001, w.id() + " " + p.channels().get(i) + " " + o[i]); } }
    }

    /** The rock gives four times as much for some minutes, then what comes up from below and no more; left alone it gets hot again. */
    @Test void rockHasItsOwnPace() {
        var p = new GeoPlant(); var y = new Yard(1e6, 2e7); y.demand = 1e9; p.order(true); double first = 0, most = 0, last = 0; for (int t = 0; t < 20 * 7200; t++) { double was = y.generated; p.step(y); double made = y.generated - was; most = Math.max(most, made); if (first == 0 && made > 0) first = t / 20.0; if (t >= 20 * 6600) last += made / 12000; y.outside(); }
        System.out.printf("rock: first power after %.0f s, most %.0f, for ever %.0f EU/t at %.0f %% of its heat%n", first, most, last, p.rock() * 100); assertEquals(GeoPlant.STEADY, last, GeoPlant.STEADY * 0.03); assertTrue(most > 2.5 * last); assertEquals("rock", p.holdup()); var sum = p.sums(); assertTrue(sum[1] < 0.16 * sum[0] && sum[1] > 0.06 * sum[0], "made " + sum[1] + " of " + sum[0]);
        y.demand = 0; y.stored = y.capacity; p.order(false); for (int t = 0; t < 20 * 3600; t++) p.step(y); assertTrue(p.rock() > 0.95); assertFalse(p.opens());
        // over lava it is worth twice as much, and it follows a small demand without wasting heat
        var q = new GeoPlant(); var z = new Yard(1e7, 2e7); z.ground = 2; z.demand = 8_000; q.order(true); for (int t = 0; t < 20 * 3600; t++) { q.step(z); z.outside(); } assertFalse(z.more); assertTrue(q.rock() > 0.9, "rock " + q.rock()); assertTrue(z.stored > 0.6 * z.capacity);
    }

    /** The water stands as high as the account says, rain is energy for nothing, and both basins are empty before the gates close. */
    @Test void waterStandsAsHighAsTheAccount() {
        var rain = new double[1]; var s = new Yard(0, 1e9) { @Override public double inflow() { return rain[0]; } }; var p = new PumpPlant(); for (int t = 0; t < 400; t++) p.step(s); assertEquals(0, p.level(), 1e-9); rain[0] = 8_192; for (int t = 0; t < 2_000; t++) p.step(s); assertEquals(8_192.0 * 2_000, s.stored(), 1, "all the rain is in the account"); assertEquals("rain", p.phase());
        rain[0] = 0; s.stored = 5e8; double was = p.level(); for (int t = 0; t < 1_200; t++) { p.step(s); assertTrue(Math.abs(p.level() - was) < 0.0027, "the water jumps"); was = p.level(); } assertEquals(0.5, p.level(), 1e-3); p.order(false); assertTrue(p.opens()); int t = 0; for (; p.opens() && t < 4_000; t++) p.step(s); assertEquals(0, p.level(), 1e-3); assertTrue(t < 1_200, "it closes after " + t + " ticks");
    }

    /** A switchyard in a test: some lines bring, some take, and each has a rank. */
    private static final class Lines extends Yard implements Feeders {
        final double[] need, moved; final int[] rank; final boolean[] gives, off, hot; SwitchPlant p; final double reserve = 1e6; Lines(int n, double stored, double capacity) { super(stored, capacity); need = new double[n]; moved = new double[n]; rank = new int[n]; gives = new boolean[n]; off = new boolean[n]; hot = new boolean[n]; }
        @Override public void outside() { double want = 0; for (int i = 0; i < need.length; i++) { moved[i] = 0; if (!p.gate(i) || p.gives(i) != gives[i]) continue; if (gives[i]) want += need[i]; else { moved[i] = Math.min(need[i], capacity - stored); stored += moved[i]; received += moved[i]; } } double part = want > 0 ? Math.min(1, free() / want) : 1; more = part < 1; for (int i = 0; i < need.length; i++) if (gives[i] && p.gate(i) && p.gives(i)) { moved[i] = need[i] * part; stored -= moved[i]; sent += moved[i]; } }
        @Override public Feeders feeders() { return this; } @Override public boolean gives(int i) { return gives[i]; } @Override public int rank(int i) { return rank[i]; } @Override public boolean wanted(int i) { return !off[i]; } @Override public boolean blocked(int i) { return hot[i]; } @Override public double moved(int i) { return moved[i]; } @Override public double free() { return Math.max(0, stored - reserve); }
        void run(int ticks) { for (int t = 0; t < ticks; t++) { outside(); p.step(this); } }
    }
    /** Too little comes in: first the line that can wait is left out, then the plain one; the important one never lacks anything. When there is enough again, all come back, and no line is switched all the time. */
    @Test void theYardKeepsTheImportantLines() {
        var y = new Lines(4, 1e6, 2e9); y.p = new SwitchPlant(4); y.gives[1] = y.gives[2] = y.gives[3] = true; y.rank[1] = 0; y.rank[2] = 1; y.rank[3] = 2; y.need[0] = 100_000; y.need[1] = 30_000; y.need[2] = 40_000; y.need[3] = 20_000; y.p.order(true); y.run(400); for (int i = 0; i < 4; i++) assertEquals(SwitchPlant.State.ON, y.p.state(i)); assertEquals("run", y.p.phase());
        y.stored = 2e6; y.need[0] = 75_000; y.run(1_200); assertEquals(SwitchPlant.State.SHED, y.p.state(3)); assertEquals(SwitchPlant.State.ON, y.p.state(2)); assertEquals("shed", y.p.phase());
        int turns = 0; double lacked = 0, was = y.p.arm(2), third = y.p.arm(3); y.need[0] = 45_000; for (int t = 0; t < 12_000; t++) { y.run(1); if (t > 200 && y.p.gate(1)) lacked += y.need[1] - y.moved[1]; for (int i = 2; i < 4; i++) { double a = y.p.arm(i); if (a >= 1 && (i == 2 ? was : third) < 1) turns++; if (i == 2) was = a; else third = a; } assertTrue(y.p.gate(1), "the important line stays on"); } System.out.printf("switchyard: %.1f %% of what the important line wants is missing over ten minutes of shortage, %d times was another line tried%n", lacked / (30_000 * 11_800) * 100, turns); assertTrue(lacked < 0.02 * 30_000 * 11_800, "lacked " + lacked); assertTrue(turns < 40, "switched " + turns + " times");
        y.need[0] = 200_000; y.run(3_000); for (int i = 0; i < 4; i++) assertEquals(SwitchPlant.State.ON, y.p.state(i), "line " + i);
        // lines of one rank share what there is; none is left out for another
        for (int i = 1; i < 4; i++) y.rank[i] = 2; y.need[0] = 10_000; y.stored = 1e6; y.run(2_000); for (int i = 1; i < 4; i++) assertEquals(SwitchPlant.State.ON, y.p.state(i)); assertEquals("short", y.p.holdup());
        // a world that is loaded again finds every line as it was
        var m = new HashMap<String, Double>(); y.p.save(m); y.p = new SwitchPlant(4); y.p.load(m); for (int t = 0; t < 40; t++) { y.run(1); for (int i = 0; i < 4; i++) { assertTrue(y.p.gate(i), "line " + i + " stays connected"); assertEquals(y.gives[i], y.p.gives(i)); } }
        // a line that is turned round opens first: its port never changes sides under load
        y.gives[3] = false; assertTrue(y.p.gate(3) && y.p.gives(3), "connected as before until the next tick"); y.run(1); assertFalse(y.p.gate(3)); assertTrue(y.p.gives(3), "the old way while the arms part"); int at = 0; while (!y.p.gate(3) && at++ < 200) y.run(1); assertTrue(at > 30 && at < 100, "turned after " + at);
        // a cable that would burn keeps its line open, and a line that is switched off carries nothing
        y.hot[1] = true; y.off[2] = true; y.run(1); assertFalse(y.p.gate(1)); assertFalse(y.p.gate(2)); y.run(40); assertEquals(SwitchPlant.State.BLOCKED, y.p.state(1)); assertEquals(SwitchPlant.State.OFF, y.p.state(2)); assertEquals("volt", y.p.holdup()); y.p.order(false); y.run(60); assertFalse(y.p.opens());
    }
    /** Nothing is lost or made while lines are switched, changed and cut at random, and the yard starts again from an empty account. */
    @Test void theYardKeepsItsBooks() {
        for (int seed = 0; seed < 20; seed++) { var r = new Random(seed); int n = 4 * (1 + seed % 3); var y = new Lines(n, 0, 5e8); y.p = new SwitchPlant(n); y.p.order(true); for (int i = 0; i < n; i++) { y.gives[i] = (i & 1) == 1; y.rank[i] = r.nextInt(3); y.need[i] = Math.pow(10, 1 + 6 * r.nextDouble()); }
            for (int t = 0; t < 20_000; t++) { int i = r.nextInt(n); switch (r.nextInt(400)) { case 0 -> y.off[i] = !y.off[i]; case 1 -> y.gives[i] = !y.gives[i]; case 2 -> y.rank[i] = r.nextInt(3); case 3 -> y.need[i] = Math.pow(10, 1 + 6 * r.nextDouble()); case 4 -> y.hot[i] = !y.hot[i]; case 5 -> y.p.order(r.nextInt(4) > 0); case 6 -> { var m = new HashMap<String, Double>(); y.p.save(m); y.p = new SwitchPlant(n); y.p.load(m); } default -> { } } y.run(1); for (int k = 0; k < n; k++) if (y.off[k] || y.hot[k]) assertFalse(y.p.gate(k)); }
            assertEquals(y.received, y.stored + y.sent + y.consumed, 1e-6 * y.received + 1); }
    }
    /** What is lost in the cells grows with the square of the current, and nothing else is lost. */
    @Test void theBatteryLosesLessWhenItIsLarger() {
        double[] kept = new double[2]; for (int k = 0; k < 2; k++) { int rows = k == 0 ? 1 : 4; var y = new Yard(1e9, CellPlant.HOLDS * rows); var p = new CellPlant(rows); p.order(true); for (int t = 0; t < 40; t++) p.step(y); double was = y.stored; y.feed = CellPlant.FLOW; for (int t = 0; t < 1_500; t++) { y.outside(); p.step(y); } y.feed = 0; double in = y.received; y.demand = CellPlant.FLOW; while (y.stored > was) { y.outside(); p.step(y); } kept[k] = y.sent / in; assertEquals(was0(y), y.stored + y.sent + y.consumed, 1); assertTrue(p.heat() <= 1.2); double c = y.consumed; y.demand = 0; for (int t = 0; t < 2_000; t++) p.step(y); assertEquals(c, y.consumed, 1, "standing still costs nothing"); }
        System.out.printf("battery: at the same power one row gives back %.1f %%, four rows %.1f %%%n", kept[0] * 100, kept[1] * 100); assertTrue(kept[0] > 0.86 && kept[0] < 0.91); assertTrue(kept[1] > 0.96);
    }
    private static double was0(Yard y) { return 1e9 + y.received; }
}
