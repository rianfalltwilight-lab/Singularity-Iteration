// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * The pillar. Four square piers carry a winch house; between them hangs one block of tungsten, eleven by eleven by twelve, in the open on
 * all four sides. How high it hangs is how full the store is; lamps in the piers count the tenths.
 */
public final class Pillar extends Base {
    private static final int[] TALL = {56, 104}; private static final int LOW = 3, BODY = 12, W = 5;
    @Override public String id() { return "pillar"; }
    @Override public java.util.List<String> layouts() { return java.util.List.of("56", "104"); }
    @Override public Plant plant(int l) { return new PillarPlant(); }
    /** How far the weight can go up, in blocks. */
    public static int travel(int l) { return TALL[l] - LOW - BODY - 1; }
    @Override protected void unfold(int l, Rig r) { for (int i = 0; i < 2; i++) for (int k = 0; k < 8; k++) r.slide("shoe" + i + "/" + k, 0.3 + 0.12 * k + 0.5 * i, 1.3 + 0.12 * k + 0.5 * i, Way.HEAVY, Kind.OUT[2 + k / 2][0] * 12, 0, Kind.OUT[2 + k / 2][2] * 12); for (int k = 0; k < 4; k++) r.slide("lock" + k, 2.6 + 0.15 * k, 3.6 + 0.15 * k, Way.HEAVY, Kind.OUT[2 + k][0] * 16, 0, Kind.OUT[2 + k][2] * 16); }
    @Override protected Drawing make(int l) {
        int h = TALL[l], top = h + 9; var b = Drawing.builder();
        b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -13, 0, -13, 13, 0, 13).box(BASE, -W, 1, -W, W, 1, W).box(RADIATOR, 1, -W, 2, -W, W, 2, W);
            p.four(() -> { // the north-western pier, and the tie to the next one
                p.stage(Stage.SHELL).box(HULL, -9, 1, -9, -6, h, -6).clear(-8, 2, -8, -7, h - 1, -7); p.stage(Stage.LINES).box(COIL, 2, -6, 2, -6, -6, h - 1, -6); p.stage(Stage.FRAME).box(FRAME, -9, 1, -9, -9, h, -9).box(FRAME, -6, 1, -9, -6, h, -9).box(FRAME, -9, 1, -6, -9, h, -6);
                for (int y = 16; y < h - 6; y += 16) p.box(FRAME, -9, y, -9, 6, y, -9); p.box(FRAME, -9, 1, -9, -6, 1, -9).box(FRAME, -9, 1, -9, -9, 1, -6).stage(Stage.SHELL); int lo = LOW + BODY, go = travel(l); for (int t = 1; t <= 10; t++) { int y = lo + Math.round(go * t / 10f); p.box(LAMP, -8, y, -9, -7, y, -9); }
                p.stage(Stage.MACHINE).box(HULL, -1, LOW, -9, 1, LOW + 1, -7).box(BASE, -1, 1, -9, 1, LOW - 1, -7).box(DRIVE, 1, 0, LOW + 1, -6, 0, LOW + 1, -6);
            });
            // the winch house
            p.stage(Stage.FRAME).walls(FRAME, -9, h + 1, -9, 9, h + 1, 9).stage(Stage.SHELL).walls(HULL, -9, h + 2, -9, 9, top, 9).box(HULL, -9, top, -9, 9, top, 9).box(HULL, -8, h + 1, -8, 8, h + 1, 8).clear(-3, h + 1, -3, 3, h + 1, 3).stage(Stage.FRAME).posts(FRAME, -9, h + 2, -9, 9, top, 9).walls(FRAME, -9, top, -9, 9, top, 9); p.stage(Stage.FITTINGS).four(() -> p.box(WINDOW, -6, h + 3, -9, 6, top - 2, -9).box(FRAME, -2, h + 3, -9, -2, top - 2, -9).box(FRAME, 2, h + 3, -9, 2, top - 2, -9)).stage(Stage.LINES).box(RADIATOR, 2, -6, top + 1, -6, 6, top + 1, 6).walls(FRAME, -7, top + 1, -7, 7, top + 1, 7);
            p.stage(Stage.MACHINE); for (int s = -1; s < 2; s += 2) { Kit.axle(p, 3 * s, h + 5, -6, 6); p.box(HULL, 3 * s - 1, h + 2, -8, 3 * s + 1, h + 6, -7).box(HULL, 3 * s - 1, h + 2, 7, 3 * s + 1, h + 6, 8).box(COIL, 3, 3 * s - 1, h + 4, -7, 3 * s + 1, h + 6, -7); } for (int i = -6; i < 7; i += 12) p.box(LAMP, i, top - 1, -5, i, top - 1, 5);
            p.stage(Stage.MACHINE).box(MASS, -W, LOW, -W, W, LOW + BODY - 1, W).walls(FRAME, -W, LOW, -W, W, LOW, W).walls(FRAME, -W, LOW + BODY - 1, -W, W, LOW + BODY - 1, W).posts(FRAME, -W, LOW, -W, W, LOW + BODY - 1, W).stage(Stage.LINES).walls(COIL, -W, LOW + 5, -W, W, LOW + 6, W).posts(FRAME, -W, LOW + 5, -W, W, LOW + 6, W);
            // the switch house at the foot
            Kit.house(p, 11, 1, -5, 16, 6, 5, 5); p.stage(Stage.GROUND).box(BASE, 14, 0, -6, 17, 0, 6).stage(Stage.FITTINGS).box(WINDOW, 16, 3, -3, 16, 4, -1).box(WINDOW, 16, 3, 1, 16, 4, 3).box(LAMP, 16, 5, -3, 16, 5, 3).set(CONTROL, 3, 13, 3, 5); for (int i = 0; i < 4; i++) p.set(POWER, 2, 12 + i, 2, -5);
        });
        var g = b.sofar(); var skin = new Skin(g); b.opens(-W, LOW, -W, W, LOW + BODY - 1, W).joint("mass", null, "core", new Matrix4f(), c -> c.skin("steel_dark").blocks(skin, g, -W, LOW, -W, W, LOW + BODY - 1, W, 0, 0, 0));
        // shoes run in the weight and grip the coils of the piers; locks hold it at the foot
        for (int i = 0; i < 2; i++) for (int k = 0; k < 8; k++) { int[] o = Kind.OUT[2 + k / 2]; int s = (k & 1) * 2 - 1, y = 16 * LOW + 40 + 112 * i; double ax = 8 + (o[0] != 0 ? o[0] * (16 * W - 7) : s * (16 * W - 1)), az = 8 + (o[2] != 0 ? o[2] * (16 * W - 7) : s * (16 * W - 1)); boolean x = o[0] != 0; b.joint("shoe" + i + "/" + k, "mass", "core", new Matrix4f(), c -> c.sleeve(true).skin("steel", "amber").px(ax - (x ? 12 : 5), y - 7, az - (x ? 5 : 12), ax + (x ? 12 : 5), y + 7, az + (x ? 5 : 12))); }
        for (int k = 0; k < 4; k++) { int[] o = Kind.OUT[2 + k]; double x = 8 + o[0] * (16 * W + 18), z = 8 + o[2] * (16 * W + 18), u = o[0] != 0 ? 14 : 5, w = o[2] != 0 ? 14 : 5; b.joint("lock" + k, null, "core", new Matrix4f(), c -> c.sleeve(true).skin("steel", "amber").px(x - u, 16 * LOW + 19, z - w, x + u, 16 * LOW + 29, z + w)); }
        for (int k = 0; k < 4; k++) { double x = 8 + ((k & 1) * 2 - 1) * 48, z = 8 + ((k >> 1) * 2 - 1) * 48; b.joint("rope" + k, null, "core", new Matrix4f().translation((float) x / 16, h + 5.5f, (float) z / 16), c -> c.sleeve(true).skin("steel_dark").px(-1.5, -16, -1.5, 1.5, 0, 1.5)); }
        for (int s = -1; s < 2; s += 2) Kit.axle(b, "core", "drum" + s, 3 * s, h + 5, -6, 6);
        b.spot("core", "core", 13.5, 3.5, 5.5, 0, 0, 1); for (int i = 0; i < 4; i++) b.spot("port", "core", 12.5 + i, 2.5, -4.5, 0, 0, -1); b.room(-13, 0, -13, 17, top + 1, 13); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        float up = v.open >= unfold(l) - 1e-6 ? v.value[1] * travel(l) : 0; p.more("mass").translate(0, up, 0); float rope = TALL[l] + 5.5f - LOW - BODY - up; for (int k = 0; k < 4; k++) p.more("rope" + k).scale(1, rope * rope(v), 1); for (int s = -1; s < 2; s += 2) p.more("drum" + s).rotateZ(-s * up * 2); p.glow(1, v.value[2]);
    }
}
