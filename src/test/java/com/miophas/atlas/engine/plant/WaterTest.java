package com.miophas.atlas.engine.plant;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.atlas.engine.plan.Valley;
import java.util.HashMap;
import org.junit.jupiter.api.Test;

/** The dam, the power house below it and the platform at sea: water and energy are counted on both sides. */
class WaterTest {
    /** A country with a dam in it, a power house and a clock. */
    private static class Land extends Yard {
        double stream, tide, waves = 0.3, sea = 1, room = 1e18; River river; Land(double stored, double capacity) { super(stored, capacity); }
        @Override public double stream() { return stream; } @Override public River river() { return river; } @Override public double tide() { return tide; } @Override public double waves() { return waves; } @Override public double sea() { return sea; }
        @Override public double give(String s, double n) { if (s.equals("heavy")) { if (room <= 0) return -1; double in = Math.min(n, room); room -= in; return super.give(s, in); } return super.give(s, n); }
    }
    private static void run(Plant p, Yard y, int ticks) { for (int t = 0; t < ticks; t++) { y.outside(); p.step(y); } }
    private static Plant again(Plant from, Plant to) { var m = new HashMap<String, Double>(); from.save(m); to.load(m); var n = new HashMap<String, Double>(); to.save(n); assertEquals(m, n); return to; }

    /** A dam with water in it, and a power house 80 blocks below. */
    private static final class Pair {
        final Valley valley = new Valley(); final DamPlant dam = new DamPlant(); final Land up = new Land(0, 0), down = new Land(1e7, 4e7); final HydroPlant house; double calm; long now; boolean loaded = true;
        Pair(int wheels, double stream) { house = new HydroPlant(wheels); up.stream = stream; calm = stream; house.order(true); }
        void tick() { now++; if (loaded) { dam.step(up); valley.tell(7, "me", 100, 180, 0, dam, calm, now); } var d = valley.find("me", 0, 100, 0, house.from()); if (d == null) down.river = null; else { var r = new Valley.Reach(d, 0, 100, 0); r.now = now; down.river = r; } double want = down.demand; if (house.hungry()) down.demand = 0; down.outside(); down.demand = want; house.step(down); }
        void run(int n) { for (int i = 0; i < n; i++) tick(); }
    }

    @Test void waterIsNotLostInTheDam() {
        var p = new DamPlant(); var y = new Land(0, 0); y.stream = 20; run(p, y, 20 * 700); double[] s = p.sums(); assertEquals(DamPlant.HOLDS, p.water(), 1e-6); assertEquals("spill", p.phase()); assertEquals(s[0], p.water() + s[1] + s[2], 1e-3); assertTrue(s[2] > 0);
        double had = p.water(), got = 0; for (int i = 0; i < 400; i++) { got += p.draw(1.5); p.step(y); } assertEquals(600, got, 1e-6); assertEquals("run", p.phase()); assertEquals(had + 20 * 20 - 600, p.water(), 1); s = p.sums(); assertEquals(s[0], p.water() + s[1] + s[2], 1e-3);
        again(p, new DamPlant()); p.order(false); run(p, y, 20 * 40); assertFalse(p.opens()); assertEquals(0, p.water(), 1e-9); assertEquals(0, p.draw(5)); s = p.sums(); assertEquals(s[0], s[1] + s[2], 1e-3);
    }
    @Test void aDamWithoutWaterStaysDry() { var p = new DamPlant(); var y = new Land(0, 0); y.stream = 0; run(p, y, 2000); assertEquals(0, p.draw(1)); assertEquals("fill", p.phase()); y.missing.add("core"); y.stream = 30; run(p, y, 400); assertEquals(0, p.water(), 1e-9); }

    @Test void theTunnelIsPaidForAndBoredOnce() {
        var q = new Pair(2, 12); q.run(20); assertTrue(q.house.hungry()); double before = q.down.consumed; double way = q.down.river.way(); assertTrue(way > 130 && way < 133, "way " + way); int t = 0; while (!q.house.through() && t++ < 5000) q.tick(); assertTrue(q.house.through()); assertFalse(q.house.hungry());
        assertEquals(way * HydroPlant.PRICE, q.down.consumed, way * HydroPlant.PRICE * 0.01); assertTrue(before < q.down.consumed); double paid = q.down.consumed; q.run(2000); assertEquals(paid, q.down.consumed, 1e-9);
        // without energy it waits and says so, and what is bored stays bored
        var w = new Pair(2, 12); w.down.stored = 400_000; w.run(600); assertEquals("bore", w.house.phase()); assertEquals("power", w.house.holdup()); assertEquals(400_000 / HydroPlant.PRICE, w.house.bored(), 1); double b = w.house.bored(); w.run(200); assertEquals(b, w.house.bored(), 1e-6);
    }
    @Test void powerIsWaterTimesHeight() {
        var q = new Pair(4, 32); q.down.demand = 1e9; q.run(20 * 120); double water = q.house.sums()[0], eu = q.house.sums()[2]; q.run(20 * 20); double used = q.house.sums()[0] - water, made = q.house.sums()[2] - eu; assertTrue(used > 100, "used " + used);
        double height = q.down.river.height(), law = used / 20 * HydroPlant.WORTH * height * 400; assertEquals(1, made / law, 0.03); assertEquals(q.down.generated, q.house.sums()[2], 1); assertTrue(q.house.sums()[2] <= q.house.sums()[1]);
        // all water that the wheels used came out of the dam
        assertEquals(q.dam.sums()[1], q.house.sums()[0], 1e-3);
    }
    @Test void onlyTheWheelsThatAreNeededRun() {
        var q = new Pair(6, 32); q.run(20 * 500); assertEquals("idle", q.house.phase()); assertEquals(0, q.house.running()); assertEquals("spill", q.dam.phase()); q.down.stored = 1e7; q.down.demand = 9_000; q.run(20 * 90); assertTrue(q.house.running() >= 1 && q.house.running() <= 2, "running " + q.house.running()); assertTrue(q.down.delivered >= 9_000); double one = q.house.used(); q.down.demand = 60_000; q.run(20 * 60); assertTrue(q.house.running() >= 4, "running " + q.house.running()); assertTrue(q.house.used() > one * 3);
        // a pair that is missing takes its wheels away, and the rest goes on
        q.down.missing.add("pair/1"); q.run(200); assertEquals(2, q.house.running());
    }
    @Test void aDryDamSaysSo() {
        var q = new Pair(2, 2); q.down.demand = 1e9; q.run(20 * 200); assertEquals("dry", q.house.holdup()); double used = 0; for (int i = 0; i < 2000; i++) { q.tick(); used += q.house.used() / 20; } assertEquals(2, used / 100, 0.2);
        q.valley.gone(7); q.loaded = false; q.run(100); assertEquals("river", q.house.holdup()); assertEquals("wait", q.house.phase()); assertEquals(0, q.house.from()); q.house.order(false); q.run(20 * 60); assertFalse(q.house.opens()); assertEquals("rest", q.house.phase());
    }
    @Test void aDamThatIsFarAwayGoesOn() {
        var q = new Pair(2, 10); q.down.demand = 1e9; q.run(20 * 300); double in = q.dam.water(); q.valley.away(7); q.loaded = false; double from = q.house.sums()[0]; q.run(20 * 100); double used = q.house.sums()[0] - from, left = q.valley.dams.get(7L).water; assertTrue(used > 0); assertEquals(Math.min(DamPlant.HOLDS, in + 10 * 100) - used, left, 12);
        // it comes back out of the save with old numbers, and takes over the new ones
        var m = new HashMap<String, Double>(); q.dam.save(m); var back = new DamPlant(); back.load(m); back.step(q.up); q.valley.tell(7, "me", 100, 180, 0, back, 10, ++q.now); assertEquals(left, back.water(), 2); assertTrue(q.valley.dams.get(7L).loaded());
    }
    @Test void rainEndsWhileADamIsAway() { var q = new Pair(2, 16); q.calm = 10; q.run(1200); double in = q.dam.water(); assertEquals(16, q.valley.dams.get(7L).stream, 0.1); q.valley.away(7); var d = q.valley.dams.get(7L); assertEquals(10, d.stream, 1e-9); q.loaded = false; q.house.order(false); q.down.river = null; q.now += 2000; double had = d.water; var r = new Valley.Reach(d, 0, 100, 0); r.now = q.now; r.draw(1e-9); assertEquals(had + 10 * 100, d.water, 15); }
    @Test void aDamagedDamKeepsItsWater() { var p = new DamPlant(); var y = new Land(0, 0); y.stream = 20; run(p, y, 4000); double had = p.water(); assertTrue(had > 1000); y.missing.add("core"); run(p, y, 2000); assertEquals(had, p.water(), 1e-9); assertEquals(0, p.draw(1)); y.missing.clear(); run(p, y, 20); assertTrue(p.water() > had); assertEquals(1, p.draw(1), 1e-9); }
    @Test void aPowerHouseKeepsItsDam() {
        var v = new Valley(); var a = new DamPlant(); var b = new DamPlant(); v.tell(1, "me", 200, 150, 0, a, 5, 0); assertEquals(1, v.find("me", 0, 70, 0, 0).id); v.tell(2, "me", 50, 120, 0, b, 5, 0); assertEquals(1, v.find("me", 0, 70, 0, 1).id); assertEquals(2, v.find("me", 0, 70, 0, 0).id); assertNull(v.find("you", 0, 70, 0, 0)); assertNull(v.find("me", 0, 170, 0, 0)); assertEquals(1, v.find("me", 0, 140, 0, 2).id); assertNull(v.find("me", 900, 70, 0, 1));
        // also on flat ground: a dam is high enough by itself
        v.tell(3, "flat", 60, 64, 0, new DamPlant(), 5, 0); assertEquals(3, v.find("flat", 0, 64 + 6, 0, 0).id);
    }
    @Test void thePowerHouseComesBackAsItWas() { var q = new Pair(4, 20); q.down.demand = 1e9; q.run(20 * 90); var c = (HydroPlant) again(q.house, new HydroPlant(4)); assertTrue(c.through()); assertEquals(7, c.from()); c.step(q.down); assertTrue(c.used() > 0); var odd = new HydroPlant(2); var m = new HashMap<String, Double>(); odd.load(m); for (long id : new long[]{-1, Long.MIN_VALUE, 0x7fffffff_ffffffffL, -123456789012345L}) { m.put("from_low", (double) (id & 0xffffffffL)); m.put("from_high", (double) (id >> 32)); odd.load(m); assertEquals(id, odd.from()); } }

    private static double tide(long t, double moon) { return Math.cbrt(3 * Math.PI / 4) * Math.sin(2 * Math.PI * (t % 12_000) / 12_000) * Math.cbrt(1 + 0.3 * moon); }
    @Test void theTidesGiveWhatTheyShouldOverADay() {
        for (int n = 2; n <= 6; n += 2) { var p = new SeaPlant(n); var y = new Land(1e7, 1e12); y.waves = 0; p.order(true); run(p, y, 200); double from = y.generated; boolean slack = false, flood = false, ebb = false; for (int t = 0; t < 24_000; t++) { y.tide = tide(t, 0); y.outside(); p.step(y); slack |= p.phase().equals("slack"); flood |= p.phase().equals("flood"); ebb |= p.phase().equals("ebb"); }
            double mean = (y.generated - from) / 24_000; assertEquals(SeaPlant.EACH * n, mean, SeaPlant.EACH * n * 0.05, n + " wheels"); assertTrue(slack && flood && ebb); assertEquals(y.generated, p.sums()[0], 1); assertEquals(y.consumed, p.sums()[1], 1); assertEquals(y.made.get("lithium"), p.sums()[2], 1e-6); assertEquals(y.made.get("heavy"), p.sums()[3], 1e-3);
            // the goods of a day cost less than the platform makes
            assertTrue(y.consumed < (y.generated - from) * 0.25, "used " + y.consumed + " of " + y.generated); assertTrue(p.sums()[2] >= 4 * n * 10, "lithium " + p.sums()[2]); }
    }
    @Test void aPlatformOnLandDoesNothing() { var p = new SeaPlant(4); var y = new Land(1e7, 1e9); y.sea = 0.1; y.tide = 1; y.waves = 0; p.order(true); run(p, y, 3000); assertEquals("sea", p.holdup()); assertEquals("wait", p.phase()); assertNull(y.made.get("lithium")); assertTrue(y.generated < 1e7); }
    @Test void aFullPlatformWaitsAndPaysNothing() {
        var p = new SeaPlant(2); var y = new Land(1e7, 1e7) { @Override public double give(String s, double n) { return s.equals("heavy") ? -1 : 0; } }; y.tide = 1; p.order(true); run(p, y, 20 * 60); assertEquals("full", p.holdup()); double paid = y.consumed; run(p, y, 2000); assertEquals(paid, y.consumed, 1e-9); p.order(false); run(p, y, 20 * 60); assertFalse(p.opens()); assertEquals("rest", p.phase());
        // what was in the racks is still there, and comes out when there is room again
        var q = (SeaPlant) again(p, new SeaPlant(2)); var free = new Land(1e7, 1e9); free.tide = 1; q.order(true); run(q, free, 20 * 25); assertEquals(2 * SeaPlant.LITHIUM, q.sums()[2], 1e-9);
    }
    @Test void withoutEnergyNothingIsWashed() { var p = new SeaPlant(2); var y = new Land(0, 1e9); y.waves = 0; p.order(true); run(p, y, 20 * 120); assertEquals("power", p.holdup()); assertNull(y.made.get("lithium")); y.stored = 1e6; run(p, y, 20 * 30); assertEquals(2.0 * SeaPlant.LITHIUM, y.made.get("lithium"), 1e-9); }
}
