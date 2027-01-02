// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.HashMap;
import java.util.Map;

/** Draws a building out of blocks. All places are whole blocks and both ends belong to the box. What is drawn later replaces what was there. */
public final class Pen {
    record Cell(int x, int y, int z, Kind kind, int form, Stage stage) { }
    final Map<Long, Cell> cells = new HashMap<>(); private Stage stage = Stage.FRAME; private int quarter, dx, dy, dz, glass; private boolean flip;
    public Pen stage(Stage s) { stage = s; return this; }
    /** Draws the same thing turned by quarters around the middle block, from north to east. */
    public Pen turn(int quarters, Runnable what) { int q = quarter, x = dx, y = dy, z = dz; quarter = quarters & 3; dx = dy = dz = 0; what.run(); quarter = q; dx = x; dy = y; dz = z; return this; }
    public Pen four(Runnable what) { for (int i = 0; i < 4; i++) turn(i, what); return this; }
    public Pen move(int x, int y, int z, Runnable what) { int a = dx, b = dy, c = dz; dx += x; dy += y; dz += z; what.run(); dx = a; dy = b; dz = c; return this; }

    /** Draws the same thing as a mirror would show it: what stood at x stands at {@code sum - x}. */
    public Pen mirror(int sum, Runnable what) { boolean f = flip; int g = glass; flip = true; glass = sum; what.run(); flip = f; glass = g; return this; }

    /** {@code form} is a side; only kinds that have one look at it. */
    public Pen set(Kind k, int form, int x, int y, int z) { if (k.turn != Kind.Turn.SIDE && form > 3) form = 0; if (flip) { x = glass - x; if (k.turn == Kind.Turn.SIDE && form > 3) form ^= 1; } x += dx; y += dy; z += dz; for (int i = 0; i < quarter; i++) { int t = x; x = -z; z = t; } cells.put(LongMap.key(x, y, z), new Cell(x, y, z, k, k.turnedForm(form, quarter), stage)); return this; }
    public Pen set(Kind k, int x, int y, int z) { return set(k, k.turn == Kind.Turn.SIDE ? 2 : 0, x, y, z); }
    /** With a side: the front looks north unless said otherwise. */
    public Pen box(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { return box(k, k.turn == Kind.Turn.SIDE ? 2 : 0, x0, y0, z0, x1, y1, z1); }
    public Pen box(Kind k, int form, int x0, int y0, int z0, int x1, int y1, int z1) { for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) set(k, form, x, y, z); return this; }
    /** The four walls of a box. */
    public Pen walls(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { boolean w = k.turn == Kind.Turn.SIDE; return box(k, w ? 2 : 0, x0, y0, z0, x1, y1, z0).box(k, w ? 3 : 0, x0, y0, z1, x1, y1, z1).box(k, w ? 4 : 0, x0, y0, z0 + 1, x0, y1, z1 - 1).box(k, w ? 5 : 0, x1, y0, z0 + 1, x1, y1, z1 - 1); }
    /** A square ring around an axis along z: {@code r} blocks from the middle. */
    public Pen walls3(Kind k, int cx, int cy, int r, int z0, int z1) { return box(k, cx - r, cy + r, z0, cx + r, cy + r, z1).box(k, cx - r, cy - r, z0, cx + r, cy - r, z1).box(k, cx - r, cy - r + 1, z0, cx - r, cy + r - 1, z1).box(k, cx + r, cy - r + 1, z0, cx + r, cy + r - 1, z1); }
    /** The twelve edges of a box. */
    public Pen frame(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { for (int y : new int[]{y0, y1}) walls(k, x0, y, z0, x1, y, z1); return posts(k, x0, y0, z0, x1, y1, z1); }
    public Pen posts(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { return box(k, x0, y0, z0, x0, y1, z0).box(k, x1, y0, z0, x1, y1, z0).box(k, x0, y0, z1, x0, y1, z1).box(k, x1, y0, z1, x1, y1, z1); }
    public Pen clear(int x0, int y0, int z0, int x1, int y1, int z1) { for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int a = (flip ? glass - x : x) + dx, b = y + dy, c = z + dz; for (int i = 0; i < quarter; i++) { int t = a; a = -c; c = t; } cells.remove(LongMap.key(a, b, c)); } return this; }
    /** Lets a building draw with a tool of its own in the middle of a row of calls. */
    public Pen also(java.util.function.Consumer<Pen> what) { what.accept(this); return this; }
    public boolean has(int x, int y, int z) { return cells.containsKey(LongMap.key(x, y, z)); }

    // ---- round things, made of blocks: a block belongs to the figure when its middle does. They are the same in all four quarters
    /** How far a block lies outside, for a figure with eight sides: flat sides of blocks and corners of steps. */
    public static double eight(double x, double z) { x = Math.abs(x); z = Math.abs(z); return Math.max(Math.max(x, z), (x + z) * 0.70711); }
    public static double round(double x, double z) { return Math.sqrt(x * x + z * z); }
    @FunctionalInterface public interface Far { double of(double x, double z); }
    /** All blocks of a layer between two distances, both ends included. */
    public Pen ring(Kind k, Far far, double in, double out, int y0, int y1) { int n = (int) Math.ceil(out) + 1; for (int z = -n; z <= n; z++) for (int x = -n; x <= n; x++) { double r = far.of(x, z); if (r >= in && r <= out) for (int y = y0; y <= y1; y++) set(k, k.turn == Kind.Turn.SIDE ? Math.abs(x) > Math.abs(z) ? x > 0 ? 4 : 5 : z > 0 ? 2 : 3 : 0, x, y, z); } return this; }
    public Pen disc(Kind k, Far far, double out, int y0, int y1) { return ring(k, far, 0, out, y0, y1); }
}
