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
 * The axis runs along z and the front looks north.
 */
public final class Rotor {
    /** Seconds: hull forward, hull aside, arms out, corners round, blades apart, locked. */
    public static final double OPEN = 11.5;
    private static final int LAYERS = 4; private static final double STEP = 45.0 / LAYERS;
    private final String id; private final int cx, cy, z0, depth; private final boolean cover;
    public Rotor(String id, int cx, int cy, int z0, int depth, boolean cover) { this.id = id; this.cx = cx; this.cy = cy; this.z0 = z0; this.depth = depth; this.cover = cover; }

    /** The modules of the closed machine. */
    public void blocks(Pen p) { p.box(Kind.DRIVE, 2, cx - 1, cy - 1, z0, cx + 1, cy + 1, z0 + depth - 1); if (cover) { p.box(Kind.HULL, cx - 2, cy + 2, z0, cx + 2, cy + 2, z0).box(Kind.HULL, cx - 2, cy - 2, z0, cx + 2, cy - 2, z0).box(Kind.HULL, cx - 2, cy - 1, z0, cx - 2, cy + 1, z0).box(Kind.HULL, cx + 2, cy - 1, z0, cx + 2, cy + 1, z0); } }

    /** The parts, cut out of the blocks that have been drawn before. */
    public void parts(Drawing.Builder b, String zone) {
        var grid = b.sofar(); var skin = new Skin(grid); double ox = cx + 0.5, oy = cy + 0.5; b.opens(cx - 1, cy - 1, z0, cx + 1, cy + 1, z0 + depth - 1); var rest = new Matrix4f().translation((float) ox, (float) oy, z0);
        b.joint(id, null, zone, rest, c -> { });
        for (int l = 0; l < depth * LAYERS; l++) { int bz = z0 + l / LAYERS, k = l % LAYERS; double a = 16.0 * k / LAYERS, e = 16.0 * (k + 1) / LAYERS, z = (bz - z0) * 16 + a; boolean first = l == 0;
            b.joint(id + "/l" + l, id, zone, new Matrix4f(), c -> { c.skin("steel_dark").carve(skin, grid, cx, cy, bz, 0, 0, a, 16, 16, e, ox, oy, z0); c.skin("steel").sleeve(true); for (int i = 0; i < 8; i++) { double q = Math.PI / 4 * i; c.with(new Matrix4f().rotateZ((float) q), () -> c.px(6, -1, z + (first ? 2 : 0.7), 22, 1, z + 3.4)); } c.sleeve(false); });
            for (int i = 0; i < 8; i++) { int ax = Integer.signum((int) Math.round(Math.cos(Math.PI / 4 * i) * 2)), ay = Integer.signum((int) Math.round(Math.sin(Math.PI / 4 * i) * 2)); boolean light = (l & 1) == 0; b.joint(id + "/a" + l + "/" + i, id + "/l" + l, zone, new Matrix4f(), c -> { c.skin(first ? "steel" : light ? "silver" : "steel").carve(skin, grid, cx + ax, cy + ay, bz, 0, 0, a, 16, 16, e, ox, oy, z0); }); } }
        // the tips that come out last: magnets in copper with an amber edge
        for (int l = 0; l < depth * LAYERS; l++) for (int i = 0; i < 8; i++) { double z = l * 16.0 / LAYERS, z1 = z + (l == 0 ? 2 : 0.7); int q = i; boolean edge = l == 0; b.joint(id + "/m" + l + "/" + i, id + "/a" + l + "/" + i, zone, new Matrix4f(), c -> c.sleeve(true).with(tip(q), () -> c.skin("copper").px(-5, 2, z1, 5, 6.1, z + 3.4).skin(edge ? "amber" : "steel_dark").px(-5, 6.1, z1, 5, 6.9, z + 3.4))); }
        if (cover) { b.opens(cx - 2, cy + 2, z0, cx + 2, cy + 2, z0).opens(cx - 2, cy - 2, z0, cx + 2, cy - 2, z0).opens(cx - 2, cy - 1, z0, cx - 2, cy + 1, z0).opens(cx + 2, cy - 1, z0, cx + 2, cy + 1, z0);
            for (int s = 0; s < 4; s++) { int side = s; b.joint(id + "/rail" + s, null, zone, rest, c -> c.skin("steel").sleeve(true).with(new Matrix4f().rotateZ((float) (-Math.PI / 2 * side)), () -> { for (int u : new int[]{-28, 12}) c.px(u - 2, 46, 2.8, u + 2, 50, 15.5); }));
                b.joint(id + "/beam" + s, null, zone, rest, c -> { c.skin("silver"); for (int u = -2; u < 2; u++) { int[] p = around(u, 2, side); c.carve(skin, grid, cx + p[0], cy + p[1], z0, ox, oy, z0); } });
                b.joint(id + "/pin" + s, id + "/beam" + s, zone, new Matrix4f(), c -> c.skin("steel", "amber").sleeve(true).with(new Matrix4f().rotateZ((float) (-Math.PI / 2 * side)), () -> { for (int u : new int[]{-28, 12}) c.px(u - 1.5, 34, 1, u + 1.5, 37, 14); })); } }
    }
    private static Matrix4f tip(int i) { double q = Math.PI / 4 * i, r = (i & 1) == 0 ? 1 : Math.sqrt(2); return new Matrix4f().translation((float) (Math.cos(q) * r), (float) (Math.sin(q) * r), 0).rotateZ((i & 1) == 0 ? (float) (q - Math.PI / 2) : (float) (Math.PI / 2 * ((i - 1) / 2 - 1) + 0)); }
    private static int[] around(int x, int y, int quarters) { for (int i = 0; i < quarters; i++) { int t = x; x = y; y = -t; } return new int[]{x, y}; }

    /** When each part moves. {@code from}: the second at which this machine begins. */
    public void rig(Rig r, double from) {
        double t = from, h = cover ? 3.9 : 0.4; if (cover) for (int s = 0; s < 4; s++) { double q = t + 0.3 * s; int[] out = around(0, 1, s); r.slide(id + "/rail" + s, q, q + 1.5, Way.HEAVY, 0, 0, -16); r.slide(id + "/beam" + s, q, q + 1.5, Way.HEAVY, 0, 0, -16).slide(id + "/beam" + s, q + 1.6, q + 3, Way.HEAVY, out[0] * 16, out[1] * 16, 0); r.slide(id + "/pin" + s, q + 3, q + 3.25, Way.SNAP, 0, 0, -2); }
        int n = depth * LAYERS; for (int l = 0; l < n; l++) { double w = 0.10 * l; for (int i = 0; i < 8; i++) { double q = Math.PI / 4 * i; boolean edge = (i & 1) == 0; double a = t + h + w + (edge ? 0 : 1.0), d = edge ? 12 : 28 - 16 * Math.sqrt(2); var j = id + "/a" + l + "/" + i;
                r.slide(j, a, a + 1.5, Way.HEAVY, Math.cos(q) * d, Math.sin(q) * d, 0); if (!edge) r.turn(j, a + 0.35, a + 1.6, Way.HEAVY, 45, 0, 0, 1, Math.signum(Math.cos(q)) * 16, Math.signum(Math.sin(q)) * 16, 0);
                double m = t + OPEN - 0.9 + 0.3 * l / n + 0.02 * i; double[] o = (edge ? new double[]{Math.cos(q), Math.sin(q)} : new double[]{Math.cos(q - Math.PI / 4), Math.sin(q - Math.PI / 4)}); r.slide(id + "/m" + l + "/" + i, m, m + 0.3, Way.SNAP, o[0] * 2.2, o[1] * 2.2, 0); }
            if (l > 0) r.turn(id + "/l" + l, t + h + 3.6 + 0.06 * l, t + h + 5.6 + 0.06 * l, Way.HEAVY, STEP * l, 0, 0, 1, 0, 0, 0); }
    }
    /** The angle of the running rotor, radians. */
    public void spin(Pose p, double angle) { p.more(id).rotateZ((float) angle); }
    public String id() { return id; }
}
