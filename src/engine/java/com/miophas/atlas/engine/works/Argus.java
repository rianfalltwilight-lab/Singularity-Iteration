// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * ARGUS, the switchyard. Transformers stand in a row under their hoods, and lines leave to both sides: a port, a post, a gap, a post, and copper in
 * the floor to the windings. On every post stands an arm of three blocks. While a line is off all arms stand upright and no copper touches any other; to
 * connect it, both arms of its gap swing down until their tips meet. So one sees from far away which lines are on.
 */
public final class Argus extends Base {
    /** Blocks between two lines, from the middle to the inner and the outer post, and how far a hood goes up. */
    private static final int PITCH = 6, IN = 7, OUT = 15, LIFT = 7;
    @Override public String id() { return "argus"; }
    @Override public java.util.List<String> layouts() { return java.util.List.of("4", "8", "12"); }
    public static int lines(int l) { return 4 * (l + 1); }
    @Override public Plant plant(int l) { return new SwitchPlant(lines(l)); }
    /** Line {@code i}: even ones to the north, odd ones to the south. */
    private static int x(int i) { return PITCH * (i >> 1); }
    private static int s(int i) { return (i & 1) == 0 ? -1 : 1; }
    @Override protected void unfold(int l, Rig r) { for (int u = 0; u <= l; u++) { double t = 0.3 + 0.5 * u; r.slide("hood" + u, t, t + 3.8, Way.HEAVY, 0, 16 * LIFT, 0); for (int k = 0; k < 4; k++) r.slide("bolt" + u + "/" + k, t + 3.8 + 0.06 * k, t + 4.05 + 0.06 * k, Way.SNAP, (k & 1) * 12 - 6, 0, 0); } }

    private static void line(Pen p, int x, int s) {
        int side = s < 0 ? 2 : 3; p.stage(Stage.FRAME).set(FRAME, x, 1, s * IN).set(FRAME, x, 1, s * OUT).stage(Stage.FITTINGS);
        for (int d : new int[]{IN, OUT}) p.box(RADIATOR, 2, x, 2, s * d, x, 4, s * d).set(COIL, 3, x, 5, s * d).box(HULL, x, 6, s * d, x, 7, s * d).set(COIL, 2, x, 8, s * d).box(RADIATOR, 2, x, 10, s * d, x, 11, s * d);
        // copper: from the port up to the outer arm; from the inner arm down into the floor and to the winding
        p.stage(Stage.LINES).box(COIL, 2, x, 2, s * (OUT + 1), x, 5, s * (OUT + 1)).set(POWER, side, x, 2, s * (OUT + 2)).set(HULL, x, 3, s * (OUT + 2)).box(FRAME, x, 1, s * (OUT + 1), x, 1, s * (OUT + 2)).box(COIL, 2, x, 1, s * (IN - 1), x, 5, s * (IN - 1)).box(COIL, 3, x, 0, s * 2, x, 0, s * (IN - 1)).box(COIL, 2, x, 1, s * 2, x, 3, s * 2);
    }
    @Override protected Drawing make(int l) {
        int n = lines(l), x1 = 12 * (l + 1) - 3; var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -4, 0, -OUT - 4, x1 + 1, 0, OUT + 4).box(BASE, -16, 0, -8, -5, 0, 7).stage(Stage.FITTINGS); for (int x = -3; x <= x1; x += PITCH) for (int s = -1; s < 2; s += 2) p.box(LAMP, x, 0, s * (IN + 1), x, 0, s * (OUT - 1));
            for (int u = 0; u <= l; u++) { int c = 12 * u + 3; // a transformer: an iron core with three legs, copper around each
                p.stage(Stage.GROUND).box(BASE, c - 5, 1, -1, c + 5, 1, 1).stage(Stage.MACHINE).box(FRAME, c - 5, 2, -1, c + 5, 2, 1).box(FRAME, c - 5, 8, -1, c + 5, 8, 1); for (int q = -4; q < 5; q += 4) for (int y = 3; y < 8; y++) p.walls(COIL, c + q - 1, y, -1, c + q + 1, y, 1).set(FRAME, c + q, y, 0);
                // its hood
                p.stage(Stage.SHELL).walls(HULL, c - 5, 1, -3, c + 5, 9, 3).clear(c - 5, 1, -2, c - 5, 8, 2).clear(c + 5, 1, -2, c + 5, 8, 2).box(FRAME, c - 5, 2, -1, c - 5, 2, 1).box(FRAME, c + 5, 2, -1, c + 5, 2, 1).box(FRAME, c - 5, 8, -1, c - 5, 8, 1).box(FRAME, c + 5, 8, -1, c + 5, 8, 1).box(HULL, c - 5, 9, -2, c + 5, 9, 2);
                for (int q = -1; q < 2; q++) for (int y = 3; y < 8; y++) { if (q == -1) p.box(COIL, c - 5, y, -1, c - 5, y, 1); if (q == 1) p.box(COIL, c + 5, y, -1, c + 5, y, 1); } p.set(BASE, c - 5, 1, 0).box(BASE, c - 5, 1, -1, c - 5, 1, 1).box(BASE, c + 5, 1, -1, c + 5, 1, 1);
                for (int s = -1; s < 2; s += 2) for (int q = -4; q < 5; q += 4) p.box(RADIATOR, 2, c + q - 1, 3, 3 * s, c + q + 1, 7, 3 * s); p.box(RADIATOR, 1, c - 4, 9, -1, c + 4, 9, 1);
            }
            // columns on which the hoods run, with a wall between two transformers
            for (int u = 0; u <= l + 1; u++) { int x = 12 * u - 3; p.stage(Stage.SHELL).box(HULL, x, 1, -2, x, 9, 2).stage(Stage.FRAME).box(FRAME, x, 1, -3, x, 17, -3).box(FRAME, x, 1, 3, x, 17, 3).box(FRAME, x, 17, -2, x, 17, 2).box(FRAME, x, 12, -OUT + 1, x, 12, -4).box(FRAME, x, 12, 4, x, 12, OUT - 1).stage(Stage.FITTINGS).set(LAMP, x, 10, -3).set(LAMP, x, 10, 3); }
            // gantries over the posts
            for (int s = -1; s < 2; s += 2) { p.stage(Stage.FRAME).box(FRAME, -3, 12, s * IN, x1, 12, s * IN).box(FRAME, -3, 12, s * OUT, x1, 12, s * OUT); for (int x = -3; x <= x1; x += PITCH) p.box(FRAME, x, 1, s * OUT, x, 12, s * OUT); }
            for (int i = 0; i < n; i++) line(p, x(i), s(i));
            // the control house looks along the yard
            Kit.house(p, -15, 1, -5, -7, 6, 5, 5); p.stage(Stage.FITTINGS).box(WINDOW, -7, 3, -4, -7, 4, -1).box(WINDOW, -7, 3, 1, -7, 4, 4).box(WINDOW, -14, 3, -5, -12, 4, -5).box(WINDOW, -14, 3, 5, -8, 4, 5).box(LAMP, -7, 5, -4, -7, 5, 4).clear(-10, 1, -5, -10, 2, -5).set(CONTROL, 2, -9, 3, -5).stage(Stage.LINES).box(COIL, 1, -6, 0, 0, -4, 0, 0).box(RADIATOR, 1, -13, 7, -3, -9, 7, 3);
        });
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f();
        for (int u = 0; u <= l; u++) { int c = 12 * u + 3; b.opens(c - 5, 1, -3, c + 5, 9, -3).opens(c - 5, 1, 3, c + 5, 9, 3).opens(c - 5, 9, -2, c + 5, 9, 2);
            b.joint("hood" + u, null, "core", none, q -> { q.skin("steel_dark"); q.blocks(skin, g, c - 5, 1, -3, c + 5, 9, -3, 0, 0, 0).blocks(skin, g, c - 5, 1, 3, c + 5, 9, 3, 0, 0, 0).blocks(skin, g, c - 5, 9, -2, c + 5, 9, 2, 0, 0, 0); });
            // bolts that hold it on its columns
            for (int k = 0; k < 4; k++) { double x = 16 * (c + ((k & 1) * 2 - 1) * 5) + 8, z = (k >> 1) * 96 - 40; b.joint("bolt" + u + "/" + k, "hood" + u, "core", none, q -> q.sleeve(true).skin("steel", "amber").px(x - 7, 20, z - 3, x + 7, 26, z + 3)); }
            b.joint("flux" + u, null, "core", new Matrix4f().translation(c + 0.5f, 5.5f, 0.5f), q -> { q.light(5); for (int k = -1; k < 2; k += 2) q.px(k * 32 - 5, -39, -16, k * 32 + 5, 39, 16); });
        }
        for (int i = 0; i < n; i++) { int x = x(i), s = s(i); for (int k = 0; k < 2; k++) { int z = s * (k == 0 ? IN : OUT); b.opens(x, 6, z, x, 8, z).joint("arm" + k + "/" + i, null, "core", new Matrix4f().translation(x + 0.5f, 5.5f, z + 0.5f), q -> { q.blocks(skin, g, x, 6, z, x, 8, z, x + 0.5, 5.5, z + 0.5); q.sleeve(true).skin("steel").px(-3, -2, -3, 3, 12, 3); }); }
            b.joint("arc" + i, null, "core", new Matrix4f().translation(x + 0.5f, 5.5f, s * 11 + 0.5f), q -> { q.light(7); int[] up = {0, 4, 2, 7, 5, 8, 3, 5, 1, 0}; for (int k = 0; k < 9; k++) { double z = -8 + 16.0 * k / 9, e = z + 16.0 / 9; q.px(-0.9, up[k] - 0.9, z, 0.9, up[k] + 0.9, e); int u = up[k], w = up[k + 1]; q.px(-0.9, Math.min(u, w) - 0.9, e - 0.12, 0.9, Math.max(u, w) + 0.9, e + 0.12); } });
            b.joint("pulse" + i, null, "core", new Matrix4f().translation(x + 0.5f, 5.5f, s * 11 + 0.5f), q -> q.light(3).px(-8.3, -8.3, -4, 8.3, 8.3, 4));
            double face = s < 0 ? 0 : 16; for (int k = 0; k < 2; k++) { int group = k == 0 ? 6 : 2; b.joint((k == 0 ? "on" : "off") + i, null, "core", new Matrix4f().translation(x + 0.5f, 3.5f, s * (OUT + 2) + (float) face / 16), q -> q.light(group).px(-4, -2, -0.5, 4, 2, 0.5)); }
            b.spot("port", "core", x + 0.5, 2.5, s * (OUT + 2) + 0.5, 0, 0, s); }
        b.spot("core", "core", -8.5, 3.5, -4.5, 0, 0, -1).room(-4, 0, -OUT - 4, x1 + 1, 18, OUT + 4).room(-16, 0, -8, -5, 8, 7); return b.build();
    }
    /** How far an arm stands out of its post, in blocks, and its angle, for a breaker that is closed by {@code a}: it comes free, swings, and is pushed home. */
    static float[] arm(double a) { double out = a < 0.2 ? 4.5 * Way.HEAVY.of(a / 0.2) : a < 0.85 ? 4.5 : 4.5 + 3.5 * Way.SNAP.of((a - 0.85) / 0.15); return new float[]{(float) (out / 16), (float) (Math.PI / 2 * Way.HEAVY.of(Math.clamp((a - 0.2) / 0.65, 0, 1)))}; }
    @Override protected void run(int l, View v, Pose p) {
        float load = v.value[2]; for (int u = 0; u <= l; u++) p.more("flux" + u).scale(load > 0 ? 0.35f + 0.65f * load : 0.001f, 1, 1);
        for (int i = 0; i < lines(l); i++) { double a = v.value[3 + 3 * i], flow = v.value[4 + 3 * i], spark = v.value[5 + 3 * i]; int s = s(i); var q = arm(a); float turn = q[1], out = q[0];
            p.more("arm0/" + i).rotateX(s * turn).translate(0, out, 0); p.more("arm1/" + i).rotateX(-s * turn).translate(0, out, 0);
            float tip = 3.5f + out, gap = (float) (4 - tip * Math.sin(turn)), up = (float) (tip * Math.cos(turn)), wide = spark > 0.01 && gap < 3.9 ? (float) (0.5 + spark * (0.9 + 0.5 * Math.sin(v.clock * 91 + i))) : 0.001f; p.more("arc" + i).translate(0, up, 0).scale(Math.sin(v.clock * 67) > 0 ? wide : -wide, wide, spark > 0.01 ? Math.max(0.05f, 2 * gap) * (Math.sin(v.clock * 43) > 0 ? 1 : -1) : 0.001f);
            double way = v.clock * 0.55 + i * 0.37; way -= Math.floor(way); if (flow < 0) way = 1 - way; float big = a >= 1 && Math.abs(flow) > 0.001 ? 1 : 0.001f; p.more("pulse" + i).translate(0, 0, (float) (s * (7.6 * way - 3.8))).scale(big, big, big * (float) (0.15 + 0.7 * Math.abs(flow)));
            boolean live = v.open > 0; float g = live && a >= 1 ? 1 : 0.001f, r = live && a < 1 ? 1 : 0.001f; p.more("on" + i).scale(g, g, g); p.more("off" + i).scale(r, r, r); }
        p.glow(1, v.value[1]); p.glow(5, 0.25 + 0.75 * load); p.glow(7, 1); p.glow(3, 0.9); p.glow(6, 0.9); p.glow(2, 0.9);
    }
}
