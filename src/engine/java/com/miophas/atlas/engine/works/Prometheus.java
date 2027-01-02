// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * PROMETHEUS. A square derrick over a shaft. The head drives a string of pipe twenty-four blocks down, lets go and comes up; a new
 * pipe, that has risen out of the ground in its cage meanwhile, is pushed through the open side and the head takes it.
 */
public final class Prometheus extends Base {
    private static final int RUN = 24, CAGE = 10, DEEP = 9;
    @Override public String id() { return "prometheus"; }
    @Override public Plant plant(int l) { return new DrillPlant(); }
    @Override protected void unfold(int l, Rig r) {
        for (int s = 0; s < 4; s++) r.slide("bed" + s, 0.3 + 0.25 * s, 1.8 + 0.25 * s, Way.HEAVY, 0, -16, 0); for (int k = 0; k < 4; k++) { int[] o = Kind.OUT[2 + k]; r.slide("guide" + k, 2.8 + 0.1 * k, 3.6 + 0.1 * k, Way.HEAVY, o[0] * 14, 0, o[2] * 14); } for (int i = 0; i < 2; i++) r.slide("claw" + i, 3.4, 4.2, Way.HEAVY, -11, 0, 0);
    }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -11, 0, -11, 20, 0, 11).clear(-3, 0, -3, 3, 0, 3).clear(CAGE, 0, 0, CAGE, 0, 0);
            // the shaft under the derrick: lined, lit, with a hole in which the string can turn
            p.walls(HULL, -4, -DEEP, -4, 4, -1, 4).box(BASE, -3, -DEEP, -3, 3, -DEEP, 3).clear(-1, -DEEP, -1, 1, -DEEP, 1).stage(Stage.FRAME).posts(FRAME, -4, -DEEP, -4, 4, -1, 4).walls(FRAME, -4, -1, -4, 4, -1, 4).stage(Stage.FITTINGS).four(() -> p.box(LAMP, -2, -4, -4, 2, -4, -4));
            // the derrick gets narrower twice; the side to the cage is open as high as a pipe is long
            p.stage(Stage.FRAME); int[][] leg = {{8, 1, 14}, {7, 15, 26}, {6, 27, 38}}; for (var g : leg) { p.stage(Stage.SHELL).four(() -> p.box(HULL, -g[0], g[1], -g[0], -g[0] + 1, g[2], -g[0] + 1)).stage(Stage.FRAME); p.walls(FRAME, -g[0], g[2], -g[0], g[0], g[2], g[0]).walls(FRAME, -g[0] + 1, g[2], -g[0] + 1, g[0] - 1, g[2], g[0] - 1); } for (int y : new int[]{7, 20, 32}) { int g = y < 15 ? 8 : y < 27 ? 7 : 6; p.walls(FRAME, -g, y, -g, g, y, g); } p.clear(5, 2, -1, 9, RUN + 2, 1);
            p.stage(Stage.SHELL).box(HULL, -6, 1, 8, 6, 6, 8).box(HULL, -6, 1, -8, 6, 6, -8).box(HULL, -8, 1, -6, -8, 6, 6).stage(Stage.FITTINGS).box(WINDOW, -4, 2, 8, 4, 4, 8).box(WINDOW, -4, 2, -8, 4, 4, -8).stage(Stage.LINES); for (int s = -1; s < 2; s += 2) p.box(COIL, 2, 0, 2, 4 * s, 0, 37, 4 * s).box(FRAME, 0, 14, 5 * s, 0, 14, 6 * s).box(FRAME, 0, 26, 5 * s, 0, 26, 5 * s).box(FRAME, 0, 38, 5 * s, 0, 38, 4 * s).box(FRAME, 0, 1, 4 * s, 0, 1, 4 * s);
            // the crown with its winches
            p.stage(Stage.SHELL).walls(HULL, -5, 39, -5, 5, 43, 5).box(HULL, -5, 43, -5, 5, 43, 5).box(HULL, -5, 39, -5, 5, 39, 5).clear(-1, 39, -1, 1, 39, 1).stage(Stage.FRAME).frame(FRAME, -5, 39, -5, 5, 43, 5).stage(Stage.FITTINGS).four(() -> p.box(WINDOW, -3, 40, -5, 3, 42, -5)).stage(Stage.MACHINE); Kit.axle(p, 0, 41, -3, 3); p.box(COIL, 3, -1, 40, -4, 1, 42, -4).box(COIL, 3, -1, 40, 4, 1, 42, 4).stage(Stage.FITTINGS).box(LAMP, -2, 44, -2, 2, 44, 2);
            // the table, its bed of four beams, the string and the head
            p.stage(Stage.MACHINE).walls(FRAME, -3, 1, -3, 3, 1, 3).walls(HULL, -2, 1, -2, 2, 1, 2).box(DRIVE, 1, -1, 1, -1, 1, 1, 1).box(DRIVE, 1, 0, 2, 0, 0, 1 + RUN, 0); int t = RUN + 2; p.box(HULL, -2, t, -2, 2, t + 4, 2).walls(FRAME, -2, t, -2, 2, t, 2).walls(FRAME, -2, t + 4, -2, 2, t + 4, 2).walls(COIL, -2, t + 2, -2, 2, t + 2, 2).posts(FRAME, -2, t, -2, 2, t + 4, 2);
            // the cage of the next pipe, and the two pushers behind it
            p.stage(Stage.FRAME).posts(FRAME, CAGE - 1, 1, -2, CAGE + 1, RUN + 4, 2); for (int y : new int[]{1, 12, RUN + 4}) p.box(FRAME, CAGE - 1, y, -2, CAGE + 1, y, -2).box(FRAME, CAGE - 1, y, 2, CAGE + 1, y, 2); p.box(FRAME, CAGE + 1, 1, -1, CAGE + 1, 1, 1).box(FRAME, CAGE - 1, RUN + 4, -1, CAGE + 1, RUN + 4, 1).stage(Stage.SHELL); for (int s = -1; s < 2; s += 2) p.box(HULL, CAGE, 2, 2 * s, CAGE, 11, 2 * s).box(HULL, CAGE, 13, 2 * s, CAGE, RUN + 3, 2 * s);
            p.stage(Stage.FRAME).posts(FRAME, CAGE + 3, 1, -1, CAGE + 9, 20, 1).stage(Stage.MACHINE); for (int y : new int[]{7, 20}) { p.box(HULL, CAGE + 1, y, 0, CAGE + 9, y, 0).stage(Stage.FRAME).walls(FRAME, CAGE + 3, y + 1, -1, CAGE + 9, y + 1, 1).walls(FRAME, CAGE + 3, y - 1, -1, CAGE + 9, y - 1, 1).stage(Stage.MACHINE); } p.clear(CAGE + 1, 1, 0, CAGE + 1, 1, 0);
            p.stage(Stage.GROUND).box(DRIVE, 1, CAGE, -1 - RUN, 0, CAGE, -1, 0);
            // the silo for the ore, the pumps and the house of the crew
            Kit.house(p, -10, 1, -20, -2, 11, -12, 4); p.stage(Stage.GROUND).box(BASE, -11, 0, -21, 20, 0, -12).stage(Stage.FITTINGS).box(WINDOW, -6, 3, -20, -6, 9, -20).set(PORT, 2, -8, 2, -20).set(PORT, 2, -4, 2, -20).stage(Stage.LINES).box(HULL, -6, 9, -12, -6, 9, -9).box(HULL, -6, 7, -8, -6, 9, -8);
            p.stage(Stage.MACHINE); for (int i = 0; i < 3; i++) p.box(HULL, 1 + 3 * i, 1, -18, 2 + 3 * i, 3, -14).box(PISTON, 2, 1 + 3 * i, 2, -18, 2 + 3 * i, 2, -18).box(COIL, 3, 1 + 3 * i, 1, -16, 2 + 3 * i, 3, -16); Kit.house(p, 12, 1, -20, 19, 6, -13, 7); p.stage(Stage.FITTINGS).box(WINDOW, 13, 3, -13, 18, 4, -13).box(WINDOW, 12, 3, -18, 12, 4, -15).box(LAMP, 13, 5, -13, 18, 5, -13).set(CONTROL, 2, 15, 3, -20); for (int i = 0; i < 4; i++) p.set(POWER, 5, 19, 2, -19 + 2 * i);
        });
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f(); int t = RUN + 2;
        int[][] bed = {{-2, -2, 1, -2}, {2, -2, 2, 1}, {-1, 2, 2, 2}, {-2, -1, -2, 2}}; b.opens(-2, 1, -2, 2, 1, 2); for (int s = 0; s < 4; s++) { var e = bed[s]; b.joint("bed" + s, null, "core", none, c -> c.skin("steel_dark").blocks(skin, g, e[0], 1, e[1], e[2], 1, e[3], 0, 0, 0)); }
        b.joint("table", null, "core", new Matrix4f().translation(0.5f, 0, 0.5f), c -> { c.skin("steel_dark"); for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++) if (x != 0 || z != 0) c.carve(skin, g, x, 1, z, 0.5, 0, 0.5); });
        b.opens(0, 1, 0, 0, 1 + RUN, 0).joint("pipe", null, "core", new Matrix4f().translation(0.5f, 0, 0.5f), c -> { c.skin("steel_dark"); for (int y = 1; y <= 1 + RUN; y++) c.carve(skin, g, 0, y, 0, 0.5, 0, 0.5); });
        // the next pipe stands in its own hole under the cage until the head has gone down
        b.opens(CAGE, -1 - RUN, 0, CAGE, -1, 0).joint("next", null, "core", new Matrix4f().translation(CAGE + 0.5f, 0, 0.5f), c -> { c.skin("steel_dark"); for (int y = -1 - RUN; y < 0; y++) c.carve(skin, g, CAGE, y, 0, CAGE + 0.5, 0, 0.5); });
        b.opens(-2, t, -2, 2, t + 4, 2).joint("head", null, "core", none, c -> c.skin("steel_dark").blocks(skin, g, -2, t, -2, 2, t + 4, 2, 0, 0, 0)); for (int k = 0; k < 4; k++) { int[] o = Kind.OUT[2 + k]; double x = 8 + o[0] * 32, z = 8 + o[2] * 32, u = o[0] != 0 ? 7 : 12, w = o[2] != 0 ? 7 : 12; b.joint("guide" + k, "head", "core", none, c -> c.sleeve(true).skin("steel", "amber").px(x - u, 16 * t + 50, z - w, x + u, 16 * t + 62, z + w)); }
        for (int i = 0; i < 2; i++) { int y = i == 0 ? 7 : 20; b.opens(CAGE + 1, y, 0, CAGE + 9, y, 0).joint("push" + i, null, "core", none, c -> c.skin("steel_dark").blocks(skin, g, CAGE + 1, y, 0, CAGE + 9, y, 0, 0, 0, 0)); b.joint("claw" + i, "push" + i, "core", none, c -> { c.sleeve(true).skin("steel", "amber"); for (int s = -1; s < 2; s += 2) c.px(16 * CAGE + 17, 16 * y + 4, 8 + s * 6 - 1.5, 16 * CAGE + 30, 16 * y + 12, 8 + s * 6 + 1.5); }); }
        for (int s = -1; s < 2; s += 2) b.joint("rope" + s, null, "core", new Matrix4f().translation(0.5f + s * 0.35f, 41.5f, 0.5f), c -> c.sleeve(true).skin("steel_dark").px(-1.5, -16, -1.5, 1.5, 0, 1.5)); Kit.axle(b, "core", "drum", 0, 41, -3, 3);
        b.spot("core", "core", 15.5, 3.5, -19.5, 0, 0, -1); for (int i = 0; i < 4; i++) b.spot("port", "core", 19.5, 2.5, -18.5 + 2 * i, 1, 0, 0); b.spot("goods", "core", -7.5, 2.5, -19.5, 0, 0, -1).spot("goods", "core", -3.5, 2.5, -19.5, 0, 0, -1).room(-11, -DEEP, -21, 20, 45, 11).room(CAGE, -1 - RUN, 0, CAGE, -1, 0); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        int phase = Math.round(v.value[0]); float down = (v.value[1] - 1) * RUN, turn = (float) v.angle[3], arm = v.value[4]; boolean mine = phase == 0 || phase == 1;
        p.more("head").translate(0, down, 0); p.more("pipe").translate(0, mine ? down : -RUN, 0).rotateY(turn); p.more("table").rotateY(turn); for (int s = -1; s < 2; s += 2) p.more("rope" + s).scale(1, (41.5f - RUN - 7 - down) * rope(v), 1); p.more("drum").rotateZ(down * 2);
        // the next pipe rises as the head goes down; then it goes to the middle, and when the head has it, it is the pipe
        p.more("next").translate(phase == 4 ? -CAGE * arm : 0, (RUN + 2) * (mine ? 1 - v.value[1] : 1), 0); for (int i = 0; i < 2; i++) p.more("push" + i).translate(-CAGE * arm, 0, 0); p.glow(1, v.value[2]);
    }
}
