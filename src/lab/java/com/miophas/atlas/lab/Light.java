// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lab;

import com.miophas.atlas.engine.geom.*;
import java.util.ArrayDeque;

/** The light of the game on a building: light of the sky and of lamps spreads from block to block and loses one for each, and corners are darker. */
final class Light {
    private final int x0, y0, z0, w, h, d; private final byte[] sky, lamp; private final boolean[] full; private final Grid grid;
    Light(Drawing drawing, Grid grid) {
        this.grid = grid; int a = 0, b = 0, c = 0, e = 0, f = 0, g = 0; for (var z : drawing.zones) { var q = z.cells(); for (int i = 0; i < q.size(); i++) { a = Math.min(a, q.x[i]); b = Math.max(b, q.x[i]); c = Math.max(c, q.y[i]); e = Math.min(e, q.z[i]); f = Math.max(f, q.z[i]); g = Math.min(g, q.y[i]); } }
        x0 = a - 17; y0 = g - 2; z0 = e - 17; w = b + 18 - x0; h = c + 18 - y0; d = f + 18 - z0; sky = new byte[w * h * d]; lamp = new byte[sky.length]; full = new boolean[sky.length]; var todo = new ArrayDeque<Integer>();
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) { int v = grid.at(x + x0, y + y0, z + z0), i = at(x, y, z); full[i] = Grid.hides(v) || y + y0 < 0 && v == Grid.AIR && !dug(drawing, x + x0, y + y0, z + z0); if (v >= 0 && Grid.kind(v).light() > 0) { lamp[i] = (byte) Grid.kind(v).light(); todo.add(i); } }
        spread(lamp, todo); for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) for (int y = h - 1; y >= 0 && !full[at(x, y, z)]; y--) { sky[at(x, y, z)] = 15; todo.add(at(x, y, z)); } spread(sky, todo);
    }
    private static boolean dug(Drawing d, int x, int y, int z) { for (var r : d.rooms) if (x >= r.x0() && x <= r.x1() && y >= r.y0() && y <= r.y1() && z >= r.z0() && z <= r.z1()) return true; return false; }
    /** The air that can be reached from outside, also through glass: what looks into any other hollow is never seen from there. */
    boolean[] outside() { var seen = new boolean[full.length]; var todo = new ArrayDeque<Integer>(); int s = at(0, h - 1, 0); seen[s] = true; todo.add(s); int[] step = {1, -1, w, -w, w * d, -w * d}; while (!todo.isEmpty()) { int i = todo.poll(), x = i % w, z = i / w % d, y = i / w / d; for (int k = 0; k < 6; k++) { if (k == 0 && x == w - 1 || k == 1 && x == 0 || k == 2 && z == d - 1 || k == 3 && z == 0 || k == 4 && y == h - 1 || k == 5 && y == 0) continue; int j = i + step[k]; if (!full[j] && !seen[j]) { seen[j] = true; todo.add(j); } } } return seen; }
    boolean reached(boolean[] seen, int x, int y, int z) { int a = x - x0, b = y - y0, c = z - z0; return a < 0 || b < 0 || c < 0 || a >= w || b >= h || c >= d || seen[at(a, b, c)]; }
    private int at(int x, int y, int z) { return (y * d + z) * w + x; }
    private void spread(byte[] l, ArrayDeque<Integer> todo) { int[] step = {1, -1, w, -w, w * d, -w * d}; while (!todo.isEmpty()) { int i = todo.poll(), v = l[i] - 1; if (v <= 0) continue; int x = i % w, z = i / w % d, y = i / w / d; for (int k = 0; k < 6; k++) { if (k == 0 && x == w - 1 || k == 1 && x == 0 || k == 2 && z == d - 1 || k == 3 && z == 0 || k == 4 && y == h - 1 || k == 5 && y == 0) continue; int j = i + step[k]; if (!full[j] && l[j] < v) { l[j] = (byte) v; todo.add(j); } } } }
    /** Sky, lamp and corner light, 0 to 1, at a corner of a face. */
    void sample(float px, float py, float pz, float nx, float ny, float nz, float[] out) {
        float[] p = {px + nx * 0.5f - x0, py + ny * 0.5f - y0, pz + nz * 0.5f - z0}, n = {nx, ny, nz}; for (int i = 0; i < 3; i++) if (Math.abs(n[i]) > 0.9f) p[i] = (float) Math.floor(p[i] + n[i] * 0.01f) + 0.5f; else p[i] += 1e-4f;
        float s = 0, l = 0, o = 0, t = 0; int ix = (int) Math.floor(p[0] - 0.5f), iy = (int) Math.floor(p[1] - 0.5f), iz = (int) Math.floor(p[2] - 0.5f);
        for (int k = 0; k < 8; k++) { int x = ix + (k & 1), y = iy + (k >> 1 & 1), z = iz + (k >> 2); float q = (1 - Math.abs(p[0] - 0.5f - x)) * (1 - Math.abs(p[1] - 0.5f - y)) * (1 - Math.abs(p[2] - 0.5f - z)); if (q < 1e-5f) continue; if (x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d) { s += q; t += q; o += q; continue; } int i = at(x, y, z); if (full[i]) { o += q * 0.2f; continue; } s += q * sky[i] / 15; l += q * lamp[i] / 15; t += q; o += q; }
        if (t < 1e-3f) { near(p, out); } else { out[0] = s / t; out[1] = l / t; } out[2] = o;
    }
    /** For a part that still sits inside its block: the light of the nearest open place. */
    private void near(float[] p, float[] out) { int x = (int) p[0], y = (int) p[1], z = (int) p[2]; out[0] = 0; out[1] = 0; for (int r = 1; r < 5; r++) { for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) for (int c = -r; c <= r; c++) { int i = x + a, j = y + b, k = z + c; if (i < 0 || j < 0 || k < 0 || i >= w || j >= h || k >= d || full[at(i, j, k)]) continue; out[0] = Math.max(out[0], sky[at(i, j, k)] / 15f); out[1] = Math.max(out[1], lamp[at(i, j, k)] / 15f); } if (out[0] + out[1] > 0) return; } }
    /** Whether a light at a place can be seen from here. */
    float sees(float x, float y, float z, float tx, float ty, float tz, float stop) { float dx = tx - x, dy = ty - y, dz = tz - z, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz); int n = (int) ((l - stop) * 2); for (int i = 1; i < n; i++) { float t = (i * 0.5f + 0.35f) / l; if (Grid.hides(grid.at((int) Math.floor(x + dx * t), (int) Math.floor(y + dy * t), (int) Math.floor(z + dz * t)))) return 0; } return 1; }
}
