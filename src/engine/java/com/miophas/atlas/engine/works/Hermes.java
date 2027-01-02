// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * HERMES. A short silver tower, closed. When it is wanted, two more towers come out of it, one out of the other, until it is almost
 * three times as high. A capsule rolls out of the hall, stands under the coils and is gone. Others come down the same way.
 */
public final class Hermes extends Base {
    /** How far a stage of the tower goes up, the middle of the hall, how deep the pit is, and how high a capsule is followed. */
    private static final int UP = 13, HALL = -15, PIT = 12, SKY = 170;
    private static final Rotor WHEEL = new Rotor("wheel", -13, 5, -22, 2, 4, true);
    @Override public String id() { return "hermes"; }
    @Override public Plant plant(int l) { return new FreightPlant(); }
    @Override protected void unfold(int l, Rig r) { r.slide("stage1", 0.4, 4.6, Way.HEAVY, 0, 16 * UP, 0).slide("stage2", 3.4, 7.6, Way.HEAVY, 0, 16 * UP, 0); WHEEL.rig(r, 0.2); }
    private static void pod(Pen p, int y) { p.stage(Stage.MACHINE).box(HULL, -1, y, HALL - 1, 1, y + 4, HALL + 1).posts(FRAME, -1, y, HALL - 1, 1, y + 4, HALL + 1).box(FRAME, -1, y, HALL - 1, 1, y, HALL + 1).box(FRAME, -1, y + 4, HALL - 1, 1, y + 4, HALL + 1).walls(COIL, -1, y + 2, HALL - 1, 1, y + 2, HALL + 1); }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -18, 0, -27, 17, 0, 10).clear(-1, 0, HALL - 1, 1, 0, HALL + 1).walls(HULL, -2, -PIT, HALL - 2, 2, -1, HALL + 2).box(BASE, -1, -PIT, HALL - 1, 1, -PIT, HALL + 1).stage(Stage.FITTINGS).walls(LAMP, -2, -2, HALL - 2, 2, -2, HALL + 2).stage(Stage.LINES); for (int s = -1; s < 2; s += 2) p.box(FRAME, 2 * s, 0, HALL - 2, 2 * s, 0, 2); p.box(FRAME, -1, 0, HALL - 2, 1, 0, HALL - 2).box(FRAME, -1, 0, 2, 1, 0, 2);
            // the tower: three squares, one in the other, as high as each other
            p.stage(Stage.SHELL).walls(HULL, -6, 1, -6, 6, 15, 6).stage(Stage.FRAME).posts(FRAME, -6, 1, -6, 6, 15, 6).walls(FRAME, -6, 15, -6, 6, 15, 6).walls(FRAME, -6, 8, -6, 6, 8, 6).clear(-2, 1, -6, 2, 6, -6).box(FRAME, -3, 1, -6, -3, 7, -6).box(FRAME, 3, 1, -6, 3, 7, -6).box(FRAME, -2, 7, -6, 2, 7, -6).stage(Stage.FITTINGS).box(WINDOW, -6, 3, -3, -6, 6, 3).box(WINDOW, 6, 3, -3, 6, 6, 3).box(WINDOW, -3, 3, 6, 3, 6, 6);
            p.stage(Stage.SHELL).four(() -> p.box(HULL, -9, 1, -9, -7, 9, -7).box(HULL, -8, 10, -8, -7, 12, -7)).stage(Stage.FRAME).four(() -> p.box(FRAME, -9, 1, -9, -9, 9, -9).box(FRAME, -8, 10, -8, -8, 12, -8));
            p.stage(Stage.MACHINE).four(() -> p.box(HULL, -5, 2, -5, -4, 15, -5).box(HULL, -5, 2, -4, -5, 15, -4)).walls(FRAME, -5, 2, -5, 5, 2, 5).walls(FRAME, -5, 15, -5, 5, 15, 5); for (int y : new int[]{6, 11}) p.walls(COIL, -5, y, -5, 5, y, 5); p.posts(FRAME, -5, 2, -5, 5, 15, 5);
            p.posts(FRAME, -4, 2, -4, 4, 15, 4).walls(FRAME, -4, 2, -4, 4, 2, 4).walls(FRAME, -4, 15, -4, 4, 15, 4); for (int y : new int[]{5, 8, 11}) p.walls(COIL, -4, y, -4, 4, y, 4); p.posts(FRAME, -4, 2, -4, 4, 15, 4);
            // the hall: one capsule over the pit, one in it, racks at the walls, a window in the roof
            Kit.house(p, -9, 1, -25, 9, 12, -7, 6); p.stage(Stage.FITTINGS).clear(-2, 1, -7, 2, 6, -7).clear(-2, 1, -25, 2, 5, -25).box(FRAME, -3, 1, -25, -3, 6, -25).box(FRAME, 3, 1, -25, 3, 6, -25).box(FRAME, -2, 6, -25, 2, 6, -25).box(WINDOW, -3, 12, -18, 3, 12, -14).box(WINDOW, -7, 7, -25, 7, 9, -25).box(LAMP, -6, 12, -22, 6, 12, -22).box(LAMP, -6, 12, -10, 6, 12, -10).box(WINDOW, 9, 8, -23, 9, 10, -21).box(WINDOW, 9, 8, -17, 9, 10, -15); pod(p, 1); pod(p, 1 - PIT);
            p.stage(Stage.MACHINE); for (int s = -1; s < 2; s += 2) for (int z = -23; z <= -9; z += 5) { p.box(FRAME, 6 * s, 1, z, 8 * s, 1, z + 2).box(FRAME, 6 * s, 5, z, 8 * s, 5, z + 2).posts(FRAME, Math.min(6 * s, 8 * s), 1, z, Math.max(6 * s, 8 * s), 8, z + 2); p.box(z == -18 ? COIL : HULL, 7 * s, 2, z, 7 * s, 4, z + 2).box(z == -13 ? CAPTURE : HULL, 7 * s, 6, z, 7 * s, 8, z + 2); }
            p.stage(Stage.LINES).set(PORT, 2, -6, 2, -25).set(PORT, 2, 6, 2, -25);
            // the wheel that gives the coils their blow, and the room from which all this is watched
            Kit.casing(p, -13, 5, -22, -10, z -> z == -22 || z == -18 || z == -10 || z == -14 ? FRAME : z == -20 || z == -12 ? COIL : WINDOW); WHEEL.blocks(p.stage(Stage.MACHINE)); p.box(HULL, -16, 1, -22, -10, 1, -10).box(FRAME, -14, 4, -17, -12, 6, -11).stage(Stage.SHELL).box(HULL, -15, 3, -10, -11, 7, -10).stage(Stage.LINES).box(HULL, -13, 3, -9, -13, 4, -4).box(HULL, -12, 3, -4, -7, 4, -4); for (int i = 0; i < 4; i++) p.set(POWER, 4, -16, 2, -21 + 3 * i);
            Kit.house(p, 10, 1, -22, 16, 6, -11, 11); p.stage(Stage.FITTINGS).box(WINDOW, 16, 3, -20, 16, 4, -17).box(WINDOW, 12, 3, -11, 14, 4, -11).box(WINDOW, 12, 3, -22, 14, 4, -22).box(LAMP, 16, 5, -21, 16, 5, -12).clear(16, 1, -13, 16, 2, -13).set(CONTROL, 5, 16, 3, -15);
        });
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f();
        for (int i = 1; i < 3; i++) { int r = 6 - i; for (int s = -1; s < 2; s += 2) b.opens(-r, 2, r * s, r, 15, r * s).opens(r * s, 2, 1 - r, r * s, 15, r - 1); b.joint("stage" + i, i == 1 ? null : "stage1", "core", none, c -> { c.skin("steel_dark"); for (int s = -1; s < 2; s += 2) c.blocks(skin, g, -r, 2, r * s, r, 15, r * s, 0, 0, 0).blocks(skin, g, r * s, 2, 1 - r, r * s, 15, r - 1, 0, 0, 0); });
            b.joint("line" + i, "stage" + i, "core", new Matrix4f().translation(0.5f, 0, 0.5f), c -> c.light(3).aroundY(4, () -> c.px(16 * r - 11, 36, 16 * r - 11, 16 * r - 9, 252, 16 * r - 9))); }
        for (int i = 0; i < 2; i++) { int y = i == 0 ? 1 : 1 - PIT; b.opens(-1, y, HALL - 1, 1, y + 4, HALL + 1).joint("pod" + i, null, "core", new Matrix4f().translation(0.5f, y, HALL + 0.5f), c -> c.skin("steel_dark").blocks(skin, g, -1, y, HALL - 1, 1, y + 4, HALL + 1, 0.5, y, HALL + 0.5));
            b.joint("spark" + i, "pod" + i, "core", new Matrix4f(), c -> c.light(3).aroundY(4, () -> { for (int k = 0; k < 3; k++) c.px(-38, 20 - 26 * k, 38, 38, 23 - 26 * k, 41); })); }
        WHEEL.parts(b, "core");
        b.spot("core", "core", 16.5, 3.5, -14.5, 1, 0, 0); for (int i = 0; i < 4; i++) b.spot("port", "core", -15.5, 2.5, -20.5 + 3 * i, -1, 0, 0); b.spot("goods", "core", -5.5, 2.5, -24.5, 0, 0, -1).spot("goods", "core", 6.5, 2.5, -24.5, 0, 0, -1).room(-18, 0, -27, 17, 42, 10).room(-1, 1 - PIT, HALL - 1, 1, -1, HALL + 1); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        for (int i = 0; i < 2; i++) { double q = v.value[i == 0 ? 1 : 4]; double r = q - 4 * Math.floor(q / 4); float up = i == 0 ? 0 : PIT; var m = p.more("pod" + i); boolean flies = r > 2 && r < 3;
            if (r < 1) m.translate(0, up - PIT * (1 - (float) Way.HEAVY.of(r)), 0); else if (r <= 2) m.translate(0, up, -HALL * (float) Way.HEAVY.of(r - 1)); else if (flies) { m.translate(0, up + SKY * (float) ((r - 2) * (r - 2)), -HALL); float s = (float) Math.clamp((3 - r) * 12, 0.001, 1); if (s < 1) m.scale(s); } else m.translate(0, up - PIT, 0).scale(0.001f);
            p.more("spark" + i).scale(flies ? 1 : 0.001f); }
        WHEEL.spin(p, v.angle[3]); p.glow(1, v.value[2]); p.glow(3, v.value[5]);
    }
}
