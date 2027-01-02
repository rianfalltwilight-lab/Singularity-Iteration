// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.HashMap;
import java.util.Map;

/** Draws a building out of blocks. All places are whole blocks and both ends belong to the box. What is drawn later replaces what was there. */
public final class Pen {
    record Cell(int x, int y, int z, Kind kind, int form, Stage stage) { }
    final Map<Long, Cell> cells = new HashMap<>(); private Stage stage = Stage.FRAME; private int quarter, dx, dy, dz;
    public Pen stage(Stage s) { stage = s; return this; }
    /** Draws the same thing turned by quarters around the middle block, from north to east. */
    public Pen turn(int quarters, Runnable what) { int q = quarter, x = dx, y = dy, z = dz; quarter = quarters & 3; dx = dy = dz = 0; what.run(); quarter = q; dx = x; dy = y; dz = z; return this; }
    public Pen four(Runnable what) { for (int i = 0; i < 4; i++) turn(i, what); return this; }
    public Pen move(int x, int y, int z, Runnable what) { int a = dx, b = dy, c = dz; dx += x; dy += y; dz += z; what.run(); dx = a; dy = b; dz = c; return this; }

    private static final int[] RIGHT = {0, 1, 5, 4, 2, 3};
    /** A face after quarter turns. */
    public static int turned(int face, int quarters) { for (int i = 0; i < (quarters & 3); i++) face = RIGHT[face]; return face; }
    public Pen set(Kind k, int form, int x, int y, int z) {
        x += dx; y += dy; z += dz; for (int i = 0; i < quarter; i++) { int t = x; x = -z; z = t; }
        form = switch (k.form) { case TILE -> Kind.tile(x, y, z); case AXIS -> form == 0 || (quarter & 1) == 0 ? form : 3 - form; case SIDE, ANY -> turned(form, quarter); case STEP -> turned(form & 7, quarter) | form & 8; default -> form; };
        cells.put(Cells.key(x, y, z), new Cell(x, y, z, k, form, stage)); return this;
    }
    /** For a kind with an axis: along the longest side; for one that looks somewhere: north. */
    public Pen box(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) {
        int x = Math.abs(x1 - x0), y = Math.abs(y1 - y0), z = Math.abs(z1 - z0); return box(k, k.form == Kind.Form.AXIS ? y >= x && y >= z ? 0 : x >= z ? 1 : 2 : k.form == Kind.Form.SIDE || k.form == Kind.Form.STEP || k.form == Kind.Form.ANY ? 2 : 0, x0, y0, z0, x1, y1, z1);
    }
    public Pen box(Kind k, int form, int x0, int y0, int z0, int x1, int y1, int z1) { for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) set(k, form, x, y, z); return this; }
    /** The four walls of a box. */
    public Pen walls(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { return box(k, x0, y0, z0, x1, y1, z0).box(k, x0, y0, z1, x1, y1, z1).box(k, x0, y0, z0, x0, y1, z1).box(k, x1, y0, z0, x1, y1, z1); }
    /** The same with a kind that looks outwards. */
    public Pen faces(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { return box(k, 2, x0, y0, z0, x1, y1, z0).box(k, 3, x0, y0, z1, x1, y1, z1).box(k, 4, x0, y0, z0, x0, y1, z1).box(k, 5, x1, y0, z0, x1, y1, z1); }
    /** One ring of a kind with an axis, lying flat: a square coil. */
    public Pen ring(Kind k, int x0, int y, int z0, int x1, int z1) { return box(k, 1, x0, y, z0, x1, y, z0).box(k, 1, x0, y, z1, x1, y, z1).box(k, 2, x0, y, z0 + 1, x0, y, z1 - 1).box(k, 2, x1, y, z0 + 1, x1, y, z1 - 1); }
    /** The twelve edges of a box. */
    public Pen frame(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { ring(k, x0, y0, z0, x1, z1); ring(k, x0, y1, z0, x1, z1); return box(k, 0, x0, y0, z0, x0, y1, z0).box(k, 0, x1, y0, z0, x1, y1, z0).box(k, 0, x0, y0, z1, x0, y1, z1).box(k, 0, x1, y0, z1, x1, y1, z1); }
    public Pen posts(Kind k, int x0, int y0, int z0, int x1, int y1, int z1) { return box(k, 0, x0, y0, z0, x0, y1, z0).box(k, 0, x1, y0, z0, x1, y1, z0).box(k, 0, x0, y0, z1, x0, y1, z1).box(k, 0, x1, y0, z1, x1, y1, z1); }
    public Pen clear(int x0, int y0, int z0, int x1, int y1, int z1) { for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int a = x + dx, b = y + dy, c = z + dz; for (int i = 0; i < quarter; i++) { int t = a; a = -c; c = t; } cells.remove(Cells.key(a, b, c)); } return this; }
    /** A railing on the blocks of a flat ring, at their outer side. */
    public Pen rails(int x0, int y, int z0, int x1, int z1) { return box(Kind.RAIL, 4, x0, y, z0 + 1, x0, y, z1 - 1).box(Kind.RAIL, 5, x1, y, z0 + 1, x1, y, z1 - 1).box(Kind.RAIL, 2, x0, y, z0, x1, y, z0).box(Kind.RAIL, 3, x0, y, z1, x1, y, z1); }
}
