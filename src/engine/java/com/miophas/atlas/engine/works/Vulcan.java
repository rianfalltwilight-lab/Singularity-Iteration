// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * VULCAN. A lid of four plates lies over a shaft. They slide apart, and a mast of copper goes down from its gantry into the glow. What
 * comes up goes through two tall separators to the turbine, and the rest of the heat leaves by a cooling tower of wide steps.
 */
public final class Vulcan extends Base {
    private static final int DEEP = 16, DROP = 15, TX = 15, CX = -1, CZ = 20;
    private static final Rotor STEAM = new Rotor("steam", TX, 5, -3, 2, 3, true), LOW = new Rotor("low", TX, 5, 4, 2, 4, false), FAN = new Rotor("fan", CX, 23, CZ, 1, 2, false);
    @Override public String id() { return "vulcan"; }
    @Override public Plant plant(int l) { return new GeoPlant(); }
    @Override protected void unfold(int l, Rig r) {
        for (int s = 0; s < 4; s++) { int[] o = PLATE[s]; r.slide("lid" + s, 0.3 + 0.25 * s, 2.4 + 0.25 * s, Way.HEAVY, o[4] * 64, 0, o[5] * 64); } r.slide("mast", 3, 8.5, Way.HEAVY, 0, -16 * DROP, 0); STEAM.rig(r, 0.6); LOW.rig(r, 1.8); FAN.rig(r, 2.4);
    }
    /** x0 z0 x1 z1 of each plate of the lid, and the way it goes. */
    private static final int[][] PLATE = {{-3, -3, 0, -1, 0, -1}, {1, -3, 3, 0, 1, 0}, {0, 1, 3, 3, 0, 1}, {-3, 0, -1, 3, -1, 0}};
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -10, 0, -11, 21, 0, 29).clear(-3, 0, -3, 3, 0, 3).walls(HULL, -4, -DEEP, -4, 4, -1, 4).box(CAPTURE, -3, -DEEP, -3, 3, -DEEP, 3).stage(Stage.FRAME); for (int y : new int[]{-DEEP, -11, -6, 0}) p.walls(FRAME, -4, y, -4, 4, y, 4); p.posts(FRAME, -4, -DEEP, -4, 4, 0, 4).stage(Stage.FITTINGS).four(() -> p.box(LAMP, -2, -3, -4, 2, -3, -4));
            // the gantry over the shaft, its winches, and the mast that hangs in it
            p.stage(Stage.SHELL).four(() -> p.box(HULL, -9, 1, -9, -8, 21, -8)).stage(Stage.FRAME); for (int y : new int[]{11, 21}) p.walls(FRAME, -9, y, -9, 9, y, 9); p.box(FRAME, -9, 21, -4, 9, 21, -4).box(FRAME, -9, 21, 4, 9, 21, 4).four(() -> p.box(FRAME, -9, 1, -9, -9, 21, -9)); Kit.house(p, -5, 22, -5, 5, 26, 5, 5); p.stage(Stage.SHELL).box(HULL, -4, 21, -3, 4, 21, 3).clear(-1, 21, -1, 1, 21, 1).stage(Stage.FITTINGS).four(() -> p.box(WINDOW, -3, 23, -5, 3, 24, -5));
            p.stage(Stage.MACHINE); Kit.axle(p, 0, 24, -3, 3); p.box(COIL, 3, -1, 23, -4, 1, 25, -4).box(COIL, 3, -1, 23, 4, 1, 25, 4).box(COIL, 2, -1, 3, -1, 1, 16, 1).posts(FRAME, -1, 3, -1, 1, 16, 1).box(CAPTURE, -1, 3, -1, 1, 3, 1).box(FRAME, -1, 16, -1, 1, 16, 1).box(FRAME, -1, 9, -1, 1, 9, 1);
            p.stage(Stage.SHELL).box(HULL, -3, 1, -3, 3, 1, 3);
            // two separators: steam leaves at the top, water at the foot
            for (int i = 0; i < 2; i++) { int x = 12 + 4 * i; p.stage(Stage.SHELL).box(HULL, x, 1, -9, x + 2, 15, -7).stage(Stage.FRAME).posts(FRAME, x, 1, -9, x + 2, 15, -7).walls(FRAME, x, 5, -9, x + 2, 5, -7).walls(FRAME, x, 15, -9, x + 2, 15, -7).stage(Stage.MACHINE).walls(CAPTURE, x, 10, -9, x + 2, 11, -7).stage(Stage.LINES).box(HULL, x + 1, 16, -8, x + 1, 17, -8); } p.box(HULL, 13, 17, -8, 17, 17, -8).box(HULL, TX, 17, -7, TX, 17, 0).box(HULL, TX, 9, 0, TX, 17, 0);
            p.box(HULL, 9, 2, -8, 11, 2, -8).box(HULL, 9, 2, -7, 9, 2, -3).stage(Stage.MACHINE); for (int i = 0; i < 2; i++) p.box(HULL, 8, 1, -2 + 3 * i, 10, 3, -1 + 3 * i).box(COIL, 2, 9, 1, -2 + 3 * i, 9, 3, -1 + 3 * i);
            // the turbine under glass
            Kit.casing(p, TX, 5, -3, 13, z -> z == -3 || z == 1 || z == 8 || z == 13 ? FRAME : z == -1 || z == 5 || z == 6 ? COIL : WINDOW); STEAM.blocks(p.stage(Stage.MACHINE)); LOW.blocks(p); Kit.axle(p, TX, 5, 3, 3); p.box(HULL, TX - 3, 1, -3, TX + 3, 1, 13).box(FRAME, TX - 1, 4, 0, TX + 1, 6, 2).box(FRAME, TX - 1, 4, 9, TX + 1, 6, 12).stage(Stage.SHELL).box(HULL, TX - 2, 3, 13, TX + 2, 7, 13); p.stage(Stage.LINES); for (int i = 0; i < 4; i++) p.set(POWER, 5, TX + 3, 2, -1 + 4 * i);
            // the cooling tower: narrow waist, wide foot, in steps of two hands of blocks
            p.stage(Stage.SHELL).move(CX, 0, CZ, () -> { p.walls(RADIATOR, -8, 1, -8, 8, 4, 8).stage(Stage.FRAME).posts(FRAME, -8, 1, -8, 8, 5, 8).box(FRAME, 0, 1, -8, 0, 4, -8).box(FRAME, 0, 1, 8, 0, 4, 8).box(FRAME, -8, 1, 0, -8, 4, 0).box(FRAME, 8, 1, 0, 8, 4, 0); int[][] ring = {{8, 5, 5}, {7, 5, 10}, {6, 10, 16}, {5, 16, 22}, {6, 22, 25}}; for (var g : ring) p.stage(Stage.SHELL).walls(HULL, -g[0], g[1], -g[0], g[0], g[2], g[0]); p.stage(Stage.FRAME).walls(FRAME, -8, 5, -8, 8, 5, 8).walls(FRAME, -6, 25, -6, 6, 25, 6).walls(FRAME, -6, 22, -6, 6, 22, 6).box(FRAME, -4, 21, 0, 4, 21, 0).box(FRAME, 0, 21, -4, 0, 21, 4); });
            FAN.blocks(p.stage(Stage.MACHINE)); p.stage(Stage.LINES).box(HULL, 8, 2, 15, TX, 3, 16).box(HULL, TX, 2, 14, TX, 7, 16).box(HULL, TX - 1, 2, 14, TX + 1, 4, 16);
            // the control room
            Kit.house(p, 11, 1, 19, 20, 6, 28, 9); p.stage(Stage.FITTINGS).box(WINDOW, 13, 3, 28, 18, 4, 28).box(WINDOW, 20, 3, 21, 20, 4, 26).box(WINDOW, 11, 3, 25, 11, 4, 26).box(LAMP, 12, 5, 19, 19, 5, 19).clear(11, 1, 21, 11, 2, 21).set(CONTROL, 4, 11, 3, 23);
        });
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f(); b.opens(-3, 1, -3, 3, 1, 3); for (int s = 0; s < 4; s++) { var e = PLATE[s]; int k = s; b.joint("lid" + s, null, "core", none, c -> { c.skin("steel_dark").blocks(skin, g, e[0], 1, e[1], e[2], 1, e[3], 0, 0, 0); if (k == 0) c.blocks(skin, g, 0, 1, 0, 0, 1, 0, 0, 0, 0); }); }
        b.opens(-1, 3, -1, 1, 16, 1).joint("mast", null, "core", none, c -> c.skin("steel_dark").blocks(skin, g, -1, 3, -1, 1, 16, 1, 0, 0, 0));
        for (int s = -1; s < 2; s += 2) b.joint("rope" + s, null, "core", new Matrix4f().translation(0.5f + s * 0.35f, 24.5f, 0.5f), c -> c.sleeve(true).skin("steel_dark").px(-1.5, -16, -1.5, 1.5, 0, 1.5)); Kit.axle(b, "core", "drum", 0, 24, -3, 3);
        b.joint("glow", null, "core", new Matrix4f().translation(0.5f, -DEEP + 1, 0.5f), c -> c.light(2).px(-50, 0, -50, 50, 3, 50)); STEAM.parts(b, "core"); LOW.parts(b, "core"); FAN.parts(b, "core"); Kit.axle(b, "core", "middle", TX, 5, 3, 3);
        b.spot("core", "core", 11.5, 3.5, 23.5, -1, 0, 0); for (int i = 0; i < 4; i++) b.spot("port", "core", TX + 3.5, 2.5, -0.5 + 4 * i, 1, 0, 0); b.spot("steam", "core", CX + 0.5, 26, CZ + 0.5, 0, 1, 0).room(-10, 0, -11, 21, 26, 29).room(-3, -DEEP, -3, 3, -1, 3); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        float down = (float) Way.HEAVY.of(Math.clamp((v.open - 3) / 5.5, 0, 1)) * DROP; for (int s = -1; s < 2; s += 2) p.more("rope" + s).scale(1, 7.5f * rope(v) + down, 1); p.more("drum").rotateZ(down * 2);
        double s = v.angle[3]; STEAM.spin(p, s); LOW.spin(p, s); p.more("middle").rotateZ((float) -s); FAN.spin(p, v.angle[5]); p.glow(1, v.value[2]); p.glow(2, v.value[6] * (0.9 + 0.1 * Math.sin(v.clock * 2.1)));
    }
}
