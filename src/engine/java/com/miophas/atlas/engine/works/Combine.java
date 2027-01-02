// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * The combined cycle. One walks along it as the energy goes: the air house on its legs, the gas turbine under glass, the boiler that
 * gets wider with the cooling gas, the chimney; beside it the steam turbine, and behind that the condenser with its two fans.
 */
public final class Combine extends Base {
    private static final Rotor FIRST = new Rotor("first", 0, 5, -14, 2, 4, false), HOT = new Rotor("hot", 0, 5, -3, 2, 3, false), STEAM = new Rotor("steam", 14, 5, -11, 2, 3, true), LOW = new Rotor("low", 14, 5, -4, 2, 4, false), FAN = new Rotor("fan0", 14, 10, 12, 1, 1, true), FAN2 = new Rotor("fan1", 14, 10, 20, 1, 1, true);
    private static final Rotor[] ALL = {FIRST, HOT, STEAM, LOW, FAN, FAN2};
    @Override public String id() { return "combine"; }
    @Override public Plant plant(int l) { return new CombinedPlant(); }
    @Override protected void unfold(int l, Rig r) { double[] at = {0.5, 1.6, 0, 1.2, 2.2, 3.0}; for (int i = 0; i < ALL.length; i++) ALL[i].rig(r, at[i]); }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -8, 0, -26, 19, 0, 25);
            // the air house stands on legs; the air goes up behind the louvres and down into the turbine
            p.stage(Stage.SHELL).walls(HULL, -6, 6, -26, 6, 15, -18).box(HULL, -6, 15, -26, 6, 15, -18).box(HULL, -6, 6, -26, 6, 6, -18).box(RADIATOR, -5, 7, -26, 5, 14, -26).box(HULL, -4, 1, -20, 4, 8, -18); for (int s = -1; s < 2; s += 2) p.box(RADIATOR, 6 * s, 8, -24, 6 * s, 13, -20);
            p.stage(Stage.FRAME).posts(FRAME, -6, 1, -26, 6, 15, -18).box(FRAME, 0, 7, -26, 0, 14, -26).frame(FRAME, -6, 6, -26, 6, 15, -18).box(FRAME, -6, 10, -26, 6, 10, -26); p.stage(Stage.FITTINGS).box(LAMP, -4, 6, -24, 4, 6, -24).box(LAMP, -4, 6, -21, 4, 6, -21);
            // the gas turbine: compressor in copper, burners in gold, the hot wheel
            Kit.casing(p, 0, 5, -17, 2, z -> z == -17 || z == -10 || z == -6 || z == 2 ? FRAME : z > -10 && z < -6 ? CAPTURE : z == -13 || z == -12 ? COIL : WINDOW); FIRST.blocks(p.stage(Stage.MACHINE)); HOT.blocks(p); Kit.axle(p, 0, 5, -10, -4); p.box(HULL, -3, 1, -17, 3, 1, 2).box(FRAME, -1, 4, -16, 1, 6, -15).box(FRAME, -1, 4, 0, 1, 6, 1);
            // wider and wider: the boiler
            p.stage(Stage.SHELL); for (int i = 0; i < 4; i++) { p.walls3(HULL, 0, 5 + i / 2, 4 + i, 3 + i, 3 + i); } Kit.house(p, -7, 1, 7, 7, 16, 21, 5); p.stage(Stage.MACHINE); for (int s = -1; s < 2; s += 2) for (int i = 0; i < 3; i++) { int z = 8 + 5 * i - i / 2; p.box(RADIATOR, 7 * s, 4, z, 7 * s, 13, z + 3); }
            p.stage(Stage.SHELL).box(HULL, -5, 17, 9, 5, 19, 11).box(FRAME, -2, 17, 9, -2, 19, 11).box(FRAME, 2, 17, 9, 2, 19, 11); Kit.stack(p, 0, 17, 17, 38);
            // live steam in a duct of hull, over the yard and down
            p.stage(Stage.LINES).box(HULL, 6, 18, 10, 9, 18, 10).box(HULL, 9, 18, 3, 9, 18, 9).box(HULL, 10, 18, 3, 14, 18, 3).box(HULL, 14, 9, 3, 14, 17, 3).box(FRAME, 9, 1, 3, 9, 17, 3);
            // the steam turbine: its front opens towards the yard
            Kit.casing(p, 14, 5, -11, 5, z -> z == -11 || z == -7 || z == 0 || z == 5 ? FRAME : z == -9 || z == -3 || z == -2 ? COIL : WINDOW); STEAM.blocks(p.stage(Stage.MACHINE)); LOW.blocks(p); Kit.axle(p, 14, 5, -5, -5); p.box(HULL, 11, 1, -11, 17, 1, 5).box(FRAME, 13, 4, -8, 15, 6, -6).box(FRAME, 13, 4, 1, 15, 6, 4).stage(Stage.SHELL).box(HULL, 12, 3, 5, 16, 7, 5);
            // the condenser with two fans that lie flat in its roof
            Kit.house(p, 10, 1, 8, 18, 10, 24, 8); p.stage(Stage.SHELL).box(FRAME, 11, 10, 9, 17, 10, 15).box(FRAME, 11, 10, 17, 17, 10, 23).clear(12, 10, 10, 16, 10, 14).clear(12, 10, 18, 16, 10, 22); FAN.blocks(p.stage(Stage.MACHINE)); FAN2.blocks(p); for (int c : new int[]{12, 20}) p.box(FRAME, 11, 9, c, 17, 9, c); p.box(RADIATOR, 18, 3, 9, 18, 7, 15).box(RADIATOR, 18, 3, 17, 18, 7, 23).box(RADIATOR, 11, 3, 24, 17, 7, 24);
            // the control room looks over the yard between both machines
            Kit.house(p, 10, 1, -26, 18, 6, -19, 7); p.stage(Stage.FITTINGS).box(WINDOW, 12, 3, -26, 16, 4, -26).box(WINDOW, 12, 3, -19, 16, 4, -19).box(WINDOW, 10, 3, -24, 10, 4, -21).box(LAMP, 11, 5, -26, 17, 5, -26).clear(10, 1, -20, 10, 2, -20).set(CONTROL, 4, 10, 3, -20).stage(Stage.LINES).box(HULL, 7, 1, -5, 7, 1, -1); for (int i = 0; i < 4; i++) p.set(POWER, 5, 17, 2, -9 + 4 * i); p.set(PORT, 4, -6, 2, -18).set(PORT, 4, -3, 2, -8);
        });
        for (var r : ALL) r.parts(b, "core");
        b.joint("fire", null, "core", new Matrix4f().translation(0.5f, 5.5f, -7.5f), c -> c.light(2).around(8, () -> c.px(-4, 20, -20, 4, 30, 20))); Kit.axle(b, "core", "shaft", 0, 5, -10, -4); Kit.axle(b, "core", "shaft2", 14, 5, -5, -5);
        b.spot("core", "core", 10.5, 3.5, -19.5, -1, 0, 0); for (int i = 0; i < 4; i++) b.spot("port", "core", 17.5, 2.5, -8.5 + 4 * i, 1, 0, 0); b.spot("supply", "core", -5.5, 2.5, -17.5, -1, 0, 0).room(-8, 0, -27, 19, 20, 25); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        double g = v.angle[3], s = v.angle[4]; FIRST.spin(p, g); HOT.spin(p, g); STEAM.spin(p, s); LOW.spin(p, s); FAN.spin(p, s * 0.45); FAN2.spin(p, -s * 0.45); p.more("shaft").rotateZ((float) -g); p.more("shaft2").rotateZ((float) -s); p.glow(1, v.value[2]); float f = (float) v.value[5]; p.more("fire").scale(Math.max(0.001f, f), Math.max(0.001f, f), Math.max(0.001f, 0.4f + 0.6f * f) * (f > 0.002f ? 1 : 0.001f)); p.glow(2, v.value[5] * (0.92 + 0.08 * Math.sin(v.clock * 31)));
    }
}
