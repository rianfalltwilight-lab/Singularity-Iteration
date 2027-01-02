// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import org.joml.Matrix4f;

/** Draws what moves: cuboids and nothing else, in 1/16 of a block. Round things are made of several. A face longer than a block is cut at every block, so its picture is as large as on the blocks around it. */
public final class Cubes {
    public final Quads quads = new Quads(); private Matrix4f turn; private int side = Skins.of("steel"), end = side, under = side; private int glow; private float tone = 1; private boolean sleeve, light, flat;
    /** A cuboid that is really there, for the tests: where parts meet. {@code sleeve}: a rod or a pin that runs inside other parts. {@code rough}: whole blocks, whose faces may lie a little deeper. */
    public record Solid(Matrix4f turn, float x0, float y0, float z0, float x1, float y1, float z1, boolean sleeve, boolean rough) { public float volume() { return (x1 - x0) * (y1 - y0) * (z1 - z0); } }
    public final java.util.List<Solid> solids = new java.util.ArrayList<>();
    /** What follows is light and no matter: it may be anywhere. */
    public Cubes light(int group) { light = group > 0; if (light) skin("light"); glow = group; return this; }
    /** What follows runs inside other parts. */
    public Cubes sleeve(boolean on) { sleeve = on; return this; }
    public Cubes skin(String name) { flat = false; side = end = under = Skins.of(name); glow = 0; return this; }
    /** Another picture on the two ends of the longest way. */
    public Cubes skin(String name, String ends) { flat = false; side = Skins.of(name); end = under = Skins.of(ends); glow = 0; return this; }
    /** A plate that lies flat: another picture above than below. */
    public Cubes plate(String name, String above, String below) { side = Skins.of(name); end = Skins.of(above); under = Skins.of(below); glow = 0; flat = true; return this; }
    public Cubes tone(double t) { tone = (float) t; return this; }
    /** Shines by itself: 1 like a lamp, 2 and more as strong as the pose says for this group. */
    public Cubes glow(int group) { glow = group; return this; }
    public Cubes with(Matrix4f m, Runnable what) { var was = turn; turn = was == null ? m : new Matrix4f(was).mul(m); what.run(); turn = was; return this; }
    /** {@code n} times around the z axis of the part. */
    public Cubes around(int n, Runnable what) { for (int i = 0; i < n; i++) with(new Matrix4f().rotateZ((float) (2 * Math.PI * i / n)), what); return this; }
    public Cubes aroundY(int n, Runnable what) { for (int i = 0; i < n; i++) with(new Matrix4f().rotateY((float) (2 * Math.PI * i / n)), what); return this; }
    /** In sixteenths. */
    public Cubes px(double x0, double y0, double z0, double x1, double y1, double z1) { return box(x0 / 16, y0 / 16, z0 / 16, x1 / 16, y1 / 16, z1 / 16); }
    public Cubes mid(double x, double y, double z, double wx, double wy, double wz) { return box(x - wx / 2, y - wy / 2, z - wz / 2, x + wx / 2, y + wy / 2, z + wz / 2); }
    public Cubes box(double x0, double y0, double z0, double x1, double y1, double z1) {
        if (!light) solids.add(new Solid(turn, (float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, sleeve, false)); double[] lo = {x0, y0, z0}, hi = {x1, y1, z1}; int ax = flat ? 1 : hi[1] - lo[1] >= hi[0] - lo[0] && hi[1] - lo[1] >= hi[2] - lo[2] ? 1 : hi[0] - lo[0] >= hi[2] - lo[2] ? 0 : 2;
        for (int f = 0; f < 6; f++) { int[] o = Kind.OUT[f], r = Kind.RIGHT[f], d = Kind.DOWN[f]; int n = f < 2 ? 1 : f < 4 ? 2 : 0, a = r[0] != 0 ? 0 : 2, b = d[1] != 0 ? 1 : 2; double w = (f & 1) == 0 ? lo[n] : hi[n]; int cell = (int) Math.floor((f & 1) == 0 ? w + 1e-6 : w - 1e-6); boolean plus = o[n] > 0; float deep = (float) ((plus ? cell + 1 - w : w - cell) * 32); int skin = n == ax ? f == 0 ? under : end : side, q = n != ax && end != side && r[ax] != 0 ? 1 : 0;
            for (int i = (int) Math.floor(lo[a] + 1e-6); i < hi[a] - 1e-6; i++) for (int j = (int) Math.floor(lo[b] + 1e-6); j < hi[b] - 1e-6; j++) {
                float a0 = (float) Math.max(0, lo[a] - i) * 32, a1 = (float) Math.min(1, hi[a] - i) * 32, b0 = (float) Math.max(0, lo[b] - j) * 32, b1 = (float) Math.min(1, hi[b] - j) * 32; int[] c = new int[3]; c[n] = cell; c[a] = i; c[b] = j;
                quads.face(c[0], c[1], c[2], f, r[a] > 0 ? a0 : 32 - a1, d[b] > 0 ? b0 : 32 - b1, r[a] > 0 ? a1 : 32 - a0, d[b] > 0 ? b1 : 32 - b0, deep, skin, q, tone, glow, turn); } }
        return this;
    }
    /**
     * A piece of a block: what the closed block showed there stays on it, down to the last pixel, and the faces that only now come to
     * light get the picture of this part. Places in sixteenths inside the block {@code x y z}; the part is drawn around {@code ox oy oz}.
     */
    public Cubes carve(Skin skin, Grid grid, int x, int y, int z, double x0, double y0, double z0, double x1, double y1, double z1, double ox, double oy, double oz) {
        var q = new Quads(); skin.cell(x, y, z, q); int v = grid.at(x, y, z); float[] lo = {(float) (x + x0 / 16), (float) (y + y0 / 16), (float) (z + z0 / 16)}, hi = {(float) (x + x1 / 16), (float) (y + y1 / 16), (float) (z + z1 / 16)}; var m = new Matrix4f().translation((float) -ox, (float) -oy, (float) -oz); if (turn != null) m = new Matrix4f(turn).mul(m);
        q.clip(lo, hi); q.move(m); quads.add(q); double[] a = {lo[0], lo[1], lo[2]}, b = {hi[0], hi[1], hi[2]}; double in = (Grid.kind(v).deep + 0.6) / 32; int[] at = {x, y, z};
        for (int f = 0; f < 6; f++) { int[] o = Kind.OUT[f]; int w = grid.at(x + o[0], y + o[1], z + o[2]); if (Grid.hides(w) || w >= 0 && (w & 255) == (v & 255)) continue; int n = f < 2 ? 1 : f < 4 ? 2 : 0; if (o[n] > 0 && b[n] > at[n] + 1 - 1e-5) b[n] -= in; else if (o[n] < 0 && a[n] < at[n] + 1e-5) a[n] += in; }
        return box(a[0] - ox, a[1] - oy, a[2] - oz, b[0] - ox, b[1] - oy, b[2] - oz);
    }
    /** The whole block. */
    public Cubes carve(Skin skin, Grid grid, int x, int y, int z, double ox, double oy, double oz) { return carve(skin, grid, x, y, z, 0, 0, 0, 16, 16, 16, ox, oy, oz); }
    /**
     * Blocks that move as one. What was to be seen of them in the building looks just the same; the sides that come to light look as
     * if nothing had ever stood beside them.
     */
    public Cubes blocks(Skin skin, Grid grid, int x0, int y0, int z0, int x1, int y1, int z1, double ox, double oy, double oz) {
        Grid alone = (x, y, z) -> x < x0 || y < y0 || z < z0 || x > x1 || y > y1 || z > z1 ? Grid.AIR : grid.at(x, y, z); var own = new Skin(alone); var q = new Quads();
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int v = grid.at(x, y, z); if (v < 0) continue; for (int f = 0; f < 6; f++) { int[] o = Kind.OUT[f]; int w = grid.at(x + o[0], y + o[1], z + o[2]); boolean hid = Grid.hides(w) || w >= 0 && (w & 255) == (v & 255); (hid ? own : skin).face(x, y, z, f, v, q, null); } }
        var m = new Matrix4f().translation((float) -ox, (float) -oy, (float) -oz); if (turn != null) m = new Matrix4f(turn).mul(m); q.move(m); quads.add(q); solids.add(new Solid(turn, (float) (x0 - ox), (float) (y0 - oy), (float) (z0 - oz), (float) (x1 + 1 - ox), (float) (y1 + 1 - oy), (float) (z1 + 1 - oz), sleeve, true)); return this;
    }
    /**
     * A slice of several blocks at once, between two places {@code from} and {@code to} on one way ({@code axis} 0 x, 1 y, 2 z; in blocks): what the blocks showed stays on it,
     * and the cuts get the picture of this part. All blocks of a slice are of one kind.
     */
    public Cubes slice(Skin skin, Grid grid, int x0, int y0, int z0, int x1, int y1, int z1, int axis, double from, double to, double ox, double oy, double oz) {
        var q = new Quads(); int v = grid.at(x0, y0, z0); for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) skin.cell(x, y, z, q); int[] p = {x0, y0, z0}, e = {x1 + 1, y1 + 1, z1 + 1}; float[] lo = {x0, y0, z0}, hi = {x1 + 1, y1 + 1, z1 + 1}; lo[axis] = (float) from; hi[axis] = (float) to; var m = new Matrix4f().translation((float) -ox, (float) -oy, (float) -oz); if (turn != null) m = new Matrix4f(turn).mul(m);
        q.clip(lo, hi); q.move(m); quads.add(q); double[] a = {lo[0], lo[1], lo[2]}, b = {hi[0], hi[1], hi[2]}; double in = (Grid.kind(v).deep + 0.6) / 32;
        for (int f = 0; f < 6; f++) { int[] o = Kind.OUT[f]; int n = f < 2 ? 1 : f < 4 ? 2 : 0; boolean plus = o[n] > 0, open = false; for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int[] at = {x, y, z}; if (at[n] != (plus ? e[n] - 1 : p[n])) continue; int w = grid.at(x + o[0], y + o[1], z + o[2]); open |= !(Grid.hides(w) || w >= 0 && (w & 255) == (v & 255)); } if (!open) continue; if (plus && b[n] > e[n] - 1e-5) b[n] -= in; else if (!plus && a[n] < p[n] + 1e-5) a[n] += in; }
        return box(a[0] - ox, a[1] - oy, a[2] - oz, b[0] - ox, b[1] - oy, b[2] - oz);
    }
    public Cubes put(Quads q) { quads.add(q); return this; }
}
