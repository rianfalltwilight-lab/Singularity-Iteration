package com.miophas.atlas.engine.plan;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.atlas.lab.Goods;
import java.util.*;
import org.junit.jupiter.api.Test;

class PlanTest {
    private static Goods store(Object... a) { var g = new Goods(); for (int i = 0; i < a.length; i += 2) g.all.put((String) a[i], (long) (int) a[i + 1]); return g; }
    private static int run(Shop s, Goods g, int most) { int t = 0; while (!s.orders().isEmpty() && t < most) { s.step(g, eu -> eu, 1); t++; for (var v : g.all.values()) assertTrue(v >= 0); } return t; }

    @Test void aMachineFromOre() {
        var g = store("iron_ore", 1000, "copper_ore", 1000, "redstone", 1000, "log", 100); var p = new Planner(Goods::making, 10_000).plan("machine", 10, g.all()); assertTrue(p.ready(), p.missing().toString());
        var s = new Shop(); s.add(p); int t = run(s, g, 100_000); assertTrue(s.orders().isEmpty()); assertEquals(10, g.has("machine")); for (var e : p.takes().entrySet()) assertEquals((e.getKey().equals("log") ? 100 : 1000) - e.getValue(), g.has(e.getKey()), e.getKey()); System.out.printf("ten machines from ore: %d jobs, %d steps to plan, %.0f s of work%n", p.jobs().size(), p.steps(), t / 20.0);
        for (int i = 0; i < p.jobs().size(); i++) for (int a : p.jobs().get(i).after()) assertTrue(a < i);
    }
    @Test void itSaysWhatIsMissing() { var p = new Planner(Goods::making, 10_000).plan("machine", 3, store("iron_ore", 1000, "copper_ore", 1000, "log", 1).all()); assertFalse(p.ready()); assertEquals(Map.of("redstone", 12L, "log", 2L), p.missing()); }
    @Test void whatIsThereIsUsedFirst() { var g = store("circuit", 2, "case", 1, "motor", 1, "plastic", 4, "iron_ore", 50); var p = new Planner(Goods::making, 10_000).plan("machine", 1, g.all()); assertEquals(1, p.jobs().size()); assertTrue(p.ready()); }
    @Test void circlesEnd() {
        var book = new HashMap<String, List<Recipe>>(); book.put("block", List.of(Goods.r(false, "block", 1, 5, "ingot", 9))); book.put("ingot", List.of(Goods.r(false, "ingot", 9, 5, "block", 1))); var p = new Planner(i -> book.getOrDefault(i, List.of()), 10_000).plan("ingot", 20, Map.of("block", 2L)); assertFalse(p.ready()); p = new Planner(i -> book.getOrDefault(i, List.of()), 10_000).plan("ingot", 20, Map.of("block", 3L)); assertTrue(p.ready()); assertEquals(3L, p.takes().get("block"));
    }
    /** Random books of recipes: what comes out of the floor is what the plan said, nothing appears and nothing is lost, also with orders taken back half way. */
    @Test void randomFactories() {
        int ready = 0; long steps = 0, worst = 0;
        for (int seed = 0; seed < 400; seed++) { var r = new Random(seed); int n = 14; var book = new HashMap<String, List<Recipe>>();
            for (int i = 4; i < n; i++) { var l = new ArrayList<Recipe>(); for (int k = 0; k < 1 + r.nextInt(2); k++) { var needs = new ArrayList<Recipe.Need>(); for (int q = 0; q < 1 + r.nextInt(3); q++) needs.add(new Recipe.Need(r.nextInt(3) == 0 ? List.of("i" + r.nextInt(i), "i" + r.nextInt(i)) : List.of("i" + r.nextInt(r.nextInt(8) == 0 ? n : i)), 1 + r.nextInt(4))); l.add(new Recipe("r" + i + "_" + k, r.nextInt(4) == 0, "i" + i, 1 + r.nextInt(4), needs, r.nextInt(5) == 0 ? Map.of("i" + r.nextInt(4), 1) : Map.of(), 100, 1 + r.nextInt(20))); } book.put("i" + i, l); }
            var g = new Goods(); for (int i = 0; i < n; i++) if (i < 4 || r.nextInt(4) == 0) g.all.put("i" + i, (long) r.nextInt(i < 4 ? 4000 : 20)); var before = g.all(); String want = "i" + (8 + r.nextInt(6)); long count = 1 + r.nextInt(40); long t0 = System.nanoTime(); var p = new Planner(i -> book.getOrDefault(i, List.of()), 4096).plan(want, count, before); worst = Math.max(worst, System.nanoTime() - t0); steps = Math.max(steps, p.steps()); if (!p.ready()) continue; ready++;
            var expect = new HashMap<>(before); for (var j : p.jobs()) { j.uses().forEach((k, v) -> expect.merge(k, -v, Long::sum)); expect.merge(j.recipe().makes(), j.times() * j.recipe().count(), Long::sum); j.recipe().also().forEach((k, v) -> expect.merge(k, v * j.times(), Long::sum)); }
            var s = new Shop(); var o = s.add(p); if (r.nextInt(4) == 0) { for (int t = 0; t < r.nextInt(60); t++) s.step(g, eu -> eu, 1); var held = s.held(); var sum = new HashMap<>(g.all()); held.forEach(h -> h.forEach((k, v) -> sum.merge(k, v, Long::sum))); if (!s.orders().isEmpty()) assertTrue(s.cancel(o.id, g)); assertEquals(clean(sum), clean(g.all())); assertEquals(0, s.held().size()); continue; }
            run(s, g, 2_000_000); assertTrue(s.orders().isEmpty(), "seed " + seed + " stopped"); assertEquals(clean(expect), clean(g.all()), "seed " + seed); assertTrue(g.has(want) >= before.getOrDefault(want, 0L) + count); }
        System.out.printf("random factories: %d of 400 orders could be made, at most %d steps and %.1f ms to plan%n", ready, steps, worst / 1e6); assertTrue(ready > 100);
    }
    private static Map<String, Long> clean(Map<String, Long> m) { var o = new TreeMap<>(m); o.values().removeIf(v -> v == 0); return o; }
}
