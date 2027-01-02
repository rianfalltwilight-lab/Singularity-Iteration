// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * The sunflower field: a square tower with a hot head, two stores of salt, a turbine, and round them a field of blocks that open into
 * mirrors. They stand as the seeds of a sunflower do, each 137.5 degrees after the one before, so none stands in the way of another.
 */
public final class Garden extends Base {
    private static final int[] MIRRORS = {120, 270, 480}, TOWER = {42, 54, 68};
    private static final Rotor WHEEL = new Rotor("wheel", 0, 5, 20, 3, 3, true), LAST = new Rotor("last", 0, 5, 12, 3, 3, false);
    @Override public String id() { return "garden"; }
    @Override public java.util.List<String> layouts() { return java.util.List.of("120", "270", "480"); }
    @Override public Plant plant(int l) { return new GardenPlant(MIRRORS[l]); }
    /** The middle of the hot head. */
    public static float head(int l) { return TOWER[l] - 4.5f; }
    /** The blocks on which the mirrors stand: lower middle of each mirror. The way in from the south and the machines stay free. */
    public static float[] places(int l) {
        float[] o = new float[MIRRORS[l] * 3]; int n = 0; var all = new java.util.ArrayList<int[]>();
        for (int i = 0; n < o.length; i++) { double r = 3.05 * Math.sqrt(i + 64), a = i * 2.399963229728653; int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r); if (Math.abs(x) < 5 && z > 0) continue; boolean near = false; for (var q : all) near |= (q[0] - x) * (q[0] - x) + (q[1] - z) * (q[1] - z) < 19; if (near) continue; all.add(new int[]{x, z}); o[n++] = x + 0.5f; o[n++] = 1; o[n++] = z + 0.5f; }
        return o;
    }
    @Override protected void unfold(int l, Rig r) { Mirror.time(r); WHEEL.rig(r, 0.5); LAST.rig(r, 0.9); }
    @Override protected Drawing make(int l) {
        int h = TOWER[l]; float[] at = places(l); var b = Drawing.builder();
        b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -15, 0, -9, 15, 0, 21);
            // the tower: a broad foot, a shaft in three drums, the hot head between two plates
            p.stage(Stage.SHELL).walls(HULL, -4, 1, -4, 4, 9, 4).box(HULL, -4, 10, -4, 4, 10, 4).walls(HULL, -3, 11, -3, 3, h - 10, 3).stage(Stage.FRAME).posts(FRAME, -4, 1, -4, 4, 10, 4).walls(FRAME, -4, 10, -4, 4, 10, 4).posts(FRAME, -3, 11, -3, 3, h - 10, 3); int n = Math.round((h - 20) / 11f); for (int i = 1; i <= n; i++) p.walls(FRAME, -3, 10 + (h - 20) * i / n, -3, 3, 10 + (h - 20) * i / n, 3);
            p.stage(Stage.SHELL).four(() -> p.box(LAMP, 0, 13, -3, 0, h - 13, -3).box(RADIATOR, 2, -2, 3, -4, 2, 8, -4)).box(HULL, -4, h - 9, -4, 4, h - 9, 4).walls(FRAME, -4, h - 9, -4, 4, h - 9, 4).stage(Stage.MACHINE).walls(CAPTURE, -2, h - 8, -2, 2, h - 1, 2).stage(Stage.FRAME).posts(FRAME, -4, h - 8, -4, 4, h - 1, 4).stage(Stage.SHELL).box(HULL, -4, h, -4, 4, h, 4).walls(FRAME, -4, h, -4, 4, h, 4).walls(HULL, -2, h + 1, -2, 2, h + 2, 2).box(HULL, -2, h + 2, -2, 2, h + 2, 2).set(LAMP, 0, h + 3, 0);
            // the stores: one for the hot salt and one for the cold, with a slit of glass that shows how high it stands
            for (int s = -1; s < 2; s += 2) { int a = s < 0 ? -14 : 6, e = a + 8; p.stage(Stage.SHELL).walls(HULL, a, 1, -8, e, 9, 0).box(HULL, a, 10, -8, e, 10, 0).stage(Stage.FRAME).posts(FRAME, a, 1, -8, e, 10, 0).walls(FRAME, a, 10, -8, e, 10, 0).walls(FRAME, a, 1, -8, e, 1, 0).stage(Stage.LINES).walls(s < 0 ? COIL : RADIATOR, a, 5, -8, e, 5, 0).posts(FRAME, a, 5, -8, e, 5, 0).stage(Stage.FITTINGS).box(WINDOW, a + 4, 2, 0, a + 4, 8, 0).stage(Stage.LINES).box(HULL, s < 0 ? -5 : 5, 3, -3, s < 0 ? -5 : 5, 3, -1); }
            // the turbine, its front to the way in, and two fans beside it
            Kit.casing(p, 0, 5, 8, 20, z -> z == 8 || z == 13 || z == 16 || z == 20 ? FRAME : z == 14 || z == 15 ? COIL : WINDOW); WHEEL.blocks(p.stage(Stage.MACHINE)); LAST.blocks(p); p.box(HULL, -3, 1, 8, 3, 1, 20).stage(Stage.LINES).box(HULL, -1, 4, 5, 1, 6, 8); Kit.axle(p, 0, 5, 13, 17);
            for (int s = -1; s < 2; s += 2) { int a = s < 0 ? -13 : 5, e = a + 8; Kit.house(p, a, 1, 6, e, 7, 17, 11); p.stage(Stage.FITTINGS).box(RADIATOR, a + 1, 3, 6, e - 1, 5, 6).box(RADIATOR, 2, s < 0 ? a : e, 3, 8, s < 0 ? a : e, 5, 15).box(RADIATOR, 2, a + 2, 7, 8, e - 2, 7, 15); } p.box(WINDOW, 7, 3, 17, 11, 4, 17).set(CONTROL, 3, 5, 3, 17); for (int i = 0; i < 4; i++) p.set(POWER, 3, -12 + 2 * i, 3, 17);
        });
        b.zone("field", false, java.util.List.of("core"), p -> { for (int i = 0; i < at.length; i += 3) { int x = (int) Math.floor(at[i]), z = (int) Math.floor(at[i + 2]); p.stage(Stage.GROUND).set(BASE, x, 0, z).stage(Stage.FITTINGS).set(MIRROR, 1, x, 1, z); } }); for (int i = 0; i < at.length; i += 3) { int x = (int) Math.floor(at[i]), z = (int) Math.floor(at[i + 2]); b.opens(x, 1, z, x, 1, z); }
        WHEEL.parts(b, "core"); LAST.parts(b, "core"); Kit.axle(b, "core", "shaft", 0, 5, 13, 17); Mirror.joints(b, "field", new Matrix4f()); Mirror.swarm(b, "field", at, 0.5f, head(l), 0.5f);
        b.joint("heat", null, "core", new Matrix4f().translation(0.5f, h - 4, 0.5f), c -> c.light(2).px(-41, -56, -38, 41, 56, 38).px(-38, -56, -41, 38, 56, 41)); for (int i = 0; i < 2; i++) { int group = 3 + i; b.joint(i == 0 ? "hot" : "cold", null, "core", new Matrix4f().translation(i == 0 ? -9.5f : 10.5f, 2, 0.5f), c -> c.light(group).px(-5, 0, -7, 5, 16 * 7, 5)); }
        int far = 0; for (float f : at) far = Math.max(far, (int) Math.abs(f)); b.spot("glow", "core", 0.5, h - 4, 0.5, 0, 1, 0).spot("core", "core", 5.5, 3.5, 17.5, 0, 0, 1); for (int i = 0; i < 4; i++) b.spot("port", "core", -11.5 + 2 * i, 3.5, 17.5, 0, 0, 1); b.room(-far - 2, 0, -far - 2, far + 2, 5, far + 2).room(-15, 0, -9, 15, h + 4, 23); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        double a = v.angle[5]; WHEEL.spin(p, a); LAST.spin(p, a); p.more("shaft").rotateZ((float) a); p.glow(1, v.value[2]); float heat = v.value[3], level = v.value[4]; p.more("heat").scale(heat > 0.01f ? 1 : 0.0001f); p.glow(2, heat * 1.3); p.more("hot").scale(1, Math.max(0.001f, level), 1); p.more("cold").scale(1, Math.max(0.001f, 1 - level), 1); p.glow(3, 1); p.glow(4, 1);
    }
}
