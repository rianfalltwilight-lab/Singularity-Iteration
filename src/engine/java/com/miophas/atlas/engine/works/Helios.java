// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * HELIOS. A bowl of golden terraces, four pylons that lean over it, two slim rings that leave the star free between them, and a crown above.
 * From each pylon three emitters come forward on their rods, from the middle of the bowl a needle rises in three lengths, and the
 * shutters of the rings open. Round the foot stand four turbine halls and, in the foot of each pylon, a flywheel.
 * Everything is measured from the star: its middle is {@value #MIDDLE} blocks up, and at full load it is {@value #RADIUS} blocks wide each way.
 */
public final class Helios extends Base {
    public static final int MIDDLE = 50; public static final float RADIUS = 17;
    private static final int[] LEVEL = {32, 50, 68}; private static final int FACE = 34, LONG = 11, REACH = 9, TUBE = 11;
    private static final Rotor[] WHEEL = new Rotor[4], FRONT = new Rotor[4], BACK = new Rotor[4];
    static { for (int q = 0; q < 4; q++) { int[] w = turn(0, -54, q), f = turn(19, -66, q), g = turn(19, -57, q); int side = Kind.turned(2, q); WHEEL[q] = new Rotor("wheel" + q, w[0], 6, w[1], side, 2, true); FRONT[q] = new Rotor("front" + q, f[0], 5, f[1], side, 3, true); BACK[q] = new Rotor("back" + q, g[0], 5, g[1], side, 4, false); } }
    private static int[] turn(int x, int z, int quarters) { for (int i = 0; i < quarters; i++) { int t = x; x = -z; z = t; } return new int[]{x, z}; }
    @Override public String id() { return "helios"; }
    @Override public Plant plant(int l) { return new StarPlant(); }
    @Override protected void unfold(int l, Rig r) {
        for (int q = 0; q < 4; q++) { WHEEL[q].rig(r, 0.3 + 0.4 * q); FRONT[q].rig(r, 1 + 0.4 * q); BACK[q].rig(r, 1.6 + 0.4 * q); }
    }

    /** The height of the bowl at a distance from the middle. */
    private static int bowl(double r) { return (int) Math.floor(9 + 17 * (r / 34.5) * (r / 34.5)); }
    /** The ground plan of the bowl in squares of four blocks. */
    private static boolean inside(int x, int z) { int a = (Math.abs(x) + 2) / 4, b = (Math.abs(z) + 2) / 4; double u = Math.max(0, 4 * a - 2), v = Math.max(0, 4 * b - 2); return Math.sqrt(u * u + v * v) < 35.4; }
    private static boolean pylon(int x, int z) { return Math.min(Math.abs(x), Math.abs(z)) <= 4; }

    @Override protected Drawing make(int l) {
        var b = Drawing.builder();
        b.zone("core", p -> {
            p.stage(Stage.GROUND).ring(BASE, Pen::eight, 0, 60, 0, 0);
            // the bowl: terraces that look at the star, a band of silver every eighth block, ribs along eight lines
            for (int z = -35; z <= 35; z++) for (int x = -35; x <= 35; x++) { double r = Pen.round(x, z); if (r >= 34.5 || Math.max(Math.abs(x), Math.abs(z)) <= 3) continue; int y = bowl(r); boolean rib = x == 0 || z == 0 || Math.abs(x) == Math.abs(z), band = r % 9 < 1; p.stage(Stage.SHELL).set(rib ? FRAME : band ? HULL : CAPTURE, x, y, z); p.set(rib ? FRAME : HULL, x, y - 1, z); }
            // the wall round it goes in steps of four blocks, so that every step is one large plate
            for (int z = -38; z <= 38; z++) for (int x = -38; x <= 38; x++) { if (!inside(x, z) || Pen.round(x, z) < 34.5) continue; int open = (inside(x + 1, z) ? 0 : 1) + (inside(x - 1, z) ? 0 : 1) + (inside(x, z + 1) ? 0 : 1) + (inside(x, z - 1) ? 0 : 1); boolean nook = open == 0 && !(inside(x + 1, z + 1) && inside(x - 1, z + 1) && inside(x + 1, z - 1) && inside(x - 1, z - 1));
                if (open > 0 || nook) for (int y = 1; y <= 25; y++) { boolean post = open == 2 || y == 14; p.stage(post ? Stage.FRAME : Stage.SHELL).set(post ? FRAME : nook ? HULL : y == 2 ? LAMP : y > 15 && y < 24 ? RADIATOR : HULL, !post && !nook && y > 15 && y < 24 ? 2 : 0, x, y, z); }
                p.stage(Stage.SHELL).set(open == 2 ? FRAME : HULL, 0, x, 26, z).set(Pen.round(x, z) < 35.6 ? LAMP : open > 0 ? FRAME : HULL, 0, x, 27, z); }
            // the pit of the needle: three tubes, one in the other
            p.stage(Stage.FRAME).walls(FRAME, -3, 1, -3, 3, 10, 3); p.stage(Stage.MACHINE).walls(HULL, -2, 1, -2, 2, TUBE, 2).walls(COIL, -1, 1, -1, 1, TUBE, 1).box(EMITTER, 1, 0, 1, 0, 0, TUBE, 0);
            // the control house on four legs beside the bowl; it looks at the star over the rim
            p.stage(Stage.FRAME).posts(FRAME, 30, 1, 30, 38, 27, 38).stage(Stage.SHELL).walls(HULL, 30, 28, 30, 38, 33, 38).box(HULL, 30, 27, 30, 38, 27, 38).box(HULL, 30, 34, 30, 38, 34, 38).stage(Stage.FRAME).frame(FRAME, 30, 27, 30, 38, 34, 38).walls(FRAME, 30, 14, 30, 38, 14, 38); p.stage(Stage.FITTINGS).box(WINDOW, 31, 29, 30, 37, 32, 30).box(WINDOW, 30, 29, 31, 30, 32, 37).box(WINDOW, 38, 29, 32, 38, 31, 36).box(WINDOW, 32, 29, 38, 36, 31, 38).box(LAMP, 32, 34, 34, 36, 34, 34).box(CONTROL, 5, 31, 28, 34, 31, 28, 34).set(CONTROL, 3, 38, 3, 38);
            p.stage(Stage.FITTINGS).four(() -> { for (int i = 0; i < 3; i++) p.set(POWER, 2, 10 + 3 * i, 2, -37); });
        });
        b.zone("arms", false, java.util.List.of("core"), p -> p.four(() -> pylon(p)));
        b.zone("arms", false, java.util.List.of("core"), p -> { ring(p); crown(p); });
        for (int q = 0; q < 4; q++) { int k = q; b.zone("hall/" + q, true, java.util.List.of("core"), p -> p.turn(k, () -> hall(p))); }
        for (int q = 0; q < 4; q++) { int k = q; WHEEL[q].blocks(pen(b, "arms")); FRONT[q].blocks(pen(b, "hall/" + k)); BACK[q].blocks(pen(b, "hall/" + k)); b.zone("hall/" + k, p -> p.turn(k, () -> Kit.axle(p, 19, 5, -63, -58))); }
        parts(b); b.spot("star", "core", 0.5, MIDDLE + 0.5, 0.5, RADIUS + 1, 0, 0).spot("core", "core", 38.5, 3.5, 38.5, 0, 0, 1); for (int q = 0; q < 4; q++) for (int i = 0; i < 3; i++) { int[] w = turn(10 + 3 * i, -37, q); int[] o = Kind.OUT[Kind.turned(2, q)]; b.spot("port", "core", w[0] + 0.5, 2.5, w[1] + 0.5, o[0], o[1], o[2]); }
        b.room(-60, 0, -60, 60, 92, 60); return b.build();
    }
    private static Pen pen(Drawing.Builder b, String zone) { Pen[] out = new Pen[1]; b.zone(zone, p -> out[0] = p); return out[0]; }

    /** The northern pylon: a broad foot with its flywheel, a shaft that carries the emitters, and a head that leans in over the star. */
    private static void pylon(Pen p) {
        p.stage(Stage.SHELL).walls(HULL, -6, 1, -54, 6, 26, -40).box(HULL, -6, 27, -54, 6, 27, -40); p.stage(Stage.FRAME).posts(FRAME, -6, 1, -54, 6, 27, -40).walls(FRAME, -6, 14, -54, 6, 14, -40).walls(FRAME, -6, 27, -54, 6, 27, -40).box(FRAME, -3, 3, -54, 3, 9, -54).stage(Stage.SHELL).box(HULL, -3, 3, -52, 3, 9, -52).box(FRAME, -4, 2, -53, 4, 10, -53).clear(-1, 5, -54, 1, 7, -53).clear(-2, 4, -54, 2, 8, -54).clear(-2, 4, -53, 2, 8, -53); for (int s = -1; s < 2; s += 2) p.box(RADIATOR, 2, 6 * s, 16, -50, 6 * s, 25, -44); p.box(LAMP, -3, 11, -54, 3, 11, -54).box(RADIATOR, 2, -4, 16, -54, 4, 25, -54);
        // the shaft
        int back = -FACE - LONG; p.stage(Stage.SHELL).walls(HULL, -4, 28, back, 4, 76, -FACE).stage(Stage.FRAME).posts(FRAME, -4, 28, back, 4, 76, -FACE); for (int y : new int[]{41, 59, 76}) p.box(FRAME, -4, y, back, 4, y, -FACE); p.stage(Stage.SHELL).box(LAMP, -4, 37, back + 2, -4, 37, -FACE - 2).box(LAMP, 4, 37, back + 2, 4, 37, -FACE - 2);
        for (int s = -1; s < 2; s += 2) { p.stage(Stage.LINES).box(COIL, 2, 4 * s, 43, back + 3, 4 * s, 57, back + 5); p.stage(Stage.SHELL).box(RADIATOR, 2, 4 * s, 61, back + 3, 4 * s, 74, -FACE - 3); }
        for (int y : LEVEL) { p.stage(Stage.FRAME).box(FRAME, -3, y - 3, -FACE, 3, y + 3, -FACE); p.stage(Stage.MACHINE).box(HULL, -2, y - 2, back + 1, 2, y + 2, -FACE).box(COIL, 1, -2, y - 2, -FACE - 3, 2, y + 2, -FACE - 3).box(COIL, 1, -2, y - 2, -FACE - 6, 2, y + 2, -FACE - 6).box(FRAME, -2, y - 2, -FACE, 2, y + 2, -FACE).box(EMITTER, 3, -1, y - 1, -FACE, 1, y + 1, -FACE); }
        // the head leans in, step by step
        p.stage(Stage.SHELL).walls(HULL, -4, 77, -41, 4, 83, -30).box(HULL, -4, 77, -33, 4, 77, -30).box(HULL, -4, 83, -41, 4, 83, -30).stage(Stage.FRAME).frame(FRAME, -4, 77, -41, 4, 83, -30).stage(Stage.SHELL).walls(HULL, -4, 84, -36, 4, 90, -24).box(HULL, -4, 84, -29, 4, 84, -24).box(HULL, -4, 90, -36, 4, 90, -24).stage(Stage.FRAME).frame(FRAME, -4, 84, -36, 4, 90, -24).stage(Stage.FITTINGS).box(LAMP, -2, 80, -41, 2, 80, -41).box(LAMP, -2, 87, -36, 2, 87, -36);
    }
    /** Two slim rings that touch the star's height from below and above and leave it free between them: copper behind shutters, closed in silver. */
    private static final int[] RING = {LEVEL[0], LEVEL[2]};
    private static void ring(Pen p) {
        for (int mid : RING) { for (int z = -40; z <= 40; z++) for (int x = -40; x <= 40; x++) { double r = Pen.round(x, z); if (r < 34 || r >= 38.2 || pylon(x, z)) continue; boolean in = r < 35.1, out = r >= 37; double a = Math.toDegrees(Math.atan2(z, x)) + 360, k = a % 15; boolean rib = k < 2.2 || k > 12.8;
            for (int y = mid - 1; y <= mid + 1; y++) { boolean lid = y != mid; if (!lid && !in && !out) continue; Kind q = rib || lid && (in || out) ? FRAME : in ? COIL : out ? LAMP : HULL; p.stage(q == FRAME ? Stage.FRAME : q == COIL ? Stage.LINES : Stage.SHELL).set(q, 0, x, y, z); } }
        for (int z = -36; z <= 36; z++) for (int x = -36; x <= 36; x++) { double r = Pen.round(x, z); if (r >= 32.9 && r < 34 && !pylon(x, z)) p.stage(Stage.FITTINGS).box(HULL, x, mid - 1, z, x, mid + 1, z); } }
    }
    private static void crown(Pen p) { for (int z = -28; z <= 28; z++) for (int x = -28; x <= 28; x++) { double r = Pen.round(x, z); if (r < 20.5 || r >= 25 || pylon(x, z) && Math.max(Math.abs(x), Math.abs(z)) >= 24) continue; boolean edge = r < 21.6 || r >= 23.9; for (int y = 85; y <= 89; y++) if (edge || y == 85 || y == 89) p.stage(edge && y != 87 ? Stage.FRAME : Stage.SHELL).set(y == 85 && !edge ? CAPTURE : y == 87 && edge ? r < 22 ? COIL : LAMP : edge ? FRAME : HULL, 0, x, y, z); } }
    private static void hall(Pen p) {
        p.stage(Stage.GROUND).box(BASE, 12, 0, -69, 26, 0, -40); Kit.casing(p, 19, 5, -66, -48, z -> z == -66 || z == -61 || z == -53 || z == -48 ? FRAME : z == -65 || z == -51 || z == -50 ? COIL : WINDOW); p.box(HULL, 16, 1, -66, 22, 1, -48).stage(Stage.FRAME).box(FRAME, 18, 4, -52, 20, 6, -50).stage(Stage.LINES).box(HULL, 17, 3, -49, 21, 7, -48).box(HULL, 18, 5, -47, 20, 7, -40).box(HULL, 13, 1, -60, 13, 4, -52).box(FRAME, 13, 1, -60, 13, 4, -60).box(FRAME, 13, 1, -52, 13, 4, -52).stage(Stage.FITTINGS).set(CONTROL, 4, 13, 3, -58).box(RADIATOR, 2, 13, 2, -56, 13, 3, -54);
    }

    private static void parts(Drawing.Builder b) {
        var g = b.sofar(); var skin = new Skin(g); for (int q = 0; q < 4; q++) { WHEEL[q].parts(b, "arms"); FRONT[q].parts(b, "hall/" + q); BACK[q].parts(b, "hall/" + q); int[] s0 = turn(19, -63, q), s1 = turn(19, -58, q); int x0 = Math.min(s0[0], s1[0]), x1 = Math.max(s0[0], s1[0]), z0 = Math.min(s0[1], s1[1]), z1 = Math.max(s0[1], s1[1]); b.opens(x0, 5, z0, x1, 5, z1).joint("axle" + q, null, "hall/" + q, new Matrix4f().translation(s0[0] + 0.5f, 5.5f, s0[1] + 0.5f), c -> c.skin("steel_dark").blocks(skin, g, x0, 5, z0, x1, 5, z1, s0[0] + 0.5, 5.5, s0[1] + 0.5)); }
        // the emitters: each slides on four rods that stay behind in the pylon, and sends its light when it is in step
        for (int q = 0; q < 4; q++) for (int i = 0; i < 3; i++) { int y = LEVEL[i]; int[] a = turn(-2, -FACE - LONG + 1, q), e = turn(2, -FACE, q); int x0 = Math.min(a[0], e[0]), x1 = Math.max(a[0], e[0]), z0 = Math.min(a[1], e[1]), z1 = Math.max(a[1], e[1]); var turn = new Matrix4f().rotateY((float) (-Math.PI / 2 * q)); b.opens(x0, y - 2, z0, x1, y + 2, z1); var at = new Matrix4f().translation(0.5f, y + 0.5f, 0.5f);
            b.joint("rods" + q + "/" + i, null, "arms", at, c -> c.skin("steel").sleeve(true).with(turn, () -> { for (int s = -1; s < 2; s += 2) for (int t = -1; t < 2; t += 2) c.px(s * 26 - 4, t * 26 - 4, -16 * (FACE + LONG) + 24, s * 26 + 4, t * 26 + 4, -16 * (FACE + 1)); }));
            b.joint("arm" + q + "/" + i, null, "arms", at, c -> c.skin("silver").blocks(skin, g, x0, y - 2, z0, x1, y + 2, z1, 0.5, y + 0.5, 0.5));
            int dy = MIDDLE - y; b.joint("beam" + q + "/" + i, null, "arms", at, c -> c.light(4).with(new Matrix4f(turn).translate(0, 0, -(FACE - REACH) + 0.4f).rotateX((float) -Math.atan2(dy, FACE - REACH)), () -> c.px(-7, -7, 0, 7, 7, 160).px(-20, -2, 0, -16, 2, 150).px(16, -2, 0, 20, 2, 150))); }
        // the needle in three lengths
        b.opens(-2, 1, -2, 2, TUBE, 2); b.joint("tube", null, "core", new Matrix4f(), c -> { c.skin("silver"); c.blocks(skin, g, -2, 1, -2, 2, TUBE, -2, 0, 0, 0).blocks(skin, g, -2, 1, 2, 2, TUBE, 2, 0, 0, 0).blocks(skin, g, -2, 1, -1, -2, TUBE, 1, 0, 0, 0).blocks(skin, g, 2, 1, -1, 2, TUBE, 1, 0, 0, 0); });
        b.joint("tube2", "tube", "core", new Matrix4f(), c -> c.blocks(skin, g, -1, 1, -1, 1, TUBE, -1, 0, 0, 0).blocks(skin, g, -1, 1, 1, 1, TUBE, 1, 0, 0, 0).blocks(skin, g, -1, 1, 0, -1, TUBE, 0, 0, 0, 0).blocks(skin, g, 1, 1, 0, 1, TUBE, 0, 0, 0, 0)); b.joint("needle", "tube2", "core", new Matrix4f(), c -> c.blocks(skin, g, 0, 1, 0, 0, TUBE, 0, 0, 0, 0)); b.joint("jet", "needle", "core", new Matrix4f().translation(0.5f, TUBE + 1, 0.5f), c -> c.light(5).px(-3, 0, -3, 3, 16, 3));
        // the shutters of the ring, sixteen and more that follow one another
        var sets = new java.util.TreeMap<Integer, java.util.List<int[]>>(); for (int z = -36; z <= 36; z++) for (int x = -36; x <= 36; x++) { double r = Pen.round(x, z); if (r >= 32.9 && r < 34 && !pylon(x, z)) { double a = Math.toDegrees(Math.atan2(z, x)) + 360; sets.computeIfAbsent((int) ((a + 7.5) % 360 / 15), k -> new java.util.ArrayList<>()).add(new int[]{x, z}); } }
        for (int u = 0; u < 2; u++) { int mid = RING[u]; String name = "shutter" + u + "/"; sets.forEach((k, list) -> { for (var c : list) b.opens(c[0], mid - 1, c[1], c[0], mid + 1, c[1]); b.joint(name + k, null, "arms", new Matrix4f(), c -> { for (var q : list) c.blocks(skin, g, q[0], mid - 1, q[1], q[0], mid + 1, q[1], 0, 0, 0); }); }); }
    }

    @Override protected void run(int l, View v, Pose p) {
        float[] o = v.value; double[] a = v.angle; for (int q = 0; q < 4; q++) { WHEEL[q].spin(p, a[9]); int h = 25 + q; FRONT[q].spin(p, a[h]); BACK[q].spin(p, a[h]); int[] w = Kind.OUT[Kind.turned(2, q)]; p.more("axle" + q).rotate((float) a[h], w[0], w[1], w[2]); }
        // opposite emitters belong together: north and south, east and west, each at three heights
        for (int q = 0; q < 4; q++) for (int i = 0; i < 3; i++) { int pair = (q & 1) * 3 + i; float in = o[13 + pair] * REACH; int[] w = Kind.OUT[Kind.turned(2, q)]; p.more("arm" + q + "/" + i).translate(-w[0] * in, 0, -w[2] * in); float held = o[19 + pair]; p.more("beam" + q + "/" + i).scale(held > 0.02f ? 1 : 0.0001f); }
        float n = o[12]; p.more("tube").translate(0, n * 10, 0); p.more("tube2").translate(0, n * 10, 0); p.more("needle").translate(0, n * 10, 0); float feed = o[0] == 5 || o[0] == 6 || o[0] == 7 ? 1 : 0; p.more("jet").scale(feed > 0 ? 1 : 0.0001f, feed > 0 ? Math.max(0.1f, MIDDLE + 0.5f - TUBE - 1 - 30 * n - o[3] * RADIUS * 0.8f) : 0.0001f, feed > 0 ? 1 : 0.0001f);
        for (var j : p.drawing().joints) if (j.id().startsWith("shutter")) { boolean high = j.id().charAt(7) == '1'; int k = Integer.parseInt(j.id().substring(9)); double s = Math.clamp(o[13] * 2.2 - (k % 6) * 0.2, 0, 1); p.more(j.index()).translate(0, (float) ((high ? 3 : -3) * Way.HEAVY.of(s)), 0); }
        p.glow(1, o[2]); p.glow(4, 0.9 * o[11] * (0.85 + 0.15 * Math.sin(v.clock * 23))); p.glow(5, 1.2);
    }
}
