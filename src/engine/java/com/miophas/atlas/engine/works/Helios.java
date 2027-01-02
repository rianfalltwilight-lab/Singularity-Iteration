// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import com.miophas.atlas.engine.geom.Draw;
import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.geom.Mat;
import com.miophas.atlas.engine.geom.Stage;
import com.miophas.atlas.engine.plant.Plant;
import com.miophas.atlas.engine.plant.StarPlant;
import java.util.List;
import org.joml.Matrix4f;

/**
 * HELIOS. A basin that faces the star from below, twelve arms that close around it like a bud, a needle that feeds it, and round the
 * foot of it a ring: four turbine halls, the gate with the control room, the switchyard, and the tanks.
 *
 * <p>Every dimension follows from the star: middle 50 blocks above the ground, radius 13 when it runs. The inner face of basin and arms
 * is a sphere of radius {@value #FACE}: there the light of the star is as strong as tungsten and the cells can bear.
 */
public final class Helios implements Work {
    public static final float MIDDLE = 50, RADIUS = 13, FACE = 36;
    private static final float HINGE_R = 34.5f, HINGE_Y = 31.5f, FOOT_R = 50, FOOT_Y = 17, OPEN = (float) Math.toRadians(41), D = (float) (Math.PI / 180);
    /** Where a strut takes hold of an arm, from the hinge. */
    private static final float GRIP_X = 42.6f * sin(84) - HINGE_R, GRIP_Y = MIDDLE - 42.6f * cos(84) - HINGE_Y;
    private static final int BAYS = 13;
    private static final float FROM = 64, TO = 165;

    @Override public String id() { return "helios"; }
    @Override public Plant plant(int layout) { return new StarPlant(); }
    private static float sin(double deg) { return (float) Math.sin(Math.toRadians(deg)); }
    private static float cos(double deg) { return (float) Math.cos(Math.toRadians(deg)); }
    /** Azimuth of arm {@code i}: none stands before the gate. */
    public static float arm(int i) { return 15 + 30 * i; }
    /** The angles from straight down of the two emitters of arm {@code i}; neighbours are set apart, so the whole sphere is covered. */
    public static float[] emitters(int i) { return (i & 1) == 0 ? new float[]{92, 136} : new float[]{108, 152}; }

    @Override public Drawing draw(int layout, int detail, boolean seen) {
        var b = Drawing.builder(detail, seen);
        b.zone("core", Helios::ground).zone("core", Helios::basin).zone("core", Helios::gate);
        b.zone("arms", false, List.of("core"), Helios::buttresses);
        for (int i = 0; i < 4; i++) { float p = 45 + 90 * i; b.zone("hall/" + i, true, List.of("core"), d -> hall(d, p)); }
        b.zone("yard", false, List.of("core"), Helios::yard);
        b.zone("tanks", false, List.of("core"), Helios::tanks);
        for (int i = 0; i < 12; i++) {
            int k = i; var turn = new Matrix4f().rotationY(arm(i) * D);
            b.joint("arm/" + i, null, "arms", new Matrix4f(turn).translate(HINGE_R, HINGE_Y, 0), d -> petal(d, emitters(k)));
            b.joint("strut/" + i, null, "arms", new Matrix4f(turn).translate(FOOT_R, FOOT_Y, 0), d -> {
                d.mat(FRAME).bar(0, 0, -0.9f, 0, 0, 0.9f, 1.1f, 12).mat(SHELL).bar(0, 0.6f, 0, 0, 17, 0, 0.95f, 12).mat(STEEL).bar(0, 17, 0, 0, 18, 0, 1.15f, 12).mat(FRAME).bar(0, 5, 0, 0, 5.6f, 0, 1.1f, 12).bar(0, 11, 0, 0, 11.6f, 0, 1.1f, 12);
                d.mat(COPPER).bar(1.15f, 1.5f, 0, 1.15f, 16.5f, 0, 0.16f, 6);
            });
            b.joint("rod/" + i, "strut/" + i, "arms", new Matrix4f(), d -> d.mat(STEEL).bar(0, -16.5f, 0, 0, -0.9f, 0, 0.62f, 12).mat(AMBER).bar(0, -2, 0, 0, -1.2f, 0, 0.7f, 12).mat(FRAME).bar(0, 0, -1, 0, 0, 1, 1, 12));
            b.joint("wheel/" + i, null, "core", new Matrix4f().rotationY(30 * i * D).translate(39.5f, 1.4f, 0), d -> {
                d.mat(STEEL).bar(0, 0, 0, 0, 5.6f, 0, 0.4f, 8).mat(FRAME).bar(0, 0.5f, 0, 0, 5, 0, 2.35f, 18).mat(COPPER).bar(0, 1.6f, 0, 0, 1.9f, 0, 2.42f, 18).bar(0, 3.6f, 0, 0, 3.9f, 0, 2.42f, 18);
                d.mat(AMBER).box(2.3f, 0.9f, -0.35f, 2.45f, 4.6f, 0.35f);
            });
        }
        for (int i = 0; i < 4; i++) { float p = 45 + 90 * i; var turn = new Matrix4f().rotationY(p * D);
            b.joint("rotor/" + i, null, "hall/" + i, new Matrix4f(turn).translate(60, 5, 0), Helios::rotor);
            for (int k = 0; k < 4; k++) b.joint("fan/" + i + "/" + k, null, "hall/" + i, new Matrix4f().rotationY((p - 19.5f + 13 * k) * D).translate(60, 14.9f, 0), d -> {
                d.mat(FRAME).bar(0, -0.5f, 0, 0, 0.5f, 0, 0.7f, 10).mat(SHELL); d.around(7, 0, q -> d.tilt(0.42f, 0, () -> d.box(0.6f, -0.05f, -0.55f, 4.2f, 0.06f, 0.55f)));
            });
        }
        // the needle: three tubes in one another
        b.joint("needle/0", null, "core", new Matrix4f().translation(0, 5, 0), d -> d.mat(SHELL).bar(0, 0, 0, 0, 12, 0, 1.5f, 1.35f, 16).mat(FRAME).ring(1.3f, 1.75f, 11.4f, 12.1f, 16));
        b.joint("needle/1", "needle/0", "core", new Matrix4f(), d -> d.mat(STEEL).bar(0, 0, 0, 0, 12, 0, 1.05f, 0.95f, 14).mat(COPPER).ring(0.9f, 1.15f, 11.3f, 12, 14));
        b.joint("needle/2", "needle/1", "core", new Matrix4f(), d -> d.mat(GOLD).bar(0, 0, 0, 0, 10.5f, 0, 0.7f, 0.5f, 12).bar(0, 10.5f, 0, 0, 12.6f, 0, 0.5f, 0.08f, 12).mat(LENS).bar(0, 10.1f, 0, 0, 10.5f, 0, 0.62f, 12));
        b.spot("console", "core", 0, 36, 52.5f, 0, 0, -1).spot("table", "core", 0, 36, 58.5f, 0, 1, 0); b.spot("star", "core", 0, MIDDLE, 0, 0, 1, 0).spot("core", "core", 0.5f, 1.5f, 67.5f, 0, 0, 1);
        for (int i = -2; i < 3; i++) if (i != 0) b.spot("port", "yard", i * 3 + 0.5f, 1.5f, -67.5f, 0, 0, -1);
        b.spot("supply", "tanks", 67.5f, 1.5f, 0.5f, 1, 0, 0).spot("supply", "tanks", -67.5f, 1.5f, 0.5f, -1, 0, 0);
        b.room(-69, 0, -69, 69, 96, 69);
        return b.build();
    }

    // ------------------------------------------------------------------ the ground

    private static void ground(Draw d) {
        d.stage(Stage.GROUND).mat(CONCRETE);
        // one slab, in 24 pours, one block thick: nothing has to be dug
        d.around(24, 0, i -> d.piece(Stage.GROUND, () -> d.sector(-7.5f * D, 7.5f * D, 30, 68.5f, -1, 0, 96)));
        d.piece(Stage.GROUND, () -> d.lathe(72, 0, -1, 30, -1, 30, 0, 0, 0));
        // a kerb with a line of light, and the plinth on which everything stands
        d.around(24, 0, i -> { d.mat(FRAME).sector(-7.5f * D, 7.5f * D, 67.2f, 68.5f, 0, 0.5f, 96); d.mat(LAMP).sector(-7.1f * D, 7.1f * D, 68.45f, 68.56f, 0.12f, 0.3f, 96); });
        // the silo of the needle
        d.stage(Stage.FRAME).mat(CONCRETE).piece(Stage.FRAME, () -> d.lathe(36, 3, 0, 9, 0, 9, 1.5f, 6.5f, 4, 6.5f, 12.5f, 3, 12.5f));
        d.mat(FRAME); d.around(12, 0, i -> d.piece(Stage.FRAME, () -> d.prism(0, 12, 9.6f, -0.5f, 6.3f, -0.5f, 6.3f, 0.5f, 9.6f, 0.5f)));
        d.mat(LAMP).ring(6.5f, 6.62f, 8, 8.3f, 36);
        // flywheels below the rim of the basin, each in its own case with a window to the outside
        d.around(12, 0, i -> d.at(39.5f, 0, 0, () -> {
            d.stage(Stage.MACHINE).mat(CONCRETE).piece(Stage.MACHINE, () -> d.lathe(18, 0, 0, 3.6f, 0, 3.6f, 1, 0, 1));
            d.mat(SHELL).piece(Stage.MACHINE, () -> { d.sector(52 * D, 308 * D, 2.8f, 3.3f, 1, 6.6f, 18); d.mat(FRAME); d.ring(2.7f, 3.45f, 1, 1.4f, 18); d.ring(2.7f, 3.45f, 6.2f, 6.7f, 18); });
            d.mat(SHELL).piece(Stage.MACHINE, () -> d.lathe(18, 0, 6.7f, 3.2f, 6.7f, 3.2f, 7, 1.2f, 7.6f, 0, 7.6f));
            d.solid(false).mat(GLASS).sector(-52 * D, 52 * D, 3.05f, 3.15f, 1.4f, 6.2f, 18).mat(LAMP).sector(-50 * D, 50 * D, 2.95f, 3.1f, 1.4f, 1.6f, 18).solid(true);
        }));
        // the ring line that joins the flywheels to the switchyard
        d.stage(Stage.LINES).mat(COPPER); d.solid(false).ring(43.4f, 43.9f, 0.6f, 1, 72).ring(43.4f, 43.9f, 1.3f, 1.7f, 72).solid(true);
    }

    // ------------------------------------------------------------------ the basin

    private static float[] arc(float from, float to, int n, float r0, float r1) {
        float[] o = new float[4 * (n + 1)];
        for (int i = 0; i <= n; i++) {
            float a = from + (to - from) * i / n, e = to - (to - from) * i / n;
            o[2 * i] = r0 * sin(e); o[2 * i + 1] = MIDDLE - r0 * cos(e); o[2 * (n + 1 + i)] = r1 * sin(a); o[2 * (n + 1 + i) + 1] = MIDDLE - r1 * cos(a);
        }
        return o;
    }

    private static void basin(Draw d) {
        // 24 segments of a dish: a silver back, a graphite frame between them, and inside the tubes that take the heat
        for (int ring = 0; ring < 4; ring++) { float a = 7 + 12.5f * ring, e = a + 12.5f; boolean last = ring == 3;
            d.around(24, 0, i -> {
                d.mat(SHELL).piece(Stage.SHELL, () -> d.turned(-7.1f * D, 7.1f * D, 48, arc(a + 0.25f, e - 0.25f, 2, FACE + 0.9f, FACE + 2.4f)));
                d.mat(GOLD).piece(Stage.MACHINE, () -> d.turned(-7.3f * D, 7.3f * D, 48, arc(a + 0.1f, e - 0.1f, 2, FACE, FACE + 0.5f)));
            });
            d.mat(FRAME).piece(Stage.FRAME, () -> d.lathe(48, arc(a, e, 2, FACE + 0.5f, FACE + 1.6f)));
        }
        d.solid(false);
        for (float a = 9; a < 57; a += 2.4f) { float q = a; d.stage(Stage.MACHINE).mat(HOT).lathe(72, arc(q, q + 0.9f, 1, FACE - 0.35f, FACE + 0.1f)); }
        d.solid(true);
        // ribs behind the dish and the ring at its edge
        d.mat(FRAME); d.around(24, 7.5f * D, i -> d.piece(Stage.FRAME, () -> { for (int k = 0; k < 6; k++) { float a = 12 + 7.4f * k, e = a + 7.4f, t = 4.6f - 0.25f * k; d.loft(null, rib(a, t, 0.35f), rib(e, t - 0.25f, 0.35f)); } }));
        d.mat(FRAME).piece(Stage.FRAME, () -> d.lathe(72, 30.2f, 30.4f, 33.2f, 28.4f, 36.2f, 28.4f, 36.2f, 30, 33.4f, 31.2f, 30.9f, 31.2f));
        d.mat(AMBER).solid(false).ring(33, 33.3f, 31.15f, 31.3f, 72).solid(true);
        // the walk round the edge
        d.around(24, 0, i -> d.mat(DECK).piece(Stage.FITTINGS, () -> d.sector(-7.5f * D, 7.5f * D, 36.2f, 40, 29.5f, 30, 72)));
        d.mat(FRAME); d.around(24, 0, i -> d.loft(null, new float[]{36, 28.4f, -0.2f, 36, 28.4f, 0.2f, 36, 29.5f, 0.2f, 36, 29.5f, -0.2f}, new float[]{39.8f, 29.2f, -0.2f, 39.8f, 29.2f, 0.2f, 39.8f, 29.5f, 0.2f, 39.8f, 29.5f, -0.2f}));
        float[] rim = new float[25 * 3]; for (int i = 0; i <= 24; i++) { float p = 277.5f + 345f / 24 * i; rim[3 * i] = 39.8f * cos(p); rim[3 * i + 1] = 30; rim[3 * i + 2] = -39.8f * sin(p); } d.rail(rim);
        d.solid(false).mat(LAMP).ring(39.95f, 40.05f, 29.6f, 29.8f, 72).solid(true);
        // twelve legs: from the foot of each buttress to the dish
        for (int i = 0; i < 12; i++) d.turn(arm(i) * D, () -> { d.mat(FRAME).piece(Stage.FRAME, () -> d.loft(null, foot(45, 0, 1.5f, 1.1f), foot(38, 14, 1.1f, 0.9f), foot(31.5f, 26, 0.9f, 0.8f)));
            d.mat(CONCRETE).stage(Stage.GROUND).bevel(43, 0, -2, 47.5f, 1, 2, 0.2f); });
        // headers: eight tubes that carry the heat to the halls
        d.mat(FRAME).stage(Stage.LINES).solid(false).lathe(72, 28.2f, 20.6f, 29.8f, 20.6f, 29.8f, 22.2f, 28.2f, 22.2f).solid(true);
        // the way up: a stair tower; at 30 blocks to the walk, at 35 into the control room
        d.at(0, 0, 45, () -> {
            d.mat(FRAME).stage(Stage.FRAME); for (int s = 0; s < 4; s++) { float x = (s & 1) == 0 ? -4 : 4, z = (s & 2) == 0 ? -2.6f : 2.6f; d.bevel(x - 0.3f, 0, z - 0.3f, x + 0.3f, 36, z + 0.3f, 0.1f); }
            for (int f = 0; f < 7; f++) { float y = 5 * f; boolean odd = (f & 1) == 1; float z = odd ? 1.3f : -1.3f, s = odd ? 1 : -1;
                d.stairs(s * 2.5f, y, z, -s * 2.5f, y + 5, z, 2.2f); d.mat(DECK).stage(Stage.FITTINGS).box(Math.min(-s * 2.5f, -s * 4), y + 4.5f, -2.5f, Math.max(-s * 2.5f, -s * 4), y + 5, 2.5f); d.rail(-s * 3.9f, y + 5, -2.4f, -s * 3.9f, y + 5, 2.4f);
                d.mat(LAMP).solid(false).box(-s * 3.95f - 0.06f, y + 3, -0.5f, -s * 3.95f + 0.06f, y + 4, 0.5f).solid(true); }
            d.mat(DECK).stage(Stage.FITTINGS).box(-4, 29.5f, -5.5f, -2.5f, 30, -2.5f).box(2.5f, 34.5f, 2.5f, 4, 35, 4.2f);
        });
    }
    private static float[] rib(float a, float depth, float half) { float i = FACE + 1.5f, o = FACE + depth; return new float[]{i * sin(a), MIDDLE - i * cos(a), half, i * sin(a), MIDDLE - i * cos(a), -half, o * sin(a), MIDDLE - o * cos(a), -half, o * sin(a), MIDDLE - o * cos(a), half}; }
    private static float[] foot(float r, float y, float half, float deep) { return new float[]{r - deep, y, -half, r - deep, y, half, r + deep, y, half, r + deep, y, -half}; }

    // ------------------------------------------------------------------ the arms

    private static void buttresses(Draw d) {
        for (int i = 0; i < 12; i++) d.turn(arm(i) * D, () -> {
            d.mat(CONCRETE).piece(Stage.GROUND, () -> d.bevel(46.5f, 0, -2.6f, 53.5f, 1.5f, 2.6f, 0.3f));
            // two cheeks that carry the foot of the strut, and a silver nose
            d.mat(FRAME); for (int s = -1; s < 2; s += 2) { float z0 = s < 0 ? -2.1f : 1.3f, z1 = s < 0 ? -1.3f : 2.1f;
                d.piece(Stage.FRAME, () -> d.with(new Matrix4f().rotationX((float) (Math.PI / 2)), () -> d.prism(z0, z1, 46.8f, -1.5f, 53, -1.5f, 51.8f, -18.2f, 48.4f, -18.2f))); }
            d.mat(SHELL).piece(Stage.SHELL, () -> d.loft(null, foot2(1.5f, 52.9f, 53.5f, 1.35f), foot2(14, 51.95f, 52.5f, 1.25f)));
            d.mat(SHELL).piece(Stage.SHELL, () -> d.loft(null, foot2(1.5f, 46.4f, 47, 1.35f), foot2(14, 47.7f, 48.2f, 1.25f)));
            d.mat(STEEL).stage(Stage.MACHINE).bar(FOOT_R, FOOT_Y, -2.5f, FOOT_R, FOOT_Y, 2.5f, 0.7f, 12);
            d.mat(LAMP).solid(false).box(53.5f, 2.5f, -0.12f, 53.62f, 8, 0.12f).solid(true).mat(AMBER).solid(false).box(51.2f, 18.2f, -2.1f, 51.8f, 18.35f, -1.3f).box(51.2f, 18.2f, 1.3f, 51.8f, 18.35f, 2.1f).solid(true);
            // the bearing of the arm on the ring of the basin
            d.mat(FRAME); for (int s = -1; s < 2; s += 2) { float z0 = s < 0 ? -3.5f : 2.7f, z1 = s < 0 ? -2.7f : 3.5f;
                d.piece(Stage.FRAME, () -> d.with(new Matrix4f().rotationX((float) (Math.PI / 2)), () -> d.prism(z0, z1, 32.4f, -30.6f, 36.1f, -29.9f, 35.7f, -32.4f, 34.5f, -33, 33.3f, -32.4f))); }
            d.mat(STEEL).stage(Stage.MACHINE).bar(HINGE_R, HINGE_Y, -3.7f, HINGE_R, HINGE_Y, 3.7f, 0.55f, 12);
        });
    }
    private static float[] foot2(float y, float r0, float r1, float half) { return new float[]{r0, y, -half, r0, y, half, r1, y, half, r1, y, -half}; }

    private static float half(float a) { float t = (a - FROM) / (TO - FROM); return 2.5f + 3.1f * (float) Math.pow(Math.sin(Math.PI * Math.min(1, t * 1.15 + 0.02)), 0.9) * (1 - 0.35f * t) - 1.1f * t; }
    /** A section of an arm at angle {@code a} from straight down, seen from the hinge. */
    private static float[] cut(float a, float in, float out, float wide, float narrow) {
        float s = sin(a), c = cos(a), xi = in * s - HINGE_R, yi = MIDDLE - in * c - HINGE_Y, xo = out * s - HINGE_R, yo = MIDDLE - out * c - HINGE_Y;
        return new float[]{xi, yi, wide, xi, yi, -wide, xo, yo, -narrow, xo, yo, narrow};
    }

    private static void petal(Draw d, float[] emitters) {
        float step = (TO - FROM) / BAYS;
        // the girder: graphite, all in one, seen in the gaps between the plates
        float[][] core = new float[BAYS + 1][]; for (int i = 0; i <= BAYS; i++) { float a = FROM + step * i, w = half(a); core[i] = cut(a, FACE + 1.1f, FACE + 4.2f - 1.4f * i / BAYS, w * 0.86f, w * 0.42f); }
        d.mat(FRAME).loft(null, core);
        // the root: a fork on the hinge
        d.mat(FRAME).loft(null, cut(61.5f, FACE + 1.9f, FACE + 3.8f, 2.5f, 2.5f), core[0]).bar(0, 0, -2.6f, 0, 0, 2.6f, 1.25f, 14); d.mat(STEEL).bar(0, 0, -2.68f, 0, 0, 2.68f, 0.7f, 12);
        for (int i = 0; i < BAYS; i++) {
            float a = FROM + step * i + 0.35f, e = FROM + step * (i + 1) - 0.35f, w0 = half(a), w1 = half(e), o0 = FACE + 4.7f - 1.4f * (a - FROM) / (TO - FROM), o1 = FACE + 4.7f - 1.4f * (e - FROM) / (TO - FROM);
            // silver plates on the back and the flanks
            d.mat(SHELL).loft(null, cut(a, o0 - 0.5f, o0, w0 * 0.5f, w0 * 0.44f), cut(e, o1 - 0.5f, o1, w1 * 0.5f, w1 * 0.44f));
            for (int s = -1; s < 2; s += 2) d.loft(null, flank(a, s, w0, o0), flank(e, s, w1, o1));
            // inside: two fields of cells on each bay in a gold frame, tilted a little towards each other like a roof
            d.mat(GOLD).loft(null, cut(a, FACE + 0.5f, FACE + 1.15f, w0, w0), cut(e, FACE + 0.5f, FACE + 1.15f, w1, w1));
            float m = (a + e) / 2, g = 0.28f; boolean here = false; for (float q : emitters) here |= q > FROM + step * i && q < FROM + step * (i + 1);
            if (!here) for (int s = -1; s < 2; s += 2) { float u0 = s * 0.18f, u1 = s; d.mat(CELL); d.loft(null, field(a + g, FACE + 0.35f, FACE + 0.55f, u0, u1 * (w0 - 0.3f), s), field(m - 0.12f, FACE + 0.35f, FACE + 0.55f, u0, u1 * ((w0 + w1) / 2 - 0.3f), s)).loft(null, field(m + 0.12f, FACE + 0.35f, FACE + 0.55f, u0, u1 * ((w0 + w1) / 2 - 0.3f), s), field(e - g, FACE + 0.35f, FACE + 0.55f, u0, u1 * (w1 - 0.3f), s)); }
            if (d.detail > 0) { d.mat(FRAME).loft(null, cut(m - 0.5f, o0 - 0.1f, o0 + 0.45f, 0.35f, 0.25f), cut(m + 0.5f, o0 - 0.1f, o0 + 0.45f, 0.35f, 0.25f)); }
        }
        // a cable duct and a line of light along the back
        for (int i = 0; i < BAYS * 2; i++) { float a = FROM + 3 + (TO - FROM - 5) * i / (BAYS * 2), e = FROM + 3 + (TO - FROM - 5) * (i + 1) / (BAYS * 2), o0 = FACE + 4.75f - 1.4f * (a - FROM) / (TO - FROM), o1 = FACE + 4.75f - 1.4f * (e - FROM) / (TO - FROM);
            d.mat(LAMP).loft(null, cut(a, o0 - 0.1f, o0 + 0.05f, 0.1f, 0.1f), cut(e, o1 - 0.1f, o1 + 0.05f, 0.1f, 0.1f)); }
        // emitters: a barrel that looks exactly at the middle
        for (float q : emitters) { float s = sin(q), c = cos(q); float[] r = {FACE - 1.2f, FACE - 0.9f, FACE + 0.6f, FACE + 3, FACE + 5.2f};
            java.util.function.BiConsumer<float[], Mat> tube = (t, mat) -> d.mat(mat).bar(t[0] * s - HINGE_R, MIDDLE - t[0] * c - HINGE_Y, 0, t[1] * s - HINGE_R, MIDDLE - t[1] * c - HINGE_Y, 0, t[2], t[3], 16);
            tube.accept(new float[]{r[1], r[2] + 0.4f, 1.15f, 1.5f}, SHELL); tube.accept(new float[]{r[0], r[1], 1, 1.15f}, FRAME); tube.accept(new float[]{r[0] - 0.06f, r[0] + 0.1f, 0.8f, 0.8f}, LENS);
            tube.accept(new float[]{r[2] + 0.3f, r[2] + 0.7f, 1.75f, 1.75f}, COPPER); tube.accept(new float[]{r[3], r[4], 1.15f, 0.8f}, FRAME); tube.accept(new float[]{r[4], r[4] + 0.3f, 0.5f, 0.5f}, AMBER); }
        // the eye for the strut, and the tip with its latch
        d.mat(FRAME).bar(GRIP_X, GRIP_Y, -1.5f, GRIP_X, GRIP_Y, -1, 1.2f, 12).bar(GRIP_X, GRIP_Y, 1, GRIP_X, GRIP_Y, 1.5f, 1.2f, 12); d.mat(STEEL).bar(GRIP_X, GRIP_Y, -1.6f, GRIP_X, GRIP_Y, 1.6f, 0.45f, 10);
        d.mat(AMBER).loft(null, cut(TO, FACE + 0.9f, FACE + 3, half(TO) * 0.9f, half(TO) * 0.7f), cut(TO + 0.7f, FACE + 0.9f, FACE + 3, half(TO) * 0.9f, half(TO) * 0.7f));
        d.mat(FRAME).loft(null, cut(TO + 0.7f, FACE + 1.1f, FACE + 2.8f, half(TO) * 0.8f, half(TO) * 0.6f), cut(TO + 3, FACE + 1.5f, FACE + 2.4f, half(TO) * 0.5f, half(TO) * 0.4f));
    }
    private static float[] flank(float a, int s, float w, float out) {
        float n = sin(a), c = cos(a), i0 = FACE + 1.25f, o0 = out - 0.55f, t = 0.28f; float[] p = {i0, w * 0.98f, o0, w * 0.56f, o0, w * 0.56f - t, i0, w * 0.98f - t}; float[] o = new float[12];
        for (int k = 0; k < 4; k++) { int q = s > 0 ? k : 3 - k; o[3 * k] = p[2 * q] * n - HINGE_R; o[3 * k + 1] = MIDDLE - p[2 * q] * c - HINGE_Y; o[3 * k + 2] = s * p[2 * q + 1]; }
        // the same way round as cut(): inner edge, then outwards
        return new float[]{o[9], o[10], o[11], o[6], o[7], o[8], o[3], o[4], o[5], o[0], o[1], o[2]};
    }
    private static float[] field(float a, float in, float out, float u0, float u1, int s) {
        float n = sin(a), c = cos(a), lo = Math.min(u0, u1), hi = Math.max(u0, u1), lift = 0.25f, l = s < 0 ? 0 : lift, h = s < 0 ? lift : 0;
        // the outer edge lies a little closer to the star
        float il = in - (s < 0 ? lift : 0), ih = in - (s > 0 ? lift : 0);
        return new float[]{ih * n - HINGE_R, MIDDLE - ih * c - HINGE_Y, hi, il * n - HINGE_R, MIDDLE - il * c - HINGE_Y, lo, out * n - HINGE_R, MIDDLE - out * c - HINGE_Y, lo, out * n - HINGE_R, MIDDLE - out * c - HINGE_Y, hi};
    }

    // ------------------------------------------------------------------ the ring at the foot

    /** A hall: glass to the outside, so that everybody who walks by sees the shaft turn. */
    private static void hall(Draw d, float p) {
        float a = (p - 26.5f) * D, e = (p + 26.5f) * D;
        d.mat(DECK).piece(Stage.FRAME, () -> d.sector(a, e, 53.8f, 66.6f, 0, 0.5f, 72));
        for (int i = 0; i <= 8; i++) { float q = p - 26.5f + 53f * i / 8; d.turn(q * D, () -> { // frames
            d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(65.8f, 0.5f, -0.35f, 66.7f, 11, 0.35f, 0.12f)); d.piece(Stage.FRAME, () -> d.bevel(53.8f, 0.5f, -0.35f, 54.7f, 13.5f, 0.35f, 0.12f));
            d.piece(Stage.FRAME, () -> d.loft(null, new float[]{54, 12.7f, -0.3f, 54, 12.7f, 0.3f, 54, 13.7f, 0.3f, 54, 13.7f, -0.3f}, new float[]{66.6f, 10.2f, -0.3f, 66.6f, 10.2f, 0.3f, 66.6f, 11.2f, 0.3f, 66.6f, 11.2f, -0.3f})); }); }
        for (int i = 0; i < 8; i++) { float q0 = (p - 26.5f + 53f * i / 8 + 0.35f) * D, q1 = (p - 26.5f + 53f * (i + 1) / 8 - 0.35f) * D; boolean door = i == 0 || i == 7;
            d.mat(SHELL).piece(Stage.SHELL, () -> d.sector(q0, q1, 54, 54.5f, 0.5f, 12.7f, 72));
            if (!door) { d.mat(FRAME).piece(Stage.SHELL, () -> d.sector(q0, q1, 66, 66.5f, 0.5f, 1.5f, 72)); d.mat(GLASS).piece(Stage.SHELL, () -> d.sector(q0, q1, 66.1f, 66.3f, 1.5f, 9.4f, 72)); }
            else d.mat(GLASS).piece(Stage.SHELL, () -> d.sector(q0, q1, 66.1f, 66.3f, 4.5f, 9.4f, 72));
            d.mat(SHELL).piece(Stage.SHELL, () -> d.sector(q0, q1, 65.9f, 66.9f, 9.4f, 11.3f, 72));
            d.solid(false).mat(LAMP).sector(q0, q1, 65.4f, 65.6f, 9.5f, 9.7f, 72).sector(q0, q1, 54.5f, 54.7f, 11, 11.25f, 72).solid(true);
            // the roof in sloping plates, with an opening for each pair of fans
            d.mat(SHELL).piece(Stage.SHELL, () -> d.turned(q0, q1, 72, 54, 13.7f, 55.4f, 13.5f, 55.4f, 14, 54, 14.2f).turned(q0, q1, 72, 64.9f, 11.55f, 67.2f, 11.1f, 67.2f, 11.6f, 64.9f, 12.05f)); }
        d.mat(SHELL).piece(Stage.SHELL, () -> d.sector(a, e, 54.5f, 65.6f, 13, 13.3f, 72));
        for (float q : new float[]{p - 26.5f, p + 26.5f}) d.turn(q * D, () -> d.mat(SHELL).piece(Stage.SHELL, () -> d.box(54.5f, 0.5f, -0.25f, 58, 12.6f, 0.25f).box(61, 0.5f, -0.25f, 66, 10.6f, 0.25f).box(58, 4.5f, -0.25f, 61, 11.5f, 0.25f)));
        // fans: four wide ducts on the roof throw out the heat that no turbine can use
        for (int k = 0; k < 4; k++) d.turn((p - 19.5f + 13 * k) * D, () -> d.at(60, 0, 0, () -> { d.mat(SHELL).piece(Stage.MACHINE, () -> d.lathe(24, 4.5f, 13.3f, 5.2f, 13.3f, 4.9f, 16, 4.4f, 16)); d.mat(FRAME).solid(false); d.ring(4.3f, 5, 15.9f, 16.2f, 24); d.box(-4.5f, 14, -0.15f, 4.5f, 14.3f, 0.15f).box(-0.15f, 14, -4.5f, 0.15f, 14.3f, 4.5f).solid(true); }));
        // the train: high pressure, low pressure, generator, on one shaft across the radius
        d.turn(p * D, () -> d.at(60, 0, 0, () -> {
            d.mat(CONCRETE).piece(Stage.MACHINE, () -> d.bevel(-3.2f, 0.5f, -13, 3.2f, 1.8f, 13, 0.2f));
            d.mat(FRAME); for (float z : new float[]{-12, -4.6f, 3.4f, 12}) d.piece(Stage.MACHINE, () -> { d.bevel(-1.6f, 1.8f, z - 0.6f, 1.6f, 4.4f, z + 0.6f, 0.15f); tube(d, z - 0.5f, z + 0.5f, 1.25f, 1.25f, 12); });
            casing(d, -11.2f, -5.4f, 2.1f, 3, 5); casing(d, -3.8f, 2.6f, 3.2f, 2.3f, 6);
            d.mat(SHELL).piece(Stage.MACHINE, () -> tube(d, 4.2f, 11.2f, 2.75f, 2.75f, 20)); d.mat(COPPER).piece(Stage.MACHINE, () -> { tube(d, 4.9f, 5.3f, 2.9f, 2.9f, 20); tube(d, 10.1f, 10.5f, 2.9f, 2.9f, 20); });
            d.mat(FRAME).stage(Stage.MACHINE).bevel(-2.2f, 1.8f, 4.4f, 2.2f, 3.2f, 11, 0.15f);
            d.mat(FRAME).pipe(0.9f, 12, -6, 11.5f, -8.3f, -3, 9, -8.3f, -1.5f, 6.6f, -8.3f); d.pipe(1.1f, 12, -6, 11.5f, -0.6f, -3, 9.4f, -0.6f, -1.8f, 7.6f, -0.6f);
            d.mat(COPPER).pipe(0.25f, 8, 1.6f, 7.4f, 7, 1.6f, 9, 7, 5.6f, 9, 7).pipe(0.25f, 8, 1.6f, 7.4f, 8, 1.6f, 9.6f, 8, 5.6f, 9.6f, 8).pipe(0.25f, 8, 1.6f, 7.4f, 9, 1.6f, 10.2f, 9, 5.6f, 10.2f, 9);
            d.mat(DECK).stage(Stage.FITTINGS).box(3.4f, 2.5f, -12, 5, 3, 12); d.rail(4.9f, 3, -12, 4.9f, 3, 12);
        }));
        // two tubes from the basin over the heads of those who walk below
        for (float q : new float[]{p - 8, p + 8}) d.turn(q * D, () -> { d.mat(SHELL).pipe(1.05f, 14, 29, 21.4f, 0, 36, 24, 0, 42, 22, 0, 46, 16.5f, 0, 54, 12, 0); d.mat(FRAME).piece(Stage.LINES, () -> d.bar(41.5f, 0, 0, 41.5f, 21.2f, 0, 0.35f, 8)); });
    }
    private static void tube(Draw d, float z0, float z1, float r0, float r1, int n) { d.bar(0, 5, z0, 0, 5, z1, r0, r1, n); }

    /** A turbine case, open on the side of the glass wall: the blades are the thing to see. */
    private static void casing(Draw d, float z0, float z1, float r0, float r1, int stages) {
        d.piece(Stage.MACHINE, () -> d.with(new Matrix4f().translation(0, 5, z0).rotateX((float) (Math.PI / 2)), () -> { // now y runs along the shaft, x stays outward, and z points down
            float l = z1 - z0, t = 0.35f; d.mat(SHELL).turned(62 * D, 298 * D, 24, r0, 0, r0 + t, 0, r1 + t, l, r1, l);
            d.mat(FRAME).turned(55 * D, 305 * D, 24, 0.9f, 0, r0 + 0.6f, 0, r0 + 0.6f, 0.35f, 0.9f, 0.35f).turned(55 * D, 305 * D, 24, 0.9f, l - 0.35f, r1 + 0.6f, l - 0.35f, r1 + 0.6f, l, 0.9f, l);
            d.solid(false).mat(GLASS).turned(-62 * D, 62 * D, 24, r0 + 0.1f, 0.3f, r0 + 0.18f, 0.3f, r1 + 0.18f, l - 0.3f, r1 + 0.1f, l - 0.3f).solid(true); }));
    }

    private static void rotor(Draw d) {
        d.mat(STEEL).bar(0, 0, -13.2f, 0, 0, 12.8f, 0.5f, 10).mat(AMBER).box(0.35f, -0.2f, 12.2f, 0.62f, 0.2f, 12.9f);
        float[][] trains = {{-11.2f, -5.4f, 1.95f, 2.85f, 6}, {-3.8f, 2.6f, 3.05f, 2.15f, 7}};
        for (var t : trains) for (int i = 0; i < t[4]; i++) { float s = (i + 0.6f) / t[4], z = t[0] + (t[1] - t[0]) * s, r = t[2] + (t[3] - t[2]) * s;
            d.mat(STEEL).bar(0, 0, z - 0.18f, 0, 0, z + 0.18f, r * 0.55f, 12); int n = d.detail > 1 ? 22 : d.detail > 0 ? 14 : 0;
            d.mat(STEEL); for (int k = 0; k < n; k++) { float q = (float) (2 * Math.PI * k / n), c = (float) Math.cos(q), w = (float) Math.sin(q), h = 0.1f * r, tw = 0.16f; // a blade: a thin plate set askew
                d.loft(null, new float[]{c * r * 0.5f - w * h, w * r * 0.5f + c * h, z - tw, c * r * 0.5f - w * h * 0.6f, w * r * 0.5f + c * h * 0.6f, z - tw, c * r * 0.5f + w * h, w * r * 0.5f - c * h, z + tw, c * r * 0.5f + w * h * 0.6f, w * r * 0.5f - c * h * 0.6f, z + tw},
                    new float[]{c * r - w * h, w * r + c * h, z - tw, c * r - w * h * 0.6f, w * r + c * h * 0.6f, z - tw, c * r + w * h, w * r - c * h, z + tw, c * r + w * h * 0.6f, w * r - c * h * 0.6f, z + tw}); } }
        d.mat(FRAME).bar(0, 0, 3, 0, 0, 3.3f, 1, 12).bar(0, 0, -5, 0, 0, -4.7f, 1, 12).bar(0, 0, -12.9f, 0, 0, -12.5f, 1.2f, 12);
    }

    /** The gate, and high above it the control room: from there one looks between two arms straight at the star. */
    private static void gate(Draw d) {
        float a = 256 * D, e = 284 * D; int R = 72;
        d.mat(DECK).piece(Stage.FRAME, () -> d.sector(a, e, 46.5f, 66.6f, 0, 0.5f, R));
        // two towers, hollow, that carry the room; between them one walks in
        for (int s : new int[]{-1, 1}) { float x = s * 9.2f; d.mat(CONCRETE).piece(Stage.GROUND, () -> d.bevel(x - 3, 0, 52, x + 3, 1.2f, 64, 0.3f));
            d.mat(FRAME).piece(Stage.FRAME, () -> d.loft(null, slab(x - s * 0.2f, 0.5f, 53, 63, 2.2f), slab(x - s * 1.2f, 18, 53.5f, 61, 1.8f), slab(x - s * 1.6f, 33, 53, 62, 1.6f)));
            d.mat(SHELL); for (int k = 0; k < 7; k++) { float y0 = 1.4f + 4.5f * k, y1 = y0 + 4.2f, t0 = y0 / 33, t1 = y1 / 33, o0 = x + s * (2.15f - 1.9f * t0), o1 = x + s * (2.15f - 1.9f * t1), z0 = 53.6f, z1 = y0 < 16 ? 62.4f - 2 * y0 / 18 : 60.4f + (y0 - 16) / 17, z2 = y1 < 16 ? 62.4f - 2 * y1 / 18 : 60.4f + (y1 - 16) / 17;
                d.piece(Stage.SHELL, () -> d.loft(null, new float[]{o0, y0, z0, o0 + s * 0.5f, y0, z0 + 0.3f, o0 + s * 0.5f, y0, z1 - 0.3f, o0, y0, z1}, new float[]{o1, y1, z0, o1 + s * 0.5f, y1, z0 + 0.3f, o1 + s * 0.5f, y1, z2 - 0.3f, o1, y1, z2})); }
            d.mat(LAMP).solid(false).loft(null, slab2(x + s * 0.1f, 2, 63.02f, 0.1f), slab2(x - s * 1.05f, 18, 61.02f, 0.1f), slab2(x - s * 1.5f, 32, 62.02f, 0.1f)).solid(true); }
        // the porch
        d.mat(SHELL).piece(Stage.SHELL, () -> d.turned(a, e, R, 51, 8.6f, 67.4f, 8.6f, 67.4f, 9.2f, 62, 10, 51, 10)); d.mat(AMBER).solid(false).sector(a, e, 67.38f, 67.5f, 8.75f, 8.9f, R).mat(LAMP).sector(a + 0.02f, e - 0.02f, 54, 54.3f, 8.45f, 8.62f, R).sector(a + 0.02f, e - 0.02f, 62, 62.3f, 8.45f, 8.62f, R).solid(true);
        // the room: a tray, glass that leans outward on the side of the star, and a roof that rises towards it
        d.mat(FRAME).piece(Stage.FRAME, () -> d.turned(a, e, R, 51, 32.4f, 62, 32.4f, 65.6f, 34, 65.6f, 34.5f, 48.6f, 34.5f, 48.6f, 34)); d.mat(DECK).piece(Stage.FITTINGS, () -> d.sector(a, e, 48.8f, 65.4f, 34.5f, 35, R));
        d.mat(AMBER).solid(false).sector(a, e, 65.58f, 65.7f, 34.1f, 34.25f, R).sector(a, e, 48.5f, 48.62f, 34.1f, 34.25f, R).solid(true);
        for (int i = 0; i < 7; i++) { float q0 = (256.1f + 4 * i) * D, q1 = q0 + 3.8f * D;
            d.mat(GLASS).piece(Stage.SHELL, () -> d.turned(q0, q1, R, 49.1f, 35.8f, 49.3f, 35.8f, 48, 43, 47.8f, 43)); d.mat(FRAME).piece(Stage.SHELL, () -> d.sector(q0, q1, 48.9f, 49.5f, 35, 35.8f, R));
            d.mat(GLASS).piece(Stage.SHELL, () -> d.sector(q0, q1, 64.9f, 65.1f, 36.2f, 39.4f, R)); d.mat(FRAME).piece(Stage.SHELL, () -> d.sector(q0, q1, 64.7f, 65.3f, 35, 36.2f, R)); }
        for (int i = 0; i <= 7; i++) d.turn((256 + 4 * i) * D, () -> d.mat(FRAME).loft(null, new float[]{48.9f, 35, -0.14f, 48.9f, 35, 0.14f, 49.4f, 35, 0.14f, 49.4f, 35, -0.14f}, new float[]{47.7f, 43, -0.14f, 47.7f, 43, 0.14f, 48.2f, 43, 0.14f, 48.2f, 43, -0.14f}).box(64.7f, 35, -0.14f, 65.2f, 39.4f, 0.14f));
        d.mat(SHELL).piece(Stage.SHELL, () -> d.turned(a - 0.01f, e + 0.01f, R, 46.6f, 43, 65.8f, 39.4f, 66.6f, 39.5f, 66.2f, 40.3f, 47, 44, 46.4f, 43.7f));
        d.mat(LAMP).solid(false).turned(a + 0.02f, e - 0.02f, R, 52, 41.86f, 52.3f, 41.8f, 52.3f, 41.95f, 52, 42).turned(a + 0.02f, e - 0.02f, R, 60, 40.36f, 60.3f, 40.3f, 60.3f, 40.45f, 60, 40.5f).solid(true);
        for (float q : new float[]{256, 284}) d.turn(q * D, () -> d.mat(SHELL).piece(Stage.SHELL, () -> d.with(new Matrix4f().rotationX((float) (Math.PI / 2)), () -> d.prism(-0.25f, 0.25f, 49.4f, -35, 65, -35, 65, -39.5f, 48.3f, -42.6f))));
        // the desk in an arc before the window, and a table in the middle for the small model of the station
        d.mat(FRAME).piece(Stage.FITTINGS, () -> d.turned(261 * D, 279 * D, R, 51, 35, 52.6f, 35, 52.6f, 36.1f, 51, 36.4f)); d.mat(GLASS).solid(false).turned(261.3f * D, 278.7f * D, R, 51.2f, 36.38f, 52.5f, 36.14f, 52.5f, 36.2f, 51.2f, 36.44f).solid(true);
        d.mat(FRAME).at(0, 0, 58.5f, () -> { d.piece(Stage.FITTINGS, () -> d.lathe(24, 0, 35, 1.6f, 35, 2.4f, 35.8f, 2.4f, 36, 0, 36)); d.mat(LAMP).solid(false).ring(2.38f, 2.45f, 35.83f, 35.95f, 24).solid(true); });
        // steps and the post with the work core at the door
        d.mat(CONCRETE).piece(Stage.GROUND, () -> d.box(-6, 0, 66.6f, 6, 0.5f, 68.5f)); d.mat(SHELL).stage(Stage.MACHINE).bevel(-0.1f, 0.5f, 66.9f, 1.1f, 1, 68.1f, 0.1f);
    }
    private static float[] slab(float x, float y, float z0, float z1, float half) { return new float[]{x - half, y, z0, x + half, y, z0, x + half, y, z1, x - half, y, z1}; }
    private static float[] slab2(float x, float y, float z, float half) { return new float[]{x - half, y, z - 0.1f, x + half, y, z - 0.1f, x + half, y, z + 0.04f, x - half, y, z + 0.04f}; }

    private static void yard(Draw d) {
        float a = 74 * D, e = 106 * D;
        d.mat(CONCRETE).piece(Stage.GROUND, () -> d.sector(a, e, 52.5f, 67, 0, 0.5f, 72));
        for (int i = -1; i < 2; i++) { int k = i; d.at(i * 9, 0, -59, () -> {
            d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(-2.6f, 1, -3.4f, 2.6f, 6.5f, 3.4f, 0.3f)); d.mat(SHELL).piece(Stage.SHELL, () -> { d.bevel(-2.9f, 6.5f, -3.7f, 2.9f, 7.2f, 3.7f, 0.2f); d.bevel(-2.9f, 0.5f, -3.7f, 2.9f, 1.2f, 3.7f, 0.2f); });
            d.mat(SHELL); for (int s = -1; s < 2; s += 2) for (int f = 0; f < 9; f++) { float z = -3 + 0.75f * f, x = s * 2.6f; d.piece(Stage.MACHINE, () -> d.box(x - 0.7f, 1.6f, z - 0.1f, x + 0.7f, 6, z + 0.1f)); }
            for (int q = -1; q < 2; q++) { float z = q * 2.1f; d.mat(CONCRETE).piece(Stage.LINES, () -> { for (int r = 0; r < 5; r++) d.bar(0, 7.2f + 0.55f * r, z, 0, 7.6f + 0.55f * r, z, 0.5f, 0.38f, 10); }); d.mat(COPPER).stage(Stage.LINES).bar(0, 7.2f, z, 0, 10.4f, z, 0.16f, 8).ball(0, 10.5f, z, 0.35f, 8); }
        }); }
        for (int q = -1; q < 2; q++) { float z = -59 + q * 2.1f; d.mat(COPPER).stage(Stage.LINES).solid(false).bar(-14, 10.5f, z, 14, 10.5f, z, 0.14f, 6).solid(true); }
        for (int s = -1; s < 2; s += 2) { d.mat(FRAME).girder(s * 14, 0.5f, -59, s * 14, 12.5f, -59, 1.6f, 0.16f, 6); d.stage(Stage.FRAME).bevel(s * 14 - 0.4f, 12.2f, -62.5f, s * 14 + 0.4f, 12.9f, -55.5f, 0.1f); }
        // the outlets
        d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(-8.5f, 0.5f, -66.9f, 9.5f, 3, -65, 0.15f)); d.mat(LAMP).solid(false).box(-8, 2.6f, -66.96f, 9, 2.75f, -66.9f).solid(true);
        for (int i = -2; i < 3; i++) if (i != 0) { float x = i * 3 + 0.5f; d.mat(COPPER).piece(Stage.LINES, () -> d.bevel(x - 0.5f, 1, -68, x + 0.5f, 2, -66.9f, 0.1f)); }
        d.rail(-16, 0.5f, -66, -9, 0.5f, -66.5f); d.rail(10, 0.5f, -66.5f, 16, 0.5f, -66);
    }

    private static void tanks(Draw d) {
        for (int s = 0; s < 2; s++) d.turn(s * 180 * D, () -> {
            d.mat(CONCRETE).piece(Stage.GROUND, () -> d.sector(-16 * D, 16 * D, 52.5f, 67, 0, 0.5f, 72));
            for (int k = -1; k < 2; k += 2) { float z = k * 7.4f; d.at(59, 0, z, () -> {
                d.mat(SHELL).piece(Stage.MACHINE, () -> d.ball(0, 7.2f, 0, 5, 20)); d.mat(FRAME); d.around(8, 0.39f, i -> d.piece(Stage.FRAME, () -> d.bar(5.1f, 0.5f, 0, 4.7f, 7.2f, 0, 0.3f, 8)));
                d.piece(Stage.FRAME, () -> d.lathe(24, 4.6f, 6.9f, 5.35f, 6.9f, 5.35f, 7.5f, 4.6f, 7.5f)); d.mat(AMBER).solid(false).ring(5.33f, 5.42f, 7.1f, 7.25f, 24).solid(true); d.mat(DECK).stage(Stage.FITTINGS).piece(Stage.FITTINGS, () -> d.lathe(12, 0, 12.1f, 1.6f, 12.1f, 1.6f, 12.5f, 0, 12.5f)); }); }
            d.mat(STEEL).pipe(0.5f, 10, 59, 1.3f, -7.4f, 54.5f, 1.3f, -2.6f, 54.5f, 1.3f, 2.6f, 59, 1.3f, 7.4f).pipe(0.5f, 10, 54.5f, 1.3f, 0, 20, 1.3f, 0, 9, 1.3f, 0);
            d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(64, 0.5f, -2, 66.9f, 3.2f, 3, 0.2f)); d.mat(STEEL).piece(Stage.LINES, () -> d.bevel(66.9f, 1, 0, 68, 2, 1, 0.12f)); d.mat(SIGNAL).solid(false).box(66.9f, 2.4f, -1.5f, 66.97f, 2.8f, -0.5f).solid(true);
        });
    }

    // ------------------------------------------------------------------ movement

    @Override public void pose(int layout, View v, Pose p) {
        for (int i = 0; i < 12; i++) {
            float open = OPEN * (1 - v.value[13 + i % 6]), c = (float) Math.cos(open), s = (float) Math.sin(open);
            p.local("arm/" + i).rotateZ(-open);
            // the strut follows: from its foot to the eye on the arm
            float x = HINGE_R + GRIP_X * c + GRIP_Y * s - FOOT_R, y = HINGE_Y - GRIP_X * s + GRIP_Y * c - FOOT_Y;
            p.local("strut/" + i).rotateZ((float) Math.atan2(-x, y)); p.local("rod/" + i).translate(0, (float) Math.hypot(x, y), 0);
            p.local("wheel/" + i).rotateY((float) v.angle[9] * ((i & 1) == 0 ? 1 : -1));
        }
        for (int i = 0; i < 4; i++) { double turn = v.angle[25 + i]; p.local("rotor/" + i).rotateZ((float) (turn % (2 * Math.PI))); for (int k = 0; k < 4; k++) p.local("fan/" + i + "/" + k).rotateY((float) (turn * 0.31 + k)); }
        float up = v.value[12] * 29; p.local("needle/0").translate(0, up * 0.34f, 0); p.local("needle/1").translate(0, up * 0.33f, 0); p.local("needle/2").translate(0, up * 0.33f, 0);
    }
}
