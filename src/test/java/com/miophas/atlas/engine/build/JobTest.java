package com.miophas.atlas.engine.build;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.atlas.engine.build.Ground.Look;
import com.miophas.atlas.engine.works.Works;
import java.util.*;
import org.junit.jupiter.api.Test;

class JobTest {
    static final int EARTH = -1, WALL = -2, GRASS = -3;
    /** A small world that can be damaged, unloaded and starved. */
    static final class World implements Ground {
        final Map<Long, Integer> blocks = new HashMap<>(); final Map<String, Long> store = new HashMap<>(); long power = Long.MAX_VALUE, used; boolean full; final Set<Integer> away = new HashSet<>(); int touched, room = Integer.MAX_VALUE;
        static long k(int x, int y, int z) { return (long) (x + 4096) << 32 | (long) (y + 4096) << 16 | z + 4096; } boolean away(int x, int z) { return away.contains((x >> 4) * 1000 + (z >> 4)); }
        @Override public Look look(int x, int y, int z, int what) { if (away(x, z)) return Look.AWAY; var b = blocks.get(k(x, y, z)); if (b == null) return Look.FREE; return b == EARTH ? Look.EARTH : b == WALL ? Look.FOREIGN : b == GRASS ? Look.SOFT : b == what ? Look.RIGHT : Look.OURS; }
        @Override public boolean place(int x, int y, int z, int what) { assertFalse(away(x, z)); var was = blocks.put(k(x, y, z), what); assertTrue(was == null || was != WALL && was != EARTH, "built over something"); return true; }
        @Override public boolean clear(int x, int y, int z) { var was = blocks.remove(k(x, y, z)); assertTrue(was != null && was != WALL); return true; }
        @Override public boolean pay(long eu) { if (power < eu) return false; power -= eu; used += eu; return true; }
        @Override public boolean take(String g, int n) { long h = store.getOrDefault(g, 0L); if (h < n) return false; store.put(g, h - n); return true; }
        @Override public boolean give(String g, int n) { if (full) return false; store.merge(g, (long) n, Long::sum); return true; }
        int ours() { int n = 0; for (int b : blocks.values()) if (b >= 0) n++; return n; }
    }
    private static Sheet combine() { return Sheet.of(Works.of("combine").draw(0), z -> Map.of("rotor", 2, "winding", 2), 999, 0, 0); }
    private static int run(Job j, World w, int most, Job.Mode until) { int t = 0; while (t < most && j.mode() != until) { j.step(w); t++; } return t; }
    private static boolean whole(Job j, World w) { var s = j.sheet; for (var q : s.sections) if (!q.optional()) for (int i = q.from(); i < q.to(); i++) if (!Objects.equals(w.blocks.get(World.k(s.x[i], s.y[i], s.z[i])), s.what[i])) return false; return true; }

    @Test void aBuildingGoesUpAndComesDownAgain() {
        var sheet = combine(); var w = new World(); sheet.bill(z -> false).forEach(w.store::put); var before = Map.copyOf(w.store); var j = new Job(sheet);
        j.look(); run(j, w, 1000, Job.Mode.REST); assertTrue(j.survey().complete && j.survey().clear(false)); assertEquals(sheet.size(), j.survey().free);
        j.build(false); int up = run(j, w, 50_000, Job.Mode.DONE); assertEquals(Job.Mode.DONE, j.mode(), j.why()); assertTrue(whole(j, w)); for (var e : w.store.entrySet()) assertEquals(0, e.getValue(), "the bill is exact: " + e.getKey()); assertEquals(1, j.progress());
        j.remove(); int down = run(j, w, 50_000, Job.Mode.REST); assertEquals(0, w.ours()); assertEquals(before, w.store); System.out.printf("combined cycle: %d blocks up in %d s and down in %d s, goods %s, %.1f M EU%n", sheet.size(), up / 20, down / 20, before, w.used / 1e6);
    }
    @Test void whatSomebodyBuiltStays() {
        var sheet = combine(); var w = new World(); sheet.bill(z -> false).forEach(w.store::put); int i = 777; w.blocks.put(World.k(sheet.x[i], sheet.y[i], sheet.z[i]), WALL); w.blocks.put(World.k(sheet.x[50], sheet.y[50], sheet.z[50]), EARTH); w.blocks.put(World.k(sheet.x[60], sheet.y[60], sheet.z[60]), GRASS); var j = new Job(sheet);
        j.look(); run(j, w, 1000, Job.Mode.REST); assertEquals(1, j.survey().foreign); assertEquals(1, j.survey().earth); assertEquals(1, j.survey().soft); assertFalse(j.survey().clear(true));
        j.build(false); run(j, w, 20_000, Job.Mode.DONE); assertEquals(Job.Mode.BUILD, j.mode()); assertTrue(Set.of("foreign", "earth").contains(j.why())); assertEquals(sheet.size() - 2, w.ours()); assertEquals(WALL, w.blocks.get(World.k(sheet.x[i], sheet.y[i], sheet.z[i])));
        j.build(true); run(j, w, 20_000, Job.Mode.DONE); assertEquals("foreign", j.why()); assertArrayEquals(new int[]{sheet.x[i], sheet.y[i], sheet.z[i]}, j.where()); w.blocks.remove(World.k(sheet.x[i], sheet.y[i], sheet.z[i])); run(j, w, 20_000, Job.Mode.DONE); assertEquals(Job.Mode.DONE, j.mode()); assertTrue(whole(j, w));
    }
    /** Blocks broken, chunks gone, no power, no goods, a full store, pauses, and the game closed at any moment, also with an older save of the site than of the world. */
    @Test void randomDisturbances() {
        long ticks = 0; int saves = 0;
        for (int seed = 0; seed < 60; seed++) { var r = new Random(seed); var sheet = Sheet.of(seed % 3 == 0 ? Works.of("combine").draw(0) : Works.of("prometheus").draw(0), z -> Map.of("rotor", 1), 999, 0, 0); var w = new World(); var bill = sheet.bill(z -> false); bill.forEach((k, v) -> w.store.put(k, v + 40)); var lost = new long[5]; var j = new Job(sheet); j.build(r.nextBoolean());
            for (int t = 0; t < 4000; t++) { j.step(w); ticks++; if (r.nextInt(30) == 0) { int i = r.nextInt(sheet.size()); if (w.blocks.remove(World.k(sheet.x[i], sheet.y[i], sheet.z[i])) != null) lost[sheet.good[i]] += sheet.amount[i]; } if (r.nextInt(200) == 0) { int c = (r.nextInt(4) - 2) * 1000 + r.nextInt(4) - 2; if (!w.away.remove(c)) w.away.add(c); } if (r.nextInt(150) == 0) w.power = r.nextBoolean() ? Long.MAX_VALUE : 20_000; if (r.nextInt(300) == 0) j.pause(!j.paused()); if (r.nextInt(400) == 0) w.full = !w.full; if (r.nextInt(900) == 0) { if (j.mode() == Job.Mode.REMOVE) j.build(true); else j.remove(); }
                if (r.nextInt(300) == 0) { var s = j.save(); j = new Job(sheet); j.load(s); saves++; } }
            w.away.clear(); w.power = Long.MAX_VALUE; w.full = false; j.build(true); run(j, w, 60_000, Job.Mode.DONE); assertEquals(Job.Mode.DONE, j.mode(), "seed " + seed + ": " + j.why()); assertTrue(whole(j, w), "seed " + seed); 
            j.remove(); run(j, w, 60_000, Job.Mode.REST); assertEquals(0, w.ours()); String[] plain = {"hull", "frame", "base", "coil", "window"}; for (int k = 0; k < 5; k++) assertEquals((bill.getOrDefault(sheet.goods.get(k), 0L) + 40) * sheet.unit, w.store.getOrDefault(sheet.goods.get(k), 0L) * sheet.unit + w.store.getOrDefault(plain[k], 0L) * 8 + lost[k], "seed " + seed + ": " + sheet.goods.get(k) + " in, out and lost"); }
        System.out.printf("construction: %d ticks with disturbances, %d saves, every site whole, and what was put in came back or was seen to be lost%n", ticks, saves);
    }
    /** Another size of the same building, back and forth, also while it is still being built or taken down, with blocks broken and an old save in between: nobody gets one plate more than was put in. */
    @Test void anotherSizeIsNoGift() {
        for (var id : List.of("array", "garden", "pillar")) for (int seed = 0; seed < 12; seed++) {
            var r = new Random(seed); var work = Works.of(id); int n = work.layouts().size(); var sheets = new Sheet[n]; for (int i = 0; i < n; i++) sheets[i] = Sheet.of(work.draw(i), z -> Map.of("rotor", 2), 999, 0, 0); var w = new World(); var put = new HashMap<String, Long>(); for (var q : sheets) q.bill(z -> true).forEach((k, v) -> put.merge(k, v + 20, Math::max)); w.store.putAll(put); var lost = new long[5]; int at = 0; var j = new Job(sheets[0]); j.build(true); var left = new ArrayList<int[]>();
            for (int round = 0; round < 10; round++) {
                for (int t = 0, most = 200 + r.nextInt(1800); t < most; t++) { if (left.isEmpty()) j.step(w); else { var q = left.removeLast(); if (Objects.equals(w.blocks.get(World.k(q[0], q[1], q[2])), q[3])) { w.clear(q[0], q[1], q[2]); j.refund(q[4], q[5]); } }
                    if (left.isEmpty() && r.nextInt(150) == 0) { var o = j.sheet; int i = r.nextInt(o.size()); if (w.blocks.remove(World.k(o.x[i], o.y[i], o.z[i])) != null) lost[o.good[i]] += o.amount[i]; } }
                if (r.nextInt(3) == 0) { var s = j.save(); j = new Job(sheets[at]); j.load(s); } if (r.nextInt(4) == 0) { if (j.mode() == Job.Mode.REMOVE) j.build(true); else j.remove(); }
                while (!left.isEmpty()) { var q = left.removeLast(); if (Objects.equals(w.blocks.get(World.k(q[0], q[1], q[2])), q[3])) { w.clear(q[0], q[1], q[2]); j.refund(q[4], q[5]); } }
                int to = r.nextInt(n); if (to != at) { var was = j; j = new Job(sheets[to]); for (int i : j.adopt(was, 0, 0, 0)) left.add(new int[]{was.sheet.x[i], was.sheet.y[i], was.sheet.z[i], was.sheet.what[i], was.sheet.good[i], was.sheet.amount[i]}); at = to; }
            }
            while (!left.isEmpty()) { var q = left.removeLast(); if (Objects.equals(w.blocks.get(World.k(q[0], q[1], q[2])), q[3])) { w.clear(q[0], q[1], q[2]); j.refund(q[4], q[5]); } }
            j.build(true); run(j, w, 90_000, Job.Mode.DONE); assertEquals(Job.Mode.DONE, j.mode(), id + " " + seed + ": " + j.why()); assertTrue(whole(j, w)); j.remove(); run(j, w, 90_000, Job.Mode.REST); assertEquals(0, w.ours(), id + " " + seed); var o = j.sheet; String[] plain = {"hull", "frame", "base", "coil", "window"}; j.hand().forEach((k, v) -> w.store.merge(k, v, Long::sum));
            for (int k = 0; k < 5; k++) { long in = put.getOrDefault(o.goods.get(k), 0L) * o.unit, out = w.store.getOrDefault(o.goods.get(k), 0L) * o.unit + w.store.getOrDefault(plain[k], 0L) * 8 + lost[k]; assertEquals(in, out, id + " " + seed + ": " + o.goods.get(k)); }
            assertEquals(put.getOrDefault("rotor", 0L), w.store.getOrDefault("rotor", 0L), id + " " + seed + ": rotors");
        }
    }
    @Test void aNewerDrawingKeepsWhatWasPaid() {
        var w = new World(); var a = combine(); a.bill(z -> false).forEach(w.store::put); var j = new Job(a); j.build(false); run(j, w, 50_000, Job.Mode.DONE); var s = j.save(); var b = Sheet.of(Works.of("combine").draw(0), z -> Map.of("rotor", 2, "winding", 2), 0, 0, 0); var q = new Job(b); q.load(s); if (b.size() != a.size()) assertEquals(Job.Mode.BUILD, q.mode()); run(q, w, 50_000, Job.Mode.DONE); assertEquals(Job.Mode.DONE, q.mode(), q.why());
    }
    @Test void theStarIsNotTooMuch() { var s = Sheet.of(Works.of("helios").draw(0), z -> Map.of(), 999, 0, 0); var w = new World(); s.bill(z -> true).forEach(w.store::put); System.out.println("star, everything: " + w.store); var j = new Job(s); for (int i = 0; i < s.sections.size(); i++) j.choose(i, true); j.build(true); long worst = 0; int t = 0; while (j.mode() != Job.Mode.DONE && t < 100_000) { long a = System.nanoTime(); j.step(w); if (t++ > 200) worst = Math.max(worst, System.nanoTime() - a); } assertEquals(Job.Mode.DONE, j.mode(), j.why()); System.out.printf("star: %d blocks in %d s, %.0f M EU, slowest tick %.2f ms (without the game)%n", s.size(), t / 20, w.used / 1e6, worst / 1e6); }
}
