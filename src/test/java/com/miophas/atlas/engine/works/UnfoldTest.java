package com.miophas.atlas.engine.works;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.atlas.engine.geom.*;
import java.util.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Every building that unfolds: what moves comes out of the blocks that were there, looks like them at the start, and never runs through anything. */
class UnfoldTest {
    private static final float SLACK = 0.02f;   // a third of a pixel

    /** A cuboid somewhere in space: middle, three half axes, the box around it. */
    private record Box(int joint, boolean sleeve, boolean rough, Vector3f mid, Vector3f[] half, float[] lo, float[] hi) {
        static Box of(int joint, Cubes.Solid s, Matrix4f place) {
            var m = s.turn() == null ? new Matrix4f(place) : new Matrix4f(place).mul(s.turn()); var mid = m.transformPosition(new Vector3f((s.x0() + s.x1()) / 2, (s.y0() + s.y1()) / 2, (s.z0() + s.z1()) / 2));
            var h = new Vector3f[]{m.transformDirection(new Vector3f((s.x1() - s.x0()) / 2, 0, 0)), m.transformDirection(new Vector3f(0, (s.y1() - s.y0()) / 2, 0)), m.transformDirection(new Vector3f(0, 0, (s.z1() - s.z0()) / 2))}; return of(joint, s.sleeve(), s.rough(), mid, h);
        }
        static Box of(int joint, boolean sleeve, boolean rough, Vector3f mid, Vector3f[] h) { float[] lo = new float[3], hi = new float[3]; for (int k = 0; k < 3; k++) { float e = Math.abs(h[0].get(k)) + Math.abs(h[1].get(k)) + Math.abs(h[2].get(k)); lo[k] = mid.get(k) - e; hi[k] = mid.get(k) + e; } return new Box(joint, sleeve, rough, mid, h, lo, hi); }
        static Box cell(int x, int y, int z) { return of(-1, false, false, new Vector3f(x + 0.5f, y + 0.5f, z + 0.5f), new Vector3f[]{new Vector3f(0.5f, 0, 0), new Vector3f(0, 0.5f, 0), new Vector3f(0, 0, 0.5f)}); }
        /** How deep two of them are in each other; 0 or less: they are not. */
        float meets(Box o) {
            for (int k = 0; k < 3; k++) if (lo[k] > o.hi[k] - SLACK || o.lo[k] > hi[k] - SLACK) return 0; float least = 9; var way = new Vector3f(o.mid).sub(mid); var axes = new ArrayList<Vector3f>(15); for (var h : half) axes.add(new Vector3f(h)); for (var h : o.half) axes.add(new Vector3f(h)); for (var a : half) for (var b : o.half) axes.add(new Vector3f(a).cross(b));
            for (var a : axes) { float l = a.length(); if (l < 1e-5f) continue; a.div(l); float r = 0; for (var h : half) r += Math.abs(h.dot(a)); for (var h : o.half) r += Math.abs(h.dot(a)); least = Math.min(least, r - Math.abs(way.dot(a))); if (least <= SLACK) return 0; } return least;
        }
        boolean holds(Vector3f p, float slack) { var d = new Vector3f(p).sub(mid); for (var h : half) { float l = h.length(); if (Math.abs(d.dot(h) / l) > l - slack) return false; } return true; }
    }
    private static List<Box> boxes(Drawing d, Pose p) { p.solve(); var out = new ArrayList<Box>(); for (var j : d.joints) for (var s : j.solids()) out.add(Box.of(j.index(), s, p.place(j.index()))); return out; }
    private static Work.View view(Work w, int l, double open) { var plant = w.plant(l); var v = new Work.View(plant.channels().size()); plant.read(v.value); v.open = open; return v; }
    private static void forAll(java.util.function.BiConsumer<Work, Integer> what) { for (var w : all()) for (int l = 0; l < w.layouts().size(); l++) if (w.unfold(l) > 0) what.accept(w, l); }

    @Test void whatMovesComesOutOfTheBlocksThatMakeWay() { forAll((w, l) -> {
        var d = w.draw(l); var p = new Pose(d); w.pose(l, view(w, l, 0), p); double volume = 0; for (var b : boxes(d, p)) { if (!b.sleeve) volume += 8 * b.half[0].length() * b.half[1].length() * b.half[2].length();
            for (int i = 0; i < 27; i++) { var c = new Vector3f(b.mid).add(new Vector3f(b.half[0]).mul((i % 3 - 1) * 0.98f)).add(new Vector3f(b.half[1]).mul((i / 3 % 3 - 1) * 0.98f)).add(new Vector3f(b.half[2]).mul((i / 9 - 1) * 0.98f)); int x = (int) Math.floor(c.x), y = (int) Math.floor(c.y), z = (int) Math.floor(c.z); assertTrue(d.opens.contains(LongMap.key(x, y, z)) || b.sleeve && Grid.hides(d.grid(true).at(x, y, z)) || y < 0, w.id() + ": " + d.joints.get(b.joint).id() + " begins outside of the blocks at " + x + " " + y + " " + z); } }
        assertTrue(volume <= d.opens.size() + 0.01, w.id() + ": " + volume + " blocks of metal out of " + d.opens.size()); }); }

    @Test void theFirstPictureOfTheMachineIsTheLastOneOfTheBlocks() { forAll((w, l) -> {
        var d = w.draw(l); var p = new Pose(d); w.pose(l, view(w, l, 0), p); var near = new HashMap<Long, List<Box>>(); for (var b : boxes(d, p)) if (!b.rough) for (int x = (int) Math.floor(b.lo[0] - 0.05f); x <= b.hi[0] + 0.05f; x++) for (int y = (int) Math.floor(b.lo[1] - 0.05f); y <= b.hi[1] + 0.05f; y++) for (int z = (int) Math.floor(b.lo[2] - 0.05f); z <= b.hi[2] + 0.05f; z++) near.computeIfAbsent(LongMap.key(x, y, z), k -> new ArrayList<>()).add(b); var grid = d.grid(true); var skin = new Skin(grid); var parts = new HashMap<Long, List<float[]>>();
        var drawn = new ArrayList<Quads>(); for (var j : d.joints) { var q = new Quads(); q.add(j.quads()); q.move(p.place(j.index())); drawn.add(q); } for (var m : d.swarms) for (int i = 0; i < m.size(); i++) { var q = new Quads(); q.add(m.quads()); q.move(new Matrix4f().translation(m.places()[3 * i], m.places()[3 * i + 1], m.places()[3 * i + 2]).mul(p.place(m.joint()))); drawn.add(q); }
        for (var q : drawn) { for (int i = 0; i < q.count; i++) { float[] f = new float[22]; System.arraycopy(q.at, 12 * i, f, 0, 12); System.arraycopy(q.uv, 8 * i, f, 12, 8); f[20] = q.skin[i]; f[21] = q.way[3 * i] + 2 * q.way[3 * i + 1] + 4 * q.way[3 * i + 2]; float x = (f[0] + f[6]) / 2 - q.way[3 * i] * 0.01f, y = (f[1] + f[7]) / 2 - q.way[3 * i + 1] * 0.01f, z = (f[2] + f[8]) / 2 - q.way[3 * i + 2] * 0.01f; parts.computeIfAbsent(LongMap.key((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)), k -> new ArrayList<>()).add(f); } }
        int seen = 0; for (long k : d.opens) { var q = new Quads(); skin.cell(LongMap.x(k), LongMap.y(k), LongMap.z(k), q); for (int i = 0; i < q.count; i++) { int face = i; for (float[] uw : new float[][]{{0.31f, 0.27f}, {0.82f, 0.63f}}) {
            var c = new Vector3f(); float[] t = new float[2]; for (int n = 0; n < 3; n++) c.setComponent(n, q.at[12 * i + n] + (q.at[12 * i + 9 + n] - q.at[12 * i + n]) * uw[0] + (q.at[12 * i + 3 + n] - q.at[12 * i + n]) * uw[1]); for (int n = 0; n < 2; n++) t[n] = q.uv[8 * i + n] + (q.uv[8 * i + 6 + n] - q.uv[8 * i + n]) * uw[0] + (q.uv[8 * i + 2 + n] - q.uv[8 * i + n]) * uw[1]; var n = new Vector3f(q.way[3 * i], q.way[3 * i + 1], q.way[3 * i + 2]); seen++;
            assertTrue(parts.getOrDefault(k, List.of()).stream().anyMatch(f -> f[20] == q.skin[face] && same(f, c, t, n)), w.id() + ": a face of the block " + LongMap.x(k) + " " + LongMap.y(k) + " " + LongMap.z(k) + " is missing on the parts: " + c + " of " + n + " skin " + q.skin[face] + " " + t[0] + " " + t[1] + ", there are " + parts.getOrDefault(k, List.of()).stream().filter(f -> f[21] == n.x + 2 * n.y + 4 * n.z && Math.min(f[1], f[7]) < c.y && Math.max(f[1], f[7]) > c.y).map(f -> java.util.Arrays.toString(f)).toList());
            var out = new Vector3f(c).add(new Vector3f(n).mul(0.012f)); for (var b : near.getOrDefault(k, List.of())) if (b.holds(out, 0)) fail(w.id() + ": " + d.joints.get(b.joint).id() + " stands out of the closed block at " + out); } } } assertTrue(seen > 20); }); }
    private static boolean same(float[] f, Vector3f p, float[] t, Vector3f n) {
        if (Math.abs(f[21] - (n.x + 2 * n.y + 4 * n.z)) > 0.01f) return false; var a = new Vector3f(f[0], f[1], f[2]); var v = new Vector3f(f[3], f[4], f[5]).sub(a); var u = new Vector3f(f[9], f[10], f[11]).sub(a); var d = new Vector3f(p).sub(a); if (Math.abs(d.dot(n)) > 0.002f) return false; float s = d.dot(u) / u.lengthSquared(), r = d.dot(v) / v.lengthSquared(); if (s < -1e-3 || s > 1.001 || r < -1e-3 || r > 1.001) return false;
        for (int k = 0; k < 2; k++) if (Math.abs(f[12 + k] + (f[18 + k] - f[12 + k]) * s + (f[14 + k] - f[12 + k]) * r - t[k]) > 0.004f) return false; return true;
    }

    private static List<Work> all() { var l = new ArrayList<Work>(Works.ALL); l.addAll(Works.PARTS); return l; }
    /** In tenths of a second, several moments at once; parts are compared only with those in the same blocks of space. */
    private static void clear(Work w, int l) {
        var d = w.draw(l); var grid = d.grid(false); double end = w.unfold(l); int spin = 8, n = (int) (end / 0.1) + 1;
        java.util.stream.IntStream.rangeClosed(0, n + spin).parallel().forEach(i -> { var p = new Pose(d); var v = view(w, l, Math.min(end, i * 0.1)); if (i > n) for (int k = 0; k < v.angle.length; k++) v.angle[k] = (i - n) * 0.137; w.pose(l, v, p); var all = boxes(d, p); String when = w.id() + " " + w.layouts().get(l) + " at " + i / 10.0 + " s: "; var at = new HashMap<Long, List<Box>>();
            for (var x : all) { if (x.sleeve) continue; for (int cx = (int) Math.floor(x.lo[0] + SLACK); cx < x.hi[0] - SLACK; cx++) for (int cy = (int) Math.floor(x.lo[1] + SLACK); cy < x.hi[1] - SLACK; cy++) for (int cz = (int) Math.floor(x.lo[2] + SLACK); cz < x.hi[2] - SLACK; cz++) { if (grid.at(cx, cy, cz) >= 0) { float deep = x.meets(Box.cell(cx, cy, cz)); assertTrue(deep <= 0, () -> when + d.joints.get(x.joint).id() + " and a block by " + deep * 16 + " px near " + x.mid); }
                var here = at.computeIfAbsent(LongMap.key(cx, cy, cz), k -> new ArrayList<>()); for (var y : here) if (y.joint != x.joint) { float deep = x.meets(y); assertTrue(deep <= 0, () -> when + d.joints.get(x.joint).id() + " and " + d.joints.get(y.joint).id() + " by " + deep * 16 + " px"); } here.add(x); } } });
    }
    @org.junit.jupiter.api.TestFactory List<org.junit.jupiter.api.DynamicTest> nothingRunsThroughAnything() { var out = new ArrayList<org.junit.jupiter.api.DynamicTest>(); for (var w : all()) for (int l = 0; l < w.layouts().size(); l++) { int k = l; if (w.unfold(l) > 0) out.add(org.junit.jupiter.api.DynamicTest.dynamicTest(w.id() + " " + w.layouts().get(l), () -> clear(w, k))); } return out; }

    @Test void itGoesBackToTheSameBlocksFromAnywhere() { forAll((w, l) -> {
        var d = w.draw(l); Pose a = new Pose(d), b = new Pose(d); var r = new Random(4); double at = 0, end = w.unfold(l); int way = 1; for (int t = 0; t < 600; t++) { if (r.nextInt(40) == 0) way = -way; at = Math.clamp(at + way * 0.05, 0, end); w.pose(l, view(w, l, at), a); } for (; at > 0; at = Math.max(0, at - 0.05)) w.pose(l, view(w, l, at), a); w.pose(l, view(w, l, 0), a); w.pose(l, view(w, l, 0), b); a.solve(); b.solve();
        for (var j : d.joints) assertTrue(a.place(j.index()).equals(b.place(j.index()), 1e-6f), w.id() + ": " + j.id()); }); }

    /** Both arms of a breaker on their whole way, each pair of lines at a different moment: they pass the posts, the gantries and the hoods, and their tips meet at the end and not before. */
    @Test void breakersMeetOnlyEachOther() {
        var w = Works.of("argus"); var d = w.draw(0); var grid = d.grid(false); var v = view(w, 0, w.unfold(0)); int n = Argus.lines(0);
        for (double q = 0; q <= 1.0001; q += 0.01) { for (int i = 0; i < n; i++) v.value[3 + 3 * i] = (float) Math.min(1, (q + 0.25 * i) % 1.0001); var p = new Pose(d); w.pose(0, v, p); var all = boxes(d, p).stream().filter(x -> !x.sleeve && d.joints.get(x.joint).id().startsWith("arm") || d.joints.get(x.joint).id().startsWith("hood")).toList();
            for (var x : all) { for (int cx = (int) Math.floor(x.lo[0] + SLACK); cx < x.hi[0] - SLACK; cx++) for (int cy = (int) Math.floor(x.lo[1] + SLACK); cy < x.hi[1] - SLACK; cy++) for (int cz = (int) Math.floor(x.lo[2] + SLACK); cz < x.hi[2] - SLACK; cz++) if (grid.at(cx, cy, cz) >= 0) assertTrue(x.meets(Box.cell(cx, cy, cz)) <= 0, d.joints.get(x.joint).id() + " at " + q + " runs into " + cx + " " + cy + " " + cz); for (var y : all) if (y.joint != x.joint) assertTrue(x.meets(y) <= 0, d.joints.get(x.joint).id() + " and " + d.joints.get(y.joint).id() + " at " + q); } }
        for (int i = 0; i < n; i++) v.value[3 + 3 * i] = 1; var p = new Pose(d); w.pose(0, v, p); var all = boxes(d, p); for (int i = 0; i < n; i++) { float[] z = new float[2]; for (int k = 0; k < 2; k++) { int j = d.joint("arm" + k + "/" + i); var b = all.stream().filter(x -> x.joint == j && !x.sleeve).findFirst().orElseThrow(); int s = (i & 1) == 0 ? -1 : 1; z[k] = (k == 0) == (s > 0) ? b.hi[2] : b.lo[2]; } assertEquals(z[0], z[1], 1e-3f, "the tips of line " + i); }
    }

    /** The piles touch their bar when they have come up, and the light between the plates is as high as the charge. */
    @Test void pilesReachTheBar() {
        var w = Works.of("volta"); var d = w.draw(2); var v = view(w, 2, w.unfold(2)); v.value[1] = 1; var p = new Pose(d); w.pose(2, v, p); p.solve(); for (int h = 0; h < 2 * Volta.rows(2); h++) { float top = 95.4f / 16 + p.place(d.joint("pole" + h)).m31(); assertTrue(top > 9.9 && top < 10.1, "pole " + h + " ends at " + top); var c = p.place(d.joint("charge" + h)); assertEquals(top - 0.5, c.m31() + c.m11(), 0.1); }
    }

    /** A capsule on its whole way, up and down: through the gate, between the coils, past the other one. */
    @Test void capsulesMeetNothing() {
        var w = Works.of("hermes"); var d = w.draw(0); var grid = d.grid(false); var v = view(w, 0, w.unfold(0)); java.util.function.BiConsumer<Double, Double> look = (a, b) -> { v.value[1] = (float) (double) a; v.value[4] = (float) (double) b; var p = new Pose(d); w.pose(0, v, p); var all = boxes(d, p).stream().filter(x -> !x.sleeve).toList();
            for (var x : all) { if (!d.joints.get(x.joint).id().startsWith("pod") || x.half[0].length() < 0.01f) continue; for (int cx = (int) Math.floor(x.lo[0] + SLACK); cx < x.hi[0] - SLACK; cx++) for (int cy = (int) Math.floor(x.lo[1] + SLACK); cy < x.hi[1] - SLACK; cy++) for (int cz = (int) Math.floor(x.lo[2] + SLACK); cz < x.hi[2] - SLACK; cz++) if (grid.at(cx, cy, cz) >= 0) assertTrue(x.meets(Box.cell(cx, cy, cz)) <= 0, "capsules at " + a + " and " + b + ": a block at " + cx + " " + cy + " " + cz);
                for (var y : all) if (y.joint != x.joint && y.half[0].length() > 0.01f) assertTrue(x.meets(y) <= 0, "capsules at " + a + " and " + b + ": " + d.joints.get(y.joint).id()); } };
        for (double q = 0; q <= 1; q += 0.02) { look.accept(1 + q, 0.0); look.accept(2 + q, 0.0); look.accept(3.0, q); look.accept(1 - q, -1.0); look.accept(0.0, -1 - q); look.accept(0.0, -2 - q); }
    }
}
