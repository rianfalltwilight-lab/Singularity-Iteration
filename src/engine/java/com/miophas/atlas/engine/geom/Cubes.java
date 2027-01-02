// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import org.joml.Matrix4f;

/** Draws the parts that move: cuboids and nothing else, in blocks, on a grid of sixteenths. A face longer than a block is cut at every block, so that its picture is as large as on the blocks around it. */
public final class Cubes {
    public final Quads quads = new Quads(); private Matrix4f turn; private Kind kind = Kind.HULL; private String skin; private int axis = -1; private boolean glows;
    public Cubes of(Kind k) { kind = k; skin = null; axis = -1; glows = false; return this; }
    /** Along which way the picture of a girder or a winding runs: 0 up, 1 east, 2 south. Without it: the longest side. */
    public Cubes along(int axis) { this.axis = axis; return this; }
    public Cubes skin(String name) { skin = name; glows = false; return this; }
    /** Shines by itself, as strong as the pose says. */
    public Cubes glow(String name) { skin = name; glows = true; return this; }
    public Cubes with(Matrix4f m, Runnable what) { var was = turn; turn = was == null ? m : new Matrix4f(was).mul(m); what.run(); turn = was; return this; }
    /** {@code n} times around the upright axis. */
    public Cubes around(int n, Runnable what) { for (int i = 0; i < n; i++) with(new Matrix4f().rotateY((float) (2 * Math.PI * i / n)), what); return this; }

    public Cubes box(double x0, double y0, double z0, double x1, double y1, double z1) {
        double[] lo = {Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1)}, hi = {Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1)}; int ax = axis; if (ax < 0) { double x = hi[0] - lo[0], y = hi[1] - lo[1], z = hi[2] - lo[2]; ax = y >= x && y >= z ? 0 : x >= z ? 1 : 2; }
        for (int f = 0; f < 6; f++) { int n = f < 2 ? 1 : f < 4 ? 2 : 0, a = n == 0 ? 2 : 0, b = n == 1 ? 2 : 1; double w = (f & 1) == 0 ? lo[n] : hi[n]; int cell = (int) Math.floor((f & 1) == 0 ? w + 1e-6 : w - 1e-6);
            for (int i = (int) Math.floor(lo[a] + 1e-6); i < hi[a] - 1e-6; i++) for (int j = (int) Math.floor(lo[b] + 1e-6); j < hi[b] - 1e-6; j++) {
                int[] c = new int[3]; c[n] = cell; c[a] = i; c[b] = j; float[] q = new float[6]; for (int k = 0; k < 3; k++) { q[k] = (float) Math.max(0, lo[k] - c[k]); q[k + 3] = (float) Math.min(1, hi[k] - c[k]); } q[n] = q[n + 3] = (float) (w - cell);
                int form = switch (kind.form) { case TILE -> Kind.tile(c[0], c[1], c[2]); case AXIS -> ax; case SIDE, ANY -> 2; default -> 0; }; quads.face(q, f, c[0], c[1], c[2], skin != null ? skin : kind.skin(form, f), glows, turn); } }
        return this;
    }
    /** A box around the middle {@code x y z}. */
    public Cubes mid(double x, double y, double z, double wx, double wy, double wz) { return box(x - wx / 2, y - wy / 2, z - wz / 2, x + wx / 2, y + wy / 2, z + wz / 2); }
}
