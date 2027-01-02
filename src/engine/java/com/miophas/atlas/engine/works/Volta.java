// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * VOLTA. The oldest battery there is, in the size of a building: piles of plates in rows under copper bars. Closed, each pile is a block of silver and copper,
 * three by three by four. It opens upwards like a bellows: sixteen plates come apart one from the other until the top one touches the bar, and the circuit is
 * closed. The light between the plates stands as high as the charge.
 */
public final class Volta extends Base {
    private static final int[] ROWS = {1, 2, 4}, AT = {-10, -4, 4, 10}; private static final int STEP = 12, PLATES = 16, LOW = 2, HIGH = 4, FACE = -15, BACK = -4, VENTS = 5;
    /** Between two plates, in sixteenths. */ private static final double GAP = 3.5; private static final double EACH = 2.6, NEXT = 0.45;
    @Override public String id() { return "volta"; }
    @Override public java.util.List<String> layouts() { return java.util.List.of("8", "16", "32"); }
    public static int rows(int l) { return ROWS[l]; }
    @Override public Plant plant(int l) { return new CellPlant(ROWS[l]); }
    /** The middle of a half row: four piles side by side that move together. */
    private static int z(int half) { return 2 + 6 * half; }
    private static double from(int half) { return 0.9 + NEXT * half; }
    @Override protected void unfold(int l, Rig r) {
        for (int i = 0; i < 2 * VENTS; i++) r.slide("vent" + i, 0.2 + 0.08 * i, 0.8 + 0.08 * i, Way.HEAVY, i < VENTS ? -4 : 4, 0, 0);
        for (int h = 0; h < 2 * ROWS[l]; h++) { double t = from(h); for (int j = 0; j < PLATES; j++) r.slide("plate" + h + "/" + j, t, t + EACH, Way.HEAVY, 0, GAP * (j + 1), 0); r.slide("pole" + h, t + EACH, t + EACH + 0.35, Way.SNAP, 0, 8.5, 0); }
    }
    @Override protected Drawing make(int l) {
        int rows = ROWS[l]; var b = Drawing.builder(); b.zone("core", p -> {
            // the hall: converters behind glass below, and above them the gauge that one reads from far away
            p.stage(Stage.GROUND).box(BASE, -15, 0, FACE - 2, 15, 0, -1); Kit.house(p, -14, 1, FACE, 14, 12, BACK, 6); p.stage(Stage.FRAME); for (int x = -7; x < 8; x += 14) p.box(FRAME, x, 1, FACE, x, 12, FACE).box(FRAME, x, 12, FACE, x, 12, BACK); p.box(FRAME, -13, 6, FACE, 13, 6, FACE).box(FRAME, -13, 10, FACE, 13, 10, FACE).stage(Stage.FITTINGS).box(WINDOW, -13, 7, FACE, 13, 9, FACE); for (int x : new int[]{-10, -4, 0, 4, 10}) p.box(FRAME, 2, x, 7, FACE, x, 9, FACE);
            for (int s = -1; s < 2; s += 2) { p.box(WINDOW, 8 * s, 2, FACE, 13 * s, 5, FACE).stage(Stage.MACHINE); for (int k = 0; k < 2; k++) { int x = s * (9 + 3 * k); p.box(BASE, x, 1, FACE + 3, x + s, 1, FACE + 5).box(COIL, 2, x, 2, FACE + 3, x + s, 5, FACE + 5).box(RADIATOR, 2, x, 6, FACE + 3, x + s, 8, FACE + 5); } p.stage(Stage.FITTINGS).box(LAMP, 8 * s, 1, FACE + 1, 13 * s, 1, FACE + 1).box(RADIATOR, 3, 14 * s, 4, -12, 14 * s, 4 + VENTS - 1, -7); }
            p.stage(Stage.SHELL).box(RADIATOR, 1, -5, 13, -12, 5, 13, -7).walls(FRAME, -6, 13, -13, 6, 13, -6).stage(Stage.FITTINGS).clear(-1, 1, FACE, 1, 3, FACE).box(FRAME, -2, 1, FACE, -2, 5, FACE).box(FRAME, 2, 1, FACE, 2, 5, FACE).box(FRAME, -1, 4, FACE, 1, 4, FACE).box(LAMP, -1, 5, FACE, 1, 5, FACE).set(CONTROL, 2, 4, 3, FACE).clear(-1, 1, BACK, 1, 3, BACK).box(LAMP, -4, 11, -9, 4, 11, -9).stage(Stage.LINES); for (int i = 0; i < 4; i++) p.set(POWER, i < 2 ? 4 : 5, i < 2 ? -14 : 14, 2, -12 + 5 * (i & 1)); for (int x : AT) p.box(COIL, 3, x, 10, BACK - 3, x, 10, -1);
        });
        for (int k = 0; k < rows; k++) { int z = STEP * k, one = 2 * k; b.zone("row/" + k, p -> {
            p.stage(Stage.GROUND).box(BASE, -15, 0, z, 15, 0, z + STEP - 1).stage(Stage.FITTINGS); for (int s = -2; s < 3; s += 4) p.box(LAMP, s, 0, z + 1, s, 0, z + STEP - 2);
            p.stage(Stage.FRAME); for (int q = 5; q < STEP; q += 6) { for (int x : new int[]{-14, -7, 7, 14}) p.box(FRAME, x, 1, z + q, x, 11, z + q); p.box(FRAME, -14, 11, z + q, 14, 11, z + q); } for (int s = -14; s < 15; s += 28) p.box(FRAME, s, 11, z, s, 11, z + STEP - 1);
            p.stage(Stage.LINES); for (int x : AT) p.box(COIL, 3, x, 10, z, x, 10, z + STEP - 1);
            p.stage(Stage.MACHINE); for (int h = one; h < one + 2; h++) for (int x : AT) p.box(FRAME, x - 1, 1, z(h) - 1, x + 1, 1, z(h) + 1).box(HULL, x - 1, LOW, z(h) - 1, x + 1, LOW + 3, z(h) + 1).walls(COIL, x - 1, LOW + 1, z(h) - 1, x + 1, LOW + 1, z(h) + 1).set(COIL, x, LOW + 1, z(h));
        }); }
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f();
        for (int h = 0; h < 2 * rows; h++) { int z = z(h); String zone = "row/" + h / 2; for (int x : AT) b.opens(x - 1, LOW, z - 1, x + 1, LOW + HIGH - 1, z + 1);
            for (int j = 0; j < PLATES; j++) { double lo = LOW + j * (double) HIGH / PLATES, hi = lo + (double) HIGH / PLATES; int y = (int) lo, plate = j; b.joint("plate" + h + "/" + j, null, zone, none, c -> { c.skin((plate & 1) == 0 ? "copper" : "steel_dark"); for (int x : AT) c.slice(skin, g, x - 1, y, z - 1, x + 1, y, z + 1, 1, lo, hi, 0, 0, 0); }); }
            b.joint("pole" + h, "plate" + h + "/" + (PLATES - 1), zone, none, c -> { c.sleeve(true); for (int x : AT) c.skin("steel_dark").px(16 * x + 2, 80, 16 * z + 2, 16 * x + 14, 93.5, 16 * z + 14).skin("copper").px(16 * x + 3, 93.5, 16 * z + 3, 16 * x + 13, 95.4, 16 * z + 13); });
            // rods that guide the plates, and the light between them; both grow from the foot of the piles
            b.joint("rods" + h, null, zone, new Matrix4f().translation(0, LOW, 0), c -> { c.sleeve(true).skin("steel"); for (int x : AT) for (int q = 0; q < 4; q++) { double a = 16 * x + 8 + ((q & 1) * 2 - 1) * 19, e = 16 * z + 8 + ((q >> 1) * 2 - 1) * 19; c.px(a - 1.5, 0.5, e - 1.5, a + 1.5, 62, e + 1.5); } });
            b.joint("charge" + h, null, zone, new Matrix4f().translation(0, LOW, 0), c -> { c.light(3); for (int x : AT) c.px(16 * x - 9, 0, 16 * z - 9, 16 * x + 25, 16, 16 * z + 25); });
            b.joint("wave" + h, null, zone, new Matrix4f().translation(0, LOW, 0), c -> { c.light(7); for (int x : AT) c.px(16 * x - 10, -5, 16 * z - 10, 16 * x + 26, 5, 16 * z + 26); });
        }
        // the louvres of the hall: the outer quarter of each fin is a blade
        for (int i = 0; i < 2 * VENTS; i++) { boolean west = i < VENTS; int x = west ? -14 : 14, y = 4 + i % VENTS; double cut = west ? x + 0.25 : x + 0.75, edge = west ? x : x + 1; b.opens(x, y, -12, x, y, -7).joint("still" + i, null, "core", none, c -> c.skin("steel_dark").slice(skin, g, x, y, -12, x, y, -7, 0, west ? cut : x, west ? x + 1 : cut, 0, 0, 0)).joint("vent" + i, null, "core", new Matrix4f().translation((float) edge, y + 1, 0), c -> c.skin("steel").slice(skin, g, x, y, -12, x, y, -7, 0, west ? x : cut, west ? cut : x + 1, edge, y + 1, 0)); }
        b.joint("gauge", null, "core", new Matrix4f().translation(14, 7, FACE), c -> c.light(3).px(-16 * 27, 8, 0.7, 0, 40, 1.8)); b.joint("edge", null, "core", new Matrix4f().translation(14, 7, FACE), c -> c.light(7).px(-3, 6, 0.6, 3, 42, 1.9));
        b.spot("core", "core", 4.5, 3.5, FACE + 0.5, 0, 0, -1); for (int i = 0; i < 4; i++) b.spot("port", "core", (i < 2 ? -14 : 14) + 0.5, 2.5, -11.5 + 5 * (i & 1), i < 2 ? -1 : 1, 0, 0); b.room(-15, 0, FACE - 2, 15, 13, STEP * rows - 1); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        float level = v.value[1], in = v.value[3], out = v.value[4], full = (float) ((16 * HIGH + PLATES * GAP) / 16); double end = unfold(l), ready = Math.clamp((v.open - 1.6) / Math.max(0.1, end - 1.6), 0, 1);
        for (int h = 0; h < 2 * ROWS[l]; h++) { double f = Way.HEAVY.of(Math.clamp((v.open - from(h)) / EACH, 0, 1)); float now = (float) (HIGH + f * PLATES * GAP / 16); p.more("rods" + h).scale(1, now / HIGH, 1); float up = level * full; p.more("charge" + h).scale(1, Math.max(0.001f, up), 1);
            double way = v.clock * (0.35 + 0.5 * Math.max(in, out)) - 0.07 * h; way -= Math.floor(way); if (out > in) way = 1 - way; float big = Math.max(in, out) > 0.01 && level > 0.01 ? 1 : 0.001f; p.more("wave" + h).translate(0, (float) (way * up), 0).scale(big, big * (float) (0.4 + 0.8 * Math.max(in, out)), big); }
        float tilt = (float) Math.toRadians(ready * (6 + 46 * v.value[5])); for (int i = 0; i < 2 * VENTS; i++) p.more("vent" + i).rotateZ(i < VENTS ? -tilt : tilt);
        p.more("gauge").scale(Math.max(0.001f, level), level > 0.001 ? 1 : 0.001f, 1); float mark = Math.max(in, out) > 0.01 ? 1 : 0.001f; p.more("edge").translate(-27 * level, 0, 0).scale(mark * (float) (0.7 + 0.3 * Math.sin(v.clock * 5)), mark, mark);
        p.glow(1, v.value[2]); p.glow(3, 0.75 + 0.25 * Math.max(in, out)); p.glow(7, 1);
    }
}
