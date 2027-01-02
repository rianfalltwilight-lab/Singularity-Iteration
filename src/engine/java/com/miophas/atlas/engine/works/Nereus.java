// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * NEREUS. A platform on square columns over two long boxes that float deep in the sea. Closed, everything hangs dry under the deck or stands folded at its
 * sides. Opened, a beam with two wheels in square rings goes down into the tide, the floats at both sides lie down on the waves, and on the deck racks of
 * plates are let into the sea, lifted, washed in a tank and let down again. The tower takes heavy water out of what the pumps bring up.
 */
public final class Nereus extends Base {
    /** The deck, the height of the wheels under it, how far they go down; the racks: their foot, how far down and how far over to the tank. The sea ends at y = 0. */
    private static final int DECK = 9, WHEEL = 4, DROP = 11, RACK = 15, DEEP = 20, OVER = 6, DIP = 4, EDGE = 9, SPAN = 18, FIRST = 7, PLATES = 6, FLOATS = 4; private static final double LAY = 2.4;
    @Override public String id() { return "nereus"; }
    @Override public java.util.List<String> layouts() { return java.util.List.of("2", "4", "6"); }
    @Override public Plant plant(int l) { return new SeaPlant(2 * l + 2); }
    /** Spans go out right, left, right: the side of one, and how far from the middle it begins. */
    private static int side(int k) { return (k & 1) == 0 ? 1 : -1; } private static int from(int k) { return FIRST + SPAN * (k / 2); }
    private static int mid(int i) { return side(i / 2) * (from(i / 2) + 3 + 8 * (i & 1)); }
    private static int floatAt(int k, int n) { return side(k) * (from(k) + 1 + 4 * n); }
    private static Rotor rotor(int i) { return new Rotor("turbine" + i, mid(i), WHEEL, -1, 2, 3, false); }
    @Override protected void unfold(int l, Rig r) {
        for (int k = 0; k <= l; k++) { double t = 0.4 + 0.4 * k; r.slide("beam" + k, t, t + 5, Way.HEAVY, 0, -16 * DROP, 0); for (int i = 2 * k; i < 2 * k + 2; i++) { rotor(i).rig(r, t + 0.5); for (int p = 0; p < PLATES; p++) r.slide("plate" + i + "/" + p, t + 1, t + 2.4, Way.HEAVY, 0, 0, (p - (PLATES - 1) / 2.0) * LAY); }
            for (int n = 0; n < FLOATS; n++) for (int s = -1; s < 2; s += 2) r.turn("float" + k + "/" + n + "/" + s, t + 0.6 + 0.2 * n, t + 3.2 + 0.2 * n, Way.HEAVY, 90 * s, 1, 0, 0, 0, 0, 0); }
    }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            // two boxes deep in the water, four columns, and the deck on them
            for (int s = -1; s < 2; s += 2) { box(p, -6, 6, s); for (int x = -6; x < 7; x += 10) column(p, x, x + 2, s); } deck(p, -6, 6);
            // the landing on the water, and the shaft up to the deck
            p.stage(Stage.GROUND).box(BASE, -6, 0, -12, 6, 0, 6).stage(Stage.FRAME).walls(FRAME, -6, 0, -12, 6, 0, 6).stage(Stage.SHELL).walls(HULL, -3, 1, -3, 3, DECK - 1, 3).stage(Stage.FRAME).posts(FRAME, -3, 1, -3, 3, DECK - 1, 3).walls(FRAME, -3, 1, -3, 3, 1, 3).stage(Stage.FITTINGS).clear(-1, 1, -3, 1, 3, -3).box(LAMP, -1, 4, -3, 1, 4, -3).set(CONTROL, 2, 2, 2, -3).stage(Stage.LINES); for (int s = -1; s < 2; s += 2) p.set(POWER, s < 0 ? 4 : 5, 3 * s, 2, -1).set(POWER, s < 0 ? 4 : 5, 3 * s, 2, 1).set(PORT, 3, 2 * s, 2, 3); for (int x = -6; x < 7; x += 4) p.stage(Stage.FITTINGS).set(FRAME, x, 1, -12).set(LAMP, x, 2, -12);
            p.clear(-1, DECK, -1, 1, DECK + 1, 1);
            // the bridge looks along the sea; behind it the tower, that gets narrower twice
            int y = DECK + 2; Kit.house(p, -5, y, -9, 5, y + 5, -3, 6); p.stage(Stage.FITTINGS).box(WINDOW, -4, y + 2, -9, 4, y + 4, -9).box(WINDOW, -5, y + 2, -8, -5, y + 4, -4).box(WINDOW, 5, y + 2, -8, 5, y + 4, -4).clear(-1, y, -3, 1, y + 2, -3).box(LAMP, -4, y + 5, -6, 4, y + 5, -6).stage(Stage.FRAME).box(FRAME, 2, -4, y + 6, -7, -4, y + 10, -7).stage(Stage.FITTINGS).set(LAMP, -4, y + 11, -7);
            for (int q = 0; q < 3; q++) { int w = 3 - (q + 1) / 2, lo = y + 8 * q, hi = lo + 7; p.stage(Stage.SHELL).walls(HULL, -w, lo, 6 - w, w, hi, 6 + w).stage(Stage.FRAME).posts(FRAME, -w, lo, 6 - w, w, hi, 6 + w).walls(FRAME, -w, hi, 6 - w, w, hi, 6 + w).walls(FRAME, -w, lo, 6 - w, w, lo, 6 + w).stage(Stage.MACHINE); if (w > 1) p.walls(RADIATOR, 1 - w, lo + 3, 6 - w, w - 1, lo + 4, 6 - w).box(RADIATOR, 1 - w, lo + 3, 6 + w, w - 1, lo + 4, 6 + w); } p.stage(Stage.SHELL).box(HULL, -2, y + 23, 4, 2, y + 23, 8).stage(Stage.FITTINGS).box(LAMP, 0, y + 24, 6, 0, y + 24, 6); p.stage(Stage.LINES).box(HULL, 3, y, 8, 4, y, 8).box(HULL, 4, y + 1, 8, 4, y + 20, 8).box(HULL, 3, y + 20, 8, 3, y + 20, 8);
        });
        for (int n = 0; n <= l; n++) { int k = n, a = from(k); b.zone("span/" + k, p -> { Runnable one = () -> span(p, a); if (side(k) > 0) one.run(); else p.mirror(0, one); }); }
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f();
        for (int n = 0; n <= l; n++) { int k = n, s = side(k), a = from(k); String zone = "span/" + k; int m = s * (a + 7);
            for (int i = 2 * k; i < 2 * k + 2; i++) { int x = mid(i); b.opens(x - 3, WHEEL - 3, -1, x + 3, WHEEL + 3, 1); } b.opens(m, WHEEL - 1, -1, m, WHEEL + 1, 1);
            b.joint("beam" + k, null, zone, none, c -> { c.skin("steel"); for (int i = 2 * k; i < 2 * k + 2; i++) { int x = mid(i); c.blocks(skin, g, x - 3, WHEEL + 3, -1, x + 3, WHEEL + 3, 1, 0, 0, 0).blocks(skin, g, x - 3, WHEEL - 3, -1, x + 3, WHEEL - 3, 1, 0, 0, 0).blocks(skin, g, x - 3, WHEEL - 2, -1, x - 3, WHEEL + 2, 1, 0, 0, 0).blocks(skin, g, x + 3, WHEEL - 2, -1, x + 3, WHEEL + 2, 1, 0, 0, 0); } c.blocks(skin, g, m, WHEEL - 1, -1, m, WHEEL + 1, 1, 0, 0, 0); });
            for (int i = 2 * k; i < 2 * k + 2; i++) { rotor(i).parts(b, zone, "beam" + k); int x = mid(i); b.joint("stem" + i, null, zone, new Matrix4f().translation(x + 0.5f, DECK + 1.5f, 0.5f), c -> { c.sleeve(true).skin("steel"); for (int q = -1; q < 2; q += 2) c.px(q * 32 - 5, -16, -5, q * 32 + 5, 0, 5).skin("steel_dark").px(q * 32 - 2, -16, -5.6, q * 32 + 2, 0, 5.6).skin("steel"); }); }
            // the racks: a trolley, a rack on rods under it, and the plates that come apart
            for (int q = 2 * k; q < 2 * k + 2; q++) { int i = q, x = mid(i), y = RACK; b.opens(x - 3, y + 6, -6, x + 3, y + 6, -6).opens(x - 1, y, -7, x + 1, y + 5, -5);
                b.joint("trolley" + i, null, zone, none, c -> c.skin("steel_dark").blocks(skin, g, x - 3, y + 6, -6, x + 3, y + 6, -6, 0, 0, 0).blocks(skin, g, x - 1, y + 5, -7, x + 1, y + 5, -5, 0, 0, 0)); b.joint("rack" + i, "trolley" + i, zone, none, c -> c.skin("steel_dark").blocks(skin, g, x - 1, y + 4, -7, x + 1, y + 4, -5, 0, 0, 0));
                b.joint("rods" + i, "trolley" + i, zone, new Matrix4f().translation(x + 0.5f, y + 5.4f, -5.5f), c -> { c.sleeve(true).skin("steel"); for (int e = -1; e < 2; e += 2) c.px(e * 16 - 1.5, -16, -1.5, e * 16 + 1.5, 0, 1.5); });
                for (int e = 0; e < PLATES; e++) { double lo = -7 + 3.0 * e / PLATES, hi = lo + 3.0 / PLATES; int z = (int) Math.floor(lo + 1e-6); b.joint("plate" + i + "/" + e, "rack" + i, zone, none, c -> c.skin("gold").slice(skin, g, x - 1, y, z, x + 1, y + 3, z, 2, lo, hi, 0, 0, 0)); }
                b.joint("tank" + i, null, zone, new Matrix4f().translation(x + 0.5f, DECK + 1, 0.5f), c -> c.sleeve(true).skin("water").px(-40, 6, -40, 40, 10, 40)); b.joint("bath" + i, null, zone, new Matrix4f().translation(x + 0.5f, DECK + 4.5f, 0.5f), c -> c.light(5).px(-39, 2, -39, 39, 3, 39)); b.joint("drip" + i, "rack" + i, zone, none, c -> { c.sleeve(true).skin("water").tone(1.25); var r = new java.util.Random(i); for (int e = 0; e < 14; e++) { double u = 16 * x - 14 + r.nextInt(44), v = -112 + r.nextInt(46), h = 16 * y + 18 + r.nextInt(30); c.px(u, h, v, u + 1, h + 3, v + 1); } }); }
            // the floats stand folded at the side; each turns about the beam over the water
            for (int q = 0; q < FLOATS; q++) for (int w = -1; w < 2; w += 2) { int x = floatAt(k, q), z = w < 0 ? -EDGE : EDGE, z2 = w < 0 ? z - 1 : z + 1; double oy = 1.5, oz = z + 0.5; b.opens(x, 1, z, x, 4, z).opens(x - 1, 5, Math.min(z, z2), x + 1, 7, Math.max(z, z2)); b.joint("float" + k + "/" + q + "/" + w, null, zone, new Matrix4f().translation(x + 0.5f, (float) oy, (float) oz), c -> c.skin("steel_dark").blocks(skin, g, x, 1, z, x, 4, z, x + 0.5, oy, oz).skin("steel").blocks(skin, g, x - 1, 5, Math.min(z, z2), x + 1, 7, Math.max(z, z2), x + 0.5, oy, oz)); } }
        // light that climbs in the slits of the tower
        for (int q = 0; q < 3; q++) { int w = 3 - (q + 1) / 2, lo = DECK + 2 + 8 * q; b.joint("glow" + q, null, "core", new Matrix4f().translation(0.5f, lo + 5, 6.5f), c -> c.light(3).aroundY(4, () -> c.px(-3, 2, 16 * w + 8.6, 3, 28, 16 * w + 9.4))); }
        b.spot("core", "core", 2.5, 2.5, -2.5, 0, 0, -1); for (int s = -1; s < 2; s += 2) b.spot("port", "core", 3 * s + 0.5, 2.5, -0.5, s, 0, 0).spot("port", "core", 3 * s + 0.5, 2.5, 1.5, s, 0, 0).spot("goods", "core", 2 * s + 0.5, 2.5, 3.5, 0, 0, 1);
        int hi = from(l == 2 ? 2 : 0) + SPAN - 1, lo = l == 0 ? -6 : -from(1) - SPAN + 1; return b.room(lo, 0, -17, hi, DECK + 27, 17).room(lo, -10, -9, hi, -1, 9).build();
    }
    /** A box that carries, deep in the water. */
    private static void box(Pen p, int x0, int x1, int s) { p.stage(Stage.GROUND).box(HULL, x0, -12, 7 * s, x1, -10, 9 * s).stage(Stage.FRAME).box(FRAME, 1, x0, -12, 9 * s, x1, -12, 9 * s).box(FRAME, 1, x0, -10, 9 * s, x1, -10, 9 * s).box(FRAME, 1, x0, -12, 7 * s, x1, -12, 7 * s).box(FRAME, 1, x0, -10, 7 * s, x1, -10, 7 * s); }
    private static void column(Pen p, int x0, int x1, int s) { p.stage(Stage.FRAME).walls(HULL, x0, -9, Math.min(7 * s, 9 * s), x1, DECK - 1, Math.max(7 * s, 9 * s)).posts(FRAME, x0, -9, Math.min(7 * s, 9 * s), x1, DECK - 1, Math.max(7 * s, 9 * s)); for (int y : new int[]{-5, 1, DECK - 1}) p.walls(FRAME, x0, y, Math.min(7 * s, 9 * s), x1, y, Math.max(7 * s, 9 * s)); p.stage(Stage.FITTINGS).set(LAMP, x0 + 1, 5, 9 * s).set(LAMP, x0 + 1, -3, 9 * s).set(LAMP, x0 + 1, -3, 7 * s); }
    private static void deck(Pen p, int x0, int x1) { p.stage(Stage.FRAME); for (int z = -EDGE; z <= EDGE; z += 6) p.box(Math.abs(z) == EDGE ? HULL : FRAME, 1, x0, DECK, z, x1, DECK, z); for (int x = x0; x <= x1; x += 6) p.box(FRAME, 3, x, DECK, 1 - EDGE, x, DECK, EDGE - 1); p.stage(Stage.GROUND).box(BASE, x0, DECK + 1, -EDGE, x1, DECK + 1, EDGE).stage(Stage.FRAME).box(FRAME, 1, x0, DECK + 1, -EDGE, x1, DECK + 1, -EDGE).box(FRAME, 1, x0, DECK + 1, EDGE, x1, DECK + 1, EDGE).stage(Stage.SHELL); }
    /** Two sections between two pairs of columns, from a on. */
    private static void span(Pen p, int a) {
        for (int s = -1; s < 2; s += 2) { box(p, a, a + SPAN - 1, s); column(p, a + 15, a + 17, s); p.stage(Stage.FRAME).box(FRAME, 1, a, 1, EDGE * s, a + 14, 1, EDGE * s); } deck(p, a, a + SPAN - 1); p.stage(Stage.FRAME).box(FRAME, 3, a + SPAN - 1, DECK + 1, -EDGE, a + SPAN - 1, DECK + 1, EDGE).stage(Stage.SHELL).box(HULL, a + SPAN - 1, DECK, -EDGE, a + SPAN - 1, DECK, EDGE);
        // wheels in square rings under the deck
        for (int j = 0; j < 2; j++) { int x = a + 3 + 8 * j; p.stage(Stage.MACHINE); for (int z = -1; z < 2; z++) p.walls3(z == 0 ? HULL : FRAME, x, WHEEL, 3, z, z); new Rotor("", x, WHEEL, -1, 2, 3, false).blocks(p); } p.box(HULL, a + 7, WHEEL - 1, -1, a + 7, WHEEL + 1, 1);
        // the portals with their rails, the racks, and the tanks beside the holes in the deck
        p.stage(Stage.FRAME); for (int x : new int[]{a - 1, a + 7, a + 15}) { p.stage(Stage.SHELL); for (int z : new int[]{-9, 3}) p.box(HULL, x, DECK + 2, z, x, RACK + 5, z); p.stage(Stage.FRAME).box(FRAME, 3, x, RACK + 6, -9, x, RACK + 6, 3).stage(Stage.FITTINGS).set(LAMP, x, RACK + 7, -9).stage(Stage.FRAME); }
        for (int j = 0; j < 2; j++) { int x = a + 3 + 8 * j, y = DECK + 2; p.clear(x - 2, DECK, -8, x + 2, DECK + 1, -4).stage(Stage.FRAME).walls(FRAME, x - 3, DECK + 1, -9, x + 3, DECK + 1, -3).stage(Stage.SHELL).walls(HULL, x - 3, y, -3, x + 3, y + 2, 3).stage(Stage.FRAME).walls(FRAME, x - 3, y + 2, -3, x + 3, y + 2, 3).stage(Stage.FITTINGS).box(WINDOW, x - 1, y, -3, x + 1, y + 1, -3);
            p.stage(Stage.MACHINE).box(FRAME, 1, x - 3, RACK + 6, -6, x + 3, RACK + 6, -6).box(COIL, 1, x - 1, RACK + 5, -7, x + 1, RACK + 5, -5).box(FRAME, 1, x - 1, RACK + 4, -7, x + 1, RACK + 4, -5).box(CAPTURE, x - 1, RACK, -7, x + 1, RACK + 3, -5); }
        // behind the tanks: pumps and a store for what was won
        p.stage(Stage.MACHINE).box(HULL, a + 1, DECK + 2, 6, a + 5, DECK + 4, 8).box(COIL, 1, a + 2, DECK + 2, 6, a + 4, DECK + 4, 7).box(HULL, a + 9, DECK + 2, 6, a + 13, DECK + 3, 8).stage(Stage.FRAME).walls(FRAME, a + 9, DECK + 3, 6, a + 13, DECK + 3, 8).stage(Stage.LINES).box(HULL, a + 3, DECK + 2, 4, a + 3, DECK + 2, 5).box(HULL, a + 11, DECK + 2, 4, a + 11, DECK + 2, 5).box(HULL, a + 6, DECK + 2, 7, a + 8, DECK + 2, 7);
        // the floats, folded
        for (int n = 0; n < FLOATS; n++) for (int w = -1; w < 2; w += 2) { int x = a + 1 + 4 * n, z = EDGE * w; p.stage(Stage.MACHINE).box(FRAME, 2, x, 1, z, x, 4, z).box(HULL, x - 1, 5, z, x + 1, 7, z + w); }
    }
    @Override protected void run(int l, View v, Pose p) {
        double open = v.open, c = v.clock; float waves = v.value[3];
        for (int k = 0; k <= l; k++) { double t = 0.4 + 0.4 * k, down = DROP * Way.HEAVY.of(Math.clamp((open - t) / 5, 0, 1)); for (int i = 2 * k; i < 2 * k + 2; i++) { rotor(i).spin(p, v.angle[2] * ((i & 1) == 0 ? 1 : -1)); p.more("stem" + i).scale(1, (float) (0.45 + 2.05 * Math.clamp(open / 0.4, 0, 1) + down), 1); rack(v, p, i, t); }
            for (int n = 0; n < FLOATS; n++) { double down2 = Way.HEAVY.of(Math.clamp((open - t - 0.6 - 0.2 * n) / 2.6, 0, 1)); for (int s = -1; s < 2; s += 2) { double ph = c * 1.35 - floatAt(k, n) * 0.33 + (s > 0 ? 1.7 : 0), a = down2 >= 1 ? 0.035 * Math.sin(ph * 0.9) + waves * (0.17 * Math.sin(ph) + 0.06 * Math.sin(ph * 2.3 + n)) : 0; p.more("float" + k + "/" + n + "/" + s).rotateX((float) a * -s); } } }
        float up = v.value[4]; for (int q = 0; q < 3; q++) { double on = Math.clamp(up * 3.2 - q, 0.001, 1), beat = 0.9 + 0.1 * Math.sin(c * 2.2 - q * 1.4); p.more("glow" + q).scale(on < 0.01 ? 0.001f : 1, (float) (on * beat), on < 0.01 ? 0.001f : 1); } p.glow(1, v.value[1]); p.glow(3, 1); p.glow(5, 1);
    }
    private void rack(View v, Pose p, int i, double t) {
        int o = 5 + 4 * i; double drop = DEEP * Way.HEAVY.of(Math.clamp(v.value[o], 0, 1)), over = OVER * Way.HEAVY.of(Math.clamp(v.value[o + 1], 0, 1)), dip = (DIP - 0.2) * Way.HEAVY.of(Math.clamp(v.value[o + 2], 0, 1)), down = drop + dip; p.more("trolley" + i).translate(0, 0, (float) over); p.more("rack" + i).translate(0, (float) -down, 0); p.more("rods" + i).scale(1, (float) Math.max(0.02, down + 0.3), 1);
        double full = Math.clamp((v.open - t) / 2, 0, 1); p.more("tank" + i).translate(0, (float) (full * 2.1), 0); boolean wash = v.value[o + 3] > 0.01; p.more("bath" + i).scale(wash ? 1 : 0.001f, 1, wash ? 1 : 0.001f).translate(0, wash ? -0.37f + 0.03f * (float) Math.sin(v.clock * 3 + i) : -1, 0); boolean wet = v.value[o + 1] > 0.02 && v.value[o + 1] < 0.98; double fall = v.clock * 1.4; fall -= Math.floor(fall); p.more("drip" + i).translate(0, wet ? (float) (-0.8 - 4 * fall * fall) : 0, 0);
    }
}
