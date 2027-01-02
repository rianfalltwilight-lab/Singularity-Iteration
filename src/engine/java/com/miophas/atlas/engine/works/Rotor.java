// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import org.joml.Matrix4f;

/**
 * The machine that hides in a stack of drives, three by three and as deep as one likes. Nothing is added and nothing vanishes:
 * <ol><li>the hull around the front slides out on rails, in four beams like the blades of a pinwheel, and locks on the frame;</li>
 * <li>the eight outer drives of each layer move away from the middle one on their spokes, the corners turn, and the square is a ring;</li>
 * <li>each block comes apart in four slabs, and every slab goes on by a small angle: the ring becomes a screw of blades;</li>
 * <li>the pins go in, and the whole thing turns as one rotor.</li></ol>
 * It may look to any of the six sides. In its own frame x runs to the right and y up as one sees it from outside, and z towards the viewer.
 */
public final class Rotor {
    /** Seconds until everything is locked. */
    public static final double OPEN = 11.5;
    private static final int LAYERS = 4; private static final double STEP = 45.0 / LAYERS;
    private final String id; private final int x, y, z, side, depth; private final boolean cover; private final int[] rx, ry, rz; private final Matrix4f turn;
    /** {@code x y z}: the middle block of the front. {@code cover}: a ring of hull around the front opens first. */
    public Rotor(String id, int x, int y, int z, int side, int depth, boolean cover) {
        this.id = id; this.x = x; this.y = y; this.z = z; this.side = side; this.depth = depth; this.cover = cover; rx = Kind.RIGHT[side]; ry = new int[]{-Kind.DOWN[side][0], -Kind.DOWN[side][1], -Kind.DOWN[side][2]}; rz = Kind.OUT[side]; turn = new Matrix4f(rx[0], rx[1], rx[2], 0, ry[0], ry[1], ry[2], 0, rz[0], rz[1], rz[2], 0, 0, 0, 0, 1);
    }
    public String id() { return id; }
    /** A block: to the right, up, and into the depth. */
    private int[] at(int a, int b, int c) { return new int[]{x + a * rx[0] + b * ry[0] - c * rz[0], y + a * rx[1] + b * ry[1] - c * rz[1], z + a * rx[2] + b * ry[2] - c * rz[2]}; }
    private double[] way(double a, double b, double c) { return new double[]{a * rx[0] + b * ry[0] + c * rz[0], a * rx[1] + b * ry[1] + c * rz[1], a * rx[2] + b * ry[2] + c * rz[2]}; }
    private static boolean ring(int a, int b, int r) { return Math.max(Math.abs(a), Math.abs(b)) == r; }

    /** The modules of the closed machine. */
    public void blocks(Pen p) { for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { if (ring(a, b, 2)) { if (cover) { var q = at(a, b, 0); p.set(Kind.HULL, 0, q[0], q[1], q[2]); } } else for (int c = 0; c < depth; c++) { var q = at(a, b, c); p.set(Kind.DRIVE, side, q[0], q[1], q[2]); } } }

    /** The parts, cut out of the blocks that have been drawn before. */
    public void parts(Drawing.Builder b, String zone) { parts(b, zone, null); }
    /** The same on a carriage: a part that is drawn in the frame of the building. */
    public void parts(Drawing.Builder b, String zone, String parent) {
        var grid = b.sofar(); var skin = new Skin(grid); double ox = x + 0.5 + rz[0] * 0.5, oy = y + 0.5 + rz[1] * 0.5, oz = z + 0.5 + rz[2] * 0.5; var rest = new Matrix4f().translation((float) ox, (float) oy, (float) oz);
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) for (int c = 0; c < depth; c++) if (!ring(i, j, 2) || cover && c == 0) { var q = at(i, j, c); b.opens(q[0], q[1], q[2], q[0], q[1], q[2]); }
        b.joint(id, parent, zone, rest, c -> { });
        for (int l = 0; l < depth * LAYERS; l++) { int layer = l; double a = 16.0 * (l % LAYERS) / LAYERS, e = a + 16.0 / LAYERS, z1 = l * 16.0 / LAYERS + (l == 0 ? 2 : 0.7), z2 = l * 16.0 / LAYERS + 2.9;
            b.joint(id + "/l" + l, id, zone, new Matrix4f(), c -> { slab(c.skin("steel_dark"), skin, grid, at(0, 0, layer / LAYERS), a, e, ox, oy, oz); c.skin("steel").sleeve(true).with(turn, () -> c.around(8, () -> c.px(6, -1, -z2, 22, 1, -z1))).sleeve(false); });
            for (int i = 0; i < 8; i++) { int ax = step(i, false), ay = step(i, true), q = i; b.joint(id + "/a" + l + "/" + i, id + "/l" + l, zone, new Matrix4f(), c -> slab(c.skin(layer != 0 && (layer & 1) == 0 ? "silver" : "steel"), skin, grid, at(ax, ay, layer / LAYERS), a, e, ox, oy, oz));
                // the tips that come out last: magnets in copper, the first row with an amber edge
                b.joint(id + "/m" + l + "/" + i, id + "/a" + l + "/" + i, zone, new Matrix4f(), c -> c.sleeve(true).with(new Matrix4f(turn).translate(ax, ay, 0).rotateZ((float) (Math.PI / 2 * (q / 2 - 1))), () -> c.skin("copper").px(-5, 2, -z2, 5, 6.1, -z1).skin(layer == 0 ? "amber" : "steel_dark").px(-5, 6.1, -z2, 5, 6.9, -z1))); } }
        if (cover) for (int s = 0; s < 4; s++) { int quarter = s; var q = new Matrix4f(turn).rotateZ((float) (-Math.PI / 2 * s)); b.joint(id + "/rail" + s, parent, zone, rest, c -> c.skin("steel").sleeve(true).with(q, () -> { for (int u : new int[]{-28, 12}) c.px(u - 2, 46, -15.5, u + 2, 50, -2.8); }));
            b.joint(id + "/beam" + s, parent, zone, rest, c -> { c.skin("silver"); for (int u = -2; u < 2; u++) { int[] k = around(u, 2, quarter), w = at(k[0], k[1], 0); c.carve(skin, grid, w[0], w[1], w[2], ox, oy, oz); } });
            b.joint(id + "/pin" + s, id + "/beam" + s, zone, new Matrix4f(), c -> c.skin("steel", "amber").sleeve(true).with(q, () -> { for (int u : new int[]{-28, 12}) c.px(u - 1.5, 34, -14, u + 1.5, 37, -1); })); }
    }
    /** A slice of a block between two depths. */
    private void slab(Cubes c, Skin skin, Grid grid, int[] w, double a, double e, double ox, double oy, double oz) { double[] lo = {0, 0, 0}, hi = {16, 16, 16}; for (int k = 0; k < 3; k++) if (rz[k] > 0) { lo[k] = 16 - e; hi[k] = 16 - a; } else if (rz[k] < 0) { lo[k] = a; hi[k] = e; } c.carve(skin, grid, w[0], w[1], w[2], lo[0], lo[1], lo[2], hi[0], hi[1], hi[2], ox, oy, oz); }
    private static int step(int i, boolean up) { double q = Math.PI / 4 * i; return (int) Math.signum(Math.round((up ? Math.sin(q) : Math.cos(q)) * 2)); }
    private static int[] around(int x, int y, int quarters) { for (int i = 0; i < quarters; i++) { int t = x; x = y; y = -t; } return new int[]{x, y}; }
    private void slide(Rig r, String j, double from, double to, Way how, double a, double b, double c) { var w = way(a, b, c); r.slide(j, from, to, how, w[0], w[1], w[2]); }

    /** When each part moves. {@code from}: the second at which this machine begins. */
    public void rig(Rig r, double from) {
        double t = from, h = cover ? 3.9 : 0.4; if (cover) for (int s = 0; s < 4; s++) { double q = t + 0.3 * s; int[] out = around(0, 1, s); slide(r, id + "/rail" + s, q, q + 1.5, Way.HEAVY, 0, 0, 16); slide(r, id + "/beam" + s, q, q + 1.5, Way.HEAVY, 0, 0, 16); slide(r, id + "/beam" + s, q + 1.6, q + 3, Way.HEAVY, out[0] * 16, out[1] * 16, 0); slide(r, id + "/pin" + s, q + 3, q + 3.25, Way.SNAP, 0, 0, 2); }
        int n = depth * LAYERS; for (int l = 0; l < n; l++) { double w = Math.min(0.10, 1.2 / n) * l; for (int i = 0; i < 8; i++) { double q = Math.PI / 4 * i; boolean edge = (i & 1) == 0; double a = t + h + w + (edge ? 0 : 1.0), d = edge ? 12 : 28 - 16 * Math.sqrt(2); var j = id + "/a" + l + "/" + i;
                slide(r, j, a, a + 1.5, Way.HEAVY, Math.cos(q) * d, Math.sin(q) * d, 0); if (!edge) { var p = way(step(i, false) * 16, step(i, true) * 16, 0); r.turn(j, a + 0.35, a + 1.6, Way.HEAVY, 45, rz[0], rz[1], rz[2], p[0], p[1], p[2]); }
                double m = t + OPEN - 0.9 + 0.3 * l / n + 0.02 * i, o = Math.PI / 2 * (i / 2); slide(r, id + "/m" + l + "/" + i, m, m + 0.3, Way.SNAP, Math.cos(o) * 2.2, Math.sin(o) * 2.2, 0); }
            if (l > 0) { double v = t + h + 3.6 + Math.min(0.06, 0.8 / n) * l; r.turn(id + "/l" + l, v, v + 2, Way.HEAVY, STEP * l, rz[0], rz[1], rz[2], 0, 0, 0); } }
    }
    /** The angle of the running rotor, radians. */
    public void spin(Pose p, double angle) { p.more(id).rotate((float) angle, rz[0], rz[1], rz[2]); }
}
