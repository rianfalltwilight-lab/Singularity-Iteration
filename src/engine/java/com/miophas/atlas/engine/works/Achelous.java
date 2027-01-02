// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * ACHELOUS. A dam of slabs on ribs whose face is a flight of large steps, with a basin behind it. Closed, the floor in the middle of the basin is one plate.
 * Opened, that plate goes down ring by ring and is a square funnel with a shaft at its end; and where a power house draws water, the water itself takes the
 * same form: a whirl of square steps. What is too much goes under three gates and down the steps of the dam.
 */
public final class Achelous extends Base {
    /** Steps of the dam: three up and two back. The sill of the gates, the deck over them, the back of the dam, the end of the basin and half its width. */
    private static final int STEPS = 4, FRONT = 2, CREST = 10, SILL = 13, DECK = 16, BACK = 14, END = 40, HALF = 21;
    /** The funnel: its middle, its half width and the height of its plate. */
    private static final int MID = 27, RIM = 6, LID = 3; private static final int[][] BAYS = {{-3, 3}, {-11, -5}, {5, 11}};
    private static final double WIDE = 0.4;
    @Override public String id() { return "achelous"; }
    @Override public Plant plant(int l) { return new DamPlant(); }
    /** Where the face of the dam stands at a height. */
    private static int face(int y) { return y > 3 * STEPS ? CREST : FRONT + 2 * (Math.max(1, y) - 1) / 3 - (2 * (Math.max(1, y) - 1) / 3) % 2; }
    @Override protected void unfold(int l, Rig r) {
        for (int k = RIM; k > 1; k--) r.slide("ring" + k, 0.5 + 0.28 * (k - 2), 2.4 + 0.45 * (RIM - k) + 0.28 * (k - 2), Way.HEAVY, 0, -16 * (RIM + 1 - k), 0);
        r.slide("plug", 0.2, 4.6, Way.HEAVY, 0, -16 * 9, 0);
    }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -24, 0, -10, 24, 0, END + 2).clear(-RIM, 0, MID - RIM, RIM, 0, MID + RIM);
            // the stilling basin at its foot: teeth take the force out of the water
            p.clear(-12, 0, -8, 12, 0, 0).walls(HULL, -13, -2, -9, 13, -1, 1).box(BASE, -12, -3, -8, 12, -3, 0).stage(Stage.FRAME).walls(FRAME, -13, 0, -9, 13, 0, 1).stage(Stage.GROUND); for (int x = -10; x < 11; x += 4) p.box(BASE, x, -2, -5, x + 1, 0, -5).box(BASE, x + 2, -2, -3, x + 3, -1, -3).clear(13, -2, -3, 13, -1, -3);
            p.stage(Stage.SHELL); for (int y = -2; y < 0; y++) p.set(HULL, 13, y, -3);
            // the face: three bays of steps in concrete for the water, silver at both sides
            for (int y = 1; y < SILL; y++) { int z = face(y); boolean top = y % 3 == 0; for (int s = -1; s < 2; s += 2) p.stage(Stage.SHELL).box(HULL, 13 * s, y, z, 23 * s, y, top ? Math.min(BACK, z + 2) : z); p.stage(Stage.GROUND).box(BASE, -11, y, z, 11, y, top ? Math.min(BACK, z + 2) : z); }
            p.box(BASE, -11, SILL - 1, CREST, 11, SILL - 1, BACK).stage(Stage.SHELL); for (int s = -1; s < 2; s += 2) p.box(HULL, 13 * s, SILL, CREST, 23 * s, DECK - 1, CREST); p.box(HULL, -HALF, 1, BACK, HALF, SILL - 1, BACK); for (int s = -1; s < 2; s += 2) p.box(HULL, 13 * s, SILL, BACK, HALF * s, DECK - 1, BACK);
            // the ribs: they stand out before the steps and lead the water
            for (int x : new int[]{-23, -18, -12, -4, 4, 12, 18, 23}) for (int y = 1; y < DECK; y++) { int z = face(y - 1 < 1 ? 1 : y - 1) - 1, up = face(y) - 1; boolean thin = Math.abs(x) < 13; p.stage(Stage.FRAME).box(FRAME, x, y, z, x, y, Math.max(z, up)); if (thin || y < SILL) p.stage(Stage.SHELL).box(HULL, x, y, Math.max(z, up) + 1, x, y, BACK - 1); }
            // the deck, its rail and the lamps on it
            p.stage(Stage.GROUND).box(BASE, -24, DECK, CREST - 1, 24, DECK, BACK + 1).stage(Stage.FRAME).box(FRAME, 1, -24, DECK, CREST - 1, 24, DECK, CREST - 1); for (int x = -24; x < 25; x += 4) { if (x < 14) { p.set(FRAME, x, DECK + 1, BACK + 1).stage(Stage.FITTINGS).set(LAMP, x, DECK + 2, BACK + 1).stage(Stage.FRAME); } }
            // the gates hang in portals of their own
            for (int x : new int[]{-12, -4, 4, 12}) p.stage(Stage.FRAME).box(FRAME, 2, x, DECK, CREST - 1, x, DECK + 6, CREST - 1).box(FRAME, 2, x, DECK, CREST + 1, x, DECK + 6, CREST + 1).box(FRAME, 3, x, DECK + 6, CREST - 1, x, DECK + 6, CREST + 1); p.clear(-12, DECK, CREST, 12, DECK, CREST);
            for (int x : new int[]{-12, -4, 4, 12}) p.set(FRAME, x, DECK, CREST); p.stage(Stage.SHELL).box(HULL, -12, DECK + 7, CREST - 1, 12, DECK + 8, CREST + 1).stage(Stage.FRAME).walls(FRAME, -12, DECK + 7, CREST - 1, 12, DECK + 7, CREST + 1).stage(Stage.FITTINGS);
            for (var q : BAYS) { int m = (q[0] + q[1]) / 2; p.stage(Stage.MACHINE).box(COIL, 1, m - 1, DECK + 8, CREST - 1, m + 1, DECK + 8, CREST + 1).stage(Stage.FITTINGS).box(LAMP, m - 2, DECK + 7, CREST - 1, m + 2, DECK + 7, CREST - 1).stage(Stage.SHELL).box(HULL, q[0], SILL, CREST, q[1], SILL + 2, CREST).stage(Stage.FRAME).box(FRAME, q[0], SILL, CREST, q[1], SILL, CREST).box(FRAME, q[0], SILL + 2, CREST, q[1], SILL + 2, CREST); }
            // the basin: walls with buttresses that step back, and a way around it on top
            p.stage(Stage.SHELL).box(HULL, -HALF - 1, 1, BACK + 1, -HALF - 1, DECK, END).box(HULL, HALF + 1, 1, BACK + 1, HALF + 1, DECK, END).box(HULL, -HALF, 1, END, HALF, DECK, END); for (int s = -1; s < 2; s += 2) { int a = s * (HALF + 2), c = s * (HALF + 3); p.stage(Stage.GROUND).box(BASE, s * (HALF + 1), DECK, BACK + 1, c, DECK, END + 2); for (int z = BACK + 4; z < END; z += 6) p.stage(Stage.SHELL).box(HULL, a, 1, z, a, DECK - 1, z + 1).box(HULL, c, 1, z, c, 9, z + 1).stage(Stage.FITTINGS).box(WINDOW, s * (HALF + 1), 5, z + 3, s * (HALF + 1), DECK - 3, z + 3); for (int z = BACK + 1; z <= END + 2; z += 6) p.stage(Stage.FRAME).set(FRAME, c, DECK + 1, z).stage(Stage.FITTINGS).set(LAMP, c, DECK + 2, z); p.stage(Stage.FRAME).box(FRAME, c, DECK, BACK + 2, c, DECK, END + 2).box(FRAME, s * (HALF + 1), 1, BACK + 1, s * (HALF + 1), 1, END); }
            p.stage(Stage.GROUND).box(BASE, -HALF - 3, DECK, END, HALF + 3, DECK, END + 2).stage(Stage.FRAME).box(FRAME, -HALF - 3, DECK, END + 2, HALF + 3, DECK, END + 2).box(FRAME, -HALF, 1, END, HALF, 1, END); for (int x = -18; x < 19; x += 6) p.stage(Stage.SHELL).box(HULL, x - 1, 1, END + 1, x, DECK - 1, END + 1).box(HULL, x - 1, 1, END + 2, x, 9, END + 2).stage(Stage.FRAME).set(FRAME, x, DECK + 1, END + 2).stage(Stage.FITTINGS).set(LAMP, x, DECK + 2, END + 2);
            p.stage(Stage.FITTINGS); for (int s = -1; s < 2; s += 2) p.box(LAMP, (HALF + 1) * s, DECK - 1, BACK + 2, (HALF + 1) * s, DECK - 1, END - 1); p.box(LAMP, -HALF + 1, DECK - 1, END, HALF - 1, DECK - 1, END);
            // the funnel in its collar, and the shaft under it
            p.stage(Stage.GROUND).box(BASE, -RIM - 1, -3, MID - RIM - 1, RIM + 1, -3, MID + RIM + 1).clear(-1, -3, MID - 1, 1, -3, MID + 1).stage(Stage.SHELL).walls(HULL, -RIM - 1, -2, MID - RIM - 1, RIM + 1, LID, MID + RIM + 1).walls(HULL, -2, -8, MID - 2, 2, -3, MID + 2).box(BASE, -2, -9, MID - 2, 2, -9, MID + 2).stage(Stage.FRAME).walls(FRAME, -RIM - 1, LID, MID - RIM - 1, RIM + 1, LID, MID + RIM + 1).stage(Stage.FITTINGS).walls(LAMP, -2, -5, MID - 2, 2, -5, MID + 2).stage(Stage.MACHINE).box(HULL, -RIM, LID, MID - RIM, RIM, LID, MID + RIM).box(MASS, -1, LID, MID - 1, 1, LID, MID + 1);
            // a door into the gallery behind the steps, windows along it, and the house on the crest from which one sees both sides
            for (int s = -1; s < 2; s += 2) { for (int k = 0; k < 2; k++) { int x = s * (15 + 5 * k + (k == 1 ? 0 : 0)); p.stage(Stage.FITTINGS).box(WINDOW, x - 1, 5, face(5), x + 1, 5, face(5)).box(WINDOW, x - 1, 11, face(11), x + 1, 11, face(11)); } p.box(LAMP, 14 * s, 3, FRONT + 1, 22 * s, 3, FRONT + 1).box(LAMP, 14 * s, 9, face(8) + 1, 22 * s, 9, face(8) + 1); }
            p.stage(Stage.FITTINGS).clear(14, 1, FRONT, 16, 2, FRONT).set(CONTROL, 2, 20, 2, FRONT).stage(Stage.FRAME); Kit.house(p, 15, DECK + 1, CREST - 1, 23, DECK + 5, BACK + 2, 7); p.stage(Stage.FITTINGS).box(WINDOW, 16, DECK + 2, CREST - 1, 22, DECK + 4, CREST - 1).box(WINDOW, 16, DECK + 2, BACK + 2, 22, DECK + 4, BACK + 2).box(WINDOW, 23, DECK + 2, CREST, 23, DECK + 4, BACK + 1).clear(15, DECK + 1, BACK - 2, 15, DECK + 3, BACK - 1).box(LAMP, 17, DECK + 5, CREST + 2, 21, DECK + 5, CREST + 2);
        });
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f();
        b.opens(-RIM, LID, MID - RIM, RIM, LID, MID + RIM); for (int k = RIM; k > 1; k--) { int r = k; b.joint("ring" + k, null, "core", none, c -> c.skin("silver").blocks(skin, g, -r, LID, MID - r, r, LID, MID - r, 0, 0, 0).blocks(skin, g, -r, LID, MID + r, r, LID, MID + r, 0, 0, 0).blocks(skin, g, -r, LID, MID - r + 1, -r, LID, MID + r - 1, 0, 0, 0).blocks(skin, g, r, LID, MID - r + 1, r, LID, MID + r - 1, 0, 0, 0)); }
        b.joint("plug", null, "core", none, c -> c.blocks(skin, g, -1, LID, MID - 1, 1, LID, MID + 1, 0, 0, 0));
        for (int i = 0; i < 3; i++) { int a = BAYS[i][0], e = BAYS[i][1]; double m = (a + e + 1) * 8; b.opens(a, SILL, CREST, e, SILL + 2, CREST).joint("gate" + i, null, "core", none, c -> c.blocks(skin, g, a, SILL, CREST, e, SILL + 2, CREST, 0, 0, 0)).joint("stem" + i, null, "core", new Matrix4f().translation(0, DECK + 7.5f, CREST + 0.5f), c -> c.sleeve(true).skin("steel").px(m - 34, -16, -2, m - 30, 0, 2).px(m + 30, -16, -2, m + 34, 0, 2)); }
        // the water: a sheet over the basin, the part of it under the deck, and a whirl of square rings; each hangs a curtain down to the next
        double s = 16 * HALF + 15.9, in = 16 * RIM + 8;
        b.joint("water", null, "core", new Matrix4f().translation(0.5f, 0, MID + 0.5f), c -> { double z0 = 16 * (BACK + 1 - MID) - 8, z1 = 16 * (END - MID) - 8.1; c.sleeve(true).skin("water").px(8 - s, 2, z0, s - 8, 6, -in).px(8 - s, 2, in, s - 8, 6, z1).px(8 - s, 2, -in, -in, 6, in).px(in, 2, -in, s - 8, 6, in).tone(0.82).px(-in - 1, -24, -in - 1, in + 1, 2, -in).px(-in - 1, -24, in, in + 1, 2, in + 1).px(-in - 1, -24, -in, -in, 2, in).px(in, -24, -in, in + 1, 2, in).skin("foam").px(-in - 1.6, 5, -in - 1.6, in + 1.6, 6.4, -in - 0.4).px(-in - 1.6, 5, in + 0.4, in + 1.6, 6.4, in + 1.6).px(-in - 1.6, 5, -in, -in - 0.4, 6.4, in).px(in + 0.4, 5, -in, in + 1.6, 6.4, in); });
        b.joint("mouth", null, "core", new Matrix4f().translation(0, SILL + 1, 0), c -> { c.sleeve(true).skin("water"); for (var q : BAYS) c.px(16 * q[0], 2, 16 * CREST + 16, 16 * q[1] + 16, 6, 16 * BACK + 16).tone(0.9).px(16 * q[0], -40, 16 * CREST + 15.5, 16 * q[1] + 16, 2, 16 * CREST + 17).tone(1); });
        for (int k = RIM; k > 1; k--) { double o = 16 * k + 8, i = o - 16, deep = k == 2 ? 180 : 34; b.joint("whirl" + k, null, "core", new Matrix4f().translation(0.5f, 0, MID + 0.5f), c -> { c.sleeve(true).skin("water").tone(1 - 0.05 * (RIM - o / 16)); c.px(-o, 2, -o, o, 6, -i).px(-o, 2, i, o, 6, o).px(-o, 2, -i, -i, 6, i).px(i, 2, -i, o, 6, i); c.tone(0.82).px(-i - 1, -deep, -i - 1, i + 1, 2, -i).px(-i - 1, -deep, i, i + 1, 2, i + 1).px(-i - 1, -deep, -i, -i, 2, i).px(i, -deep, -i, i + 1, 2, i); c.skin("foam").px(-i - 1.6, 5, -i - 1.6, i + 1.6, 6.4, -i - 0.4).px(-i - 1.6, 5, i + 0.4, i + 1.6, 6.4, i + 1.6).px(-i - 1.6, 5, -i, -i - 0.4, 6.4, i).px(i + 0.4, 5, -i, i + 1.6, 6.4, i); });
            for (int q = 0; q < 4; q++) b.joint("fleck" + k + "/" + q, null, "core", new Matrix4f().translation(0.5f, 0, MID + 0.5f).rotateY((float) (Math.PI / 2 * q)), c -> c.sleeve(true).skin("foam").px(-3, 4, o - 9, 4, 6.7, o - 7).px(5, 4, o - 12, 8, 6.6, o - 10.5)); }
        b.joint("lights", null, "core", none, c -> { c.sleeve(true).skin("water").tone(1.22); var r = new java.util.Random(7); for (int n = 0; n < 90; n++) { double x = (r.nextDouble() * 2 - 1) * (HALF - 2) * 16, z = (BACK + 3 + r.nextDouble() * (END - BACK - 6)) * 16, w = 5 + r.nextInt(14); if (Math.abs(x - 8) < in + 24 && Math.abs(z - 16 * MID - 8) < in + 24) continue; c.px(x, 4, z, x + w, 6.3, z + 2); } });
        // over the steps: for each step a sheet on its face and on its tread, and white lines that run down with it
        for (int k = 0; k <= STEPS; k++) { int n = k, y = 3 * (STEPS - k) + 1, z = k == 0 ? CREST : face(y - 1 + 1); if (k == 0) b.joint("sheet0", null, "core", none, c -> { c.sleeve(true).skin("water"); for (var q : BAYS) c.px(16 * q[0], 16 * SILL - 3, 16 * CREST, 16 * q[1] + 16, 16 * SILL + 5, 16 * CREST + 15); });
            if (k == STEPS) continue; int top = 3 * (STEPS - n), f = face(top), deck = n == 0 ? CREST : face(top + 1); b.joint("sheet" + (n + 1), null, "core", none, c -> { c.sleeve(true).skin("water"); for (var q : BAYS) { c.px(16 * q[0], 16 * top + 12, 16 * f - 3, 16 * q[1] + 16, 16 * top + 21, 16 * deck).tone(0.9).px(16 * q[0], 16 * top - 36, 16 * f - 4, 16 * q[1] + 16, 16 * top + 21, 16 * f + 2).tone(1).skin("foam").px(16 * q[0], 16 * top + 18, 16 * deck - 5, 16 * q[1] + 16, 16 * top + 22, 16 * deck - 2).skin("water"); } });
            b.joint("fall" + (n + 1), null, "core", none, c -> { c.sleeve(true); var r = new java.util.Random(31 + n); for (var q : BAYS) for (int i = 0; i < 3; i++) for (int x = q[0]; x <= q[1]; x++) for (int e = 0; e < 3; e++) { double a = 16 * x + 5 * e + r.nextInt(5), h = 6 + r.nextInt(9), w = e == 0 ? 2 : 1, y1 = 16 * (top + 1 - i) + 4 - r.nextInt(3); c.skin(e == 2 ? "water" : "foam").tone(e == 2 ? 1.25 : 0.94).px(a, y1 - h, 16 * f - 4.6, a + w, y1, 16 * f - 3); } });
            b.joint("flow" + (n + 1), null, "core", none, c -> { c.sleeve(true).skin("foam").tone(0.94); var r = new java.util.Random(53 + n); for (var q : BAYS) for (int x = q[0]; x <= q[1]; x++) for (int e = 0; e < 2; e++) { double a = 16 * x + 8 * e + r.nextInt(6); c.px(a, 16 * top + 19, 16 * deck - 9 - r.nextInt(4), a + 1 + e, 16 * top + 21.7, 16 * deck - 2); } }); }
        b.joint("pool", null, "core", none, c -> c.sleeve(true).skin("water").px(-192, 2, -128, 208, 6, 16)); for (int i = 0; i < 4; i++) { int n = i; b.joint("foam" + i, null, "core", none, c -> { c.sleeve(true).skin("foam"); var r = new java.util.Random(11 + n); for (int k = 0; k < 26; k++) { double x = -188 + r.nextInt(388), z = -40 + r.nextInt(64), w = 4 + r.nextInt(6); c.px(x, 0, z, x + w, w * 0.7, z + w); } }); }
        b.spot("core", "core", 20.5, 2.5, FRONT + 0.5, 0, 0, -1).room(-25, 0, -11, 25, DECK + 9, END + 3).room(-12, -2, -8, 12, -1, 0).room(-RIM, -2, MID - RIM, RIM, -1, MID + RIM).room(-1, -8, MID - 1, 1, -3, MID + 1); return b.build();
    }
    /** How high the water stands over the ground, in blocks. */
    private static double top(View v) { return 0.5 + 3.6 * v.value[3] + DamPlant.DEEP * v.value[1]; }
    @Override protected void run(int l, View v, Pose p) {
        float pond = v.value[3], drain = v.value[4], spill = v.value[5], gate = 3.4f * v.value[6]; double y = top(v) - 0.375, clock = v.clock; boolean wet = pond > 0.001; double swell = wet ? 0.02 * Math.sin(clock * 1.1) : 0;
        p.more("water").translate(0, (float) (y + swell), 0); p.more("lights").translate((float) (0.5 * Math.sin(clock * 0.21)), (float) (wet ? y + swell : 0), (float) (0.7 * Math.sin(clock * 0.16 + 1))); p.more("mouth").translate(0, (float) (y > SILL - 0.3 ? y + swell : 0) - SILL - 1, 0);
        // the funnel fills in the moment when the water comes over its collar
        double fills = Way.HEAVY.of(Math.clamp((pond - 0.9) / 0.1, 0, 1)), deep = Math.min(1.35, 1 + 0.35 * v.value[1]) * drain; for (int k = RIM; k > 1; k--) { double at = wet ? -4 + (y + 4) * fills - (RIM + 1 - k) * deep * fills + swell : -2; p.more("whirl" + k).translate(0, (float) at, 0); boolean runs = drain > 0.03 && fills >= 1; double way = v.angle[7] * (1.2 + 0.5 * (RIM - k)) * 0.5 / k + 0.21 * k; for (int q = 0; q < 4; q++) { double u = way - Math.floor(way); p.more("fleck" + k + "/" + q).translate((float) (runs ? (2 * u - 1) * (k - 0.1) : 0), (float) (runs ? at : -3), 0); } }
        for (int i = 0; i < 3; i++) { p.more("gate" + i).translate(0, gate, 0); double up = Math.clamp(v.open / 0.9, 0, 1); p.more("stem" + i).scale(1, (float) Math.max(0.004, up * (DECK + 7.5 - SILL - 2.5) - gate), 1); }
        // the front of the water runs down the steps, and the lines on it run faster than the eye can follow
        double q = clock * 2.6; float run = (float) (q - Math.floor(q)); for (int k = 0; k <= STEPS; k++) { double on = Math.clamp((spill - 0.06 - 0.06 * k) / 0.05, 0, 1); boolean is = on > 0; float in = (float) (1 - on); p.more("sheet" + k).translate(0, -0.45f * in, k == 0 ? 0 : 0.6f * in); if (k == 0) continue; for (var n : new String[]{"fall", "flow"}) { if (on < 1) p.more(n + k).translate(0, -0.45f, 0.75f); else if (n.equals("fall")) p.more(n + k).translate(0, -run, 0); else p.more(n + k).translate(0, 0, -run * 1.6f); } }
        p.more("pool").translate(0, pond * 1.1f - 2.9f + 0.25f * spill, 0); for (int i = 0; i < 4; i++) { double w = clock * 2.1 + i * 0.25, u = w - Math.floor(w); boolean is = spill > 0.35; p.more("foam" + i).translate((float) (i * 0.37), is ? (float) (-1.7 + 0.25 * spill + 0.9 * Math.sin(Math.PI * u) * spill) : -2.95f, (float) (is ? -u * 2.2 : 0)); }
        p.glow(1, v.value[2]);
    }
}
