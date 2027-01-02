package com.miophas.atlas.engine.works;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.atlas.engine.geom.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** The looks of modules among their neighbours. */
class SkinTest {
    private static int at(Map<Long, Integer> m, int x, int y, int z) { return m.getOrDefault(LongMap.key(x, y, z), Grid.AIR); }
    private static Map<Long, Integer> random(long seed, int size, double full) { var r = new Random(seed); var m = new HashMap<Long, Integer>(); int kinds = 1 + r.nextInt(Kind.ALL.length); for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) for (int z = 0; z < size; z++) if (r.nextDouble() < full) { var k = Kind.ALL[r.nextInt(kinds)]; m.put(LongMap.key(x, y, z), Grid.of(k, switch (k.turn) { case NONE -> 0; case RUN -> r.nextInt(4); case SIDE -> r.nextInt(6); })); } return m; }
    private static float area(Quads q, int i) { float s = 0, t = 0; for (int k = 0; k < 3; k++) { float a = q.at[12 * i + 9 + k] - q.at[12 * i + k], b = q.at[12 * i + 3 + k] - q.at[12 * i + k]; s += a * a; t += b * b; } return (float) Math.sqrt(s * t); }

    @Test void everyVisibleFaceIsClosedAndNoHiddenOneIsDrawn() {
        for (int seed = 0; seed < 60; seed++) { var m = random(seed, 7, 0.15 + 0.014 * seed); Grid g = (x, y, z) -> at(m, x, y, z); var skin = new Skin(g);
            for (long k : m.keySet()) for (int f = 0; f < 6; f++) { int x = LongMap.x(k), y = LongMap.y(k), z = LongMap.z(k), v = m.get(k); var q = new Quads(); skin.face(x, y, z, f, v, q, null); int[] o = Kind.OUT[f]; int w = g.at(x + o[0], y + o[1], z + o[2]); boolean hidden = Grid.hides(w) || w >= 0 && (w & 255) == (v & 255); if (hidden) { assertEquals(0, q.count); continue; }
                double sum = 0; for (int i = 0; i < q.count; i++) { float n = q.way[3 * i] * o[0] + q.way[3 * i + 1] * o[1] + q.way[3 * i + 2] * o[2], deep = (q.at[12 * i] - x - 0.5f) * o[0] + (q.at[12 * i + 1] - y - 0.5f) * o[1] + (q.at[12 * i + 2] - z - 0.5f) * o[2]; if (n > 0.9f && deep < 0.50001f) sum += area(q, i); for (int c = 0; c < 12; c++) { float p = q.at[12 * i + c] - (c % 3 == 0 ? x : c % 3 == 1 ? y : z); assertTrue(p > -0.002f && p < 1.002f); } for (int c = 0; c < 8; c++) assertTrue(q.uv[8 * i + c] > -1e-4f && q.uv[8 * i + c] < 1.0001f); }
                assertEquals(1, sum, 1e-3, Grid.kind(v) + " " + f); } }
    }
    @Test void aWallHasNoLinesBetweenItsBlocksUntilItIsLarge() {
        for (int n = 1; n <= 3; n++) for (int f = 0; f < 6; f++) { var m = new HashMap<Long, Integer>(); int size = n; for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) m.put(f < 2 ? LongMap.key(i, 0, j) : f < 4 ? LongMap.key(i, j, 0) : LongMap.key(0, j, i), Grid.of(Kind.HULL, 0)); Grid g = (x, y, z) -> at(m, x, y, z); var q = new Quads(); var skin = new Skin(g); for (long k : m.keySet()) skin.face(LongMap.x(k), LongMap.y(k), LongMap.z(k), f, m.get(k), q, null); int seam = Skins.of("seam"), hi = Skins.of("seam_hi"), rivet = Skins.of("rivet"), r = 0; for (int i = 0; i < q.count; i++) { assertTrue(q.skin[i] != seam && q.skin[i] != hi, size + " " + f); if (q.skin[i] == rivet) r++; } assertEquals(4, r); }
        for (int n = 6; n <= 40; n++) { int size = n; Grid g = (x, y, z) -> z == 0 && x >= 0 && x < size && y >= 0 && y < 8 ? Grid.of(Kind.HULL, 0) : Grid.AIR; var skin = new Skin(g); int plates = 1, last = 0, longest = 0; for (int x = 1; x < n; x++) { var q = new Quads(); skin.face(x, 0, 0, 3, g.at(x, 0, 0), q, null); boolean line = false; for (int i = 0; i < q.count; i++) line |= q.skin[i] == Skins.of("seam_hi") && Math.abs(q.at[12 * i] - x) < 1e-4f && q.at[12 * i + 4] < q.at[12 * i + 1] - 0.9f; if (line) { plates++; longest = Math.max(longest, x - last); last = x; } } longest = Math.max(longest, n - last); assertTrue(longest <= 7 && plates >= 2, n + ": " + plates + " plates, the longest " + longest); }
    }
    @Test void theLookFollowsFromTheNeighboursAloneAndReachesNoFurtherThanTwoSections() {
        var r = new Random(7); for (int s = 0; s < 40; s++) { var m = new HashMap<Long, Integer>(); for (int x = -40; x < 40; x++) for (int y = 0; y < 3; y++) if (r.nextInt(30) > 0) m.put(LongMap.key(x, y, 0), Grid.of(r.nextInt(12) == 0 ? Kind.FRAME : Kind.HULL, 0)); int[] far = {0}; Grid g = (x, y, z) -> { far[0] = Math.max(far[0], Math.max(Math.abs(x), Math.abs(z))); return at(m, x, y, z); }; var one = new Quads(); new Skin(g).cell(0, 1, 0, one); assertTrue(far[0] <= Skin.FAR, "looks " + far[0] + " blocks away");
            // the same place seen after others have been looked at, and after a block has gone and come back
            var skin = new Skin(g); var two = new Quads(); for (int x = -20; x < 20; x++) skin.cell(x, 1, 0, new Quads()); skin.cell(0, 1, 0, two); assertArrayEquals(Arrays.copyOf(one.at, one.count * 12), Arrays.copyOf(two.at, two.count * 12)); assertArrayEquals(Arrays.copyOf(one.skin, one.count), Arrays.copyOf(two.skin, two.count)); }
    }
    @Test void rowsGiveWindingsAndFramesTheirWay() {
        for (int axis = 0; axis < 3; axis++) { int a = axis; Grid g = (x, y, z) -> (a == 0 ? y == 0 && z == 0 && x >= 0 && x < 5 : a == 1 ? x == 0 && z == 0 && y >= 0 && y < 5 : x == 0 && y == 0 && z >= 0 && z < 5) ? Grid.of(Kind.COIL, 0) : Grid.AIR; int p = 2; var q = new Quads(); new Skin(g).cell(a == 0 ? p : 0, a == 1 ? p : 0, a == 2 ? p : 0, q); int coil = Skins.of("coil"); int seen = 0; for (int i = 0; i < q.count; i++) if (q.skin[i] == coil) { seen++; int u = Math.abs(q.uv[8 * i + 6] - q.uv[8 * i]) > 0.5f ? 0 : 1; float[] e = new float[3]; for (int k = 0; k < 3; k++) e[k] = Math.abs(u == 0 ? q.at[12 * i + 3 + k] - q.at[12 * i + k] : q.at[12 * i + 9 + k] - q.at[12 * i + k]); assertTrue(e[a] > 0.9f, "strands across the row, axis " + a); } assertEquals(4, seen); }
    }
}
