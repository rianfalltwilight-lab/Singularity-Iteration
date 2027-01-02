// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * TETHYS. A square reservoir on buttresses, high over a pool in the ground. Slits of glass show from every side how high the water
 * stands. Two machines lie in the roof of the hall between them, and two gates let the water into the pool.
 */
public final class Tethys extends Base {
    /** Half the width of the reservoir, its top, the floor of the pool and the middle of it. */
    private static final int R = 12, TOP = 26, DEEP = 6, POOL = -40; private static final float WATER = TOP - 4;
    private static final Rotor LEFT = new Rotor("left", -6, 10, -24, 1, 4, true), RIGHT = new Rotor("right", 6, 10, -24, 1, 4, true);
    @Override public String id() { return "tethys"; }
    @Override public Plant plant(int l) { return new PumpPlant(); }
    @Override protected void unfold(int l, Rig r) { LEFT.rig(r, 0.3); RIGHT.rig(r, 1.1); for (int i = 0; i < 2; i++) r.slide("bolt" + i, 0.3 + 0.3 * i, 0.9 + 0.3 * i, Way.SNAP, 0, 5, 0); }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            // the reservoir: a wall with four times three buttresses that step back twice
            p.stage(Stage.GROUND).box(BASE, -16, 0, -33, 16, 0, 16).box(BASE, 17, 0, -31, 22, 0, -17).box(BASE, 1 - R, 1, 1 - R, R - 1, 1, R - 1).stage(Stage.SHELL).walls(HULL, -R, 1, -R, R, TOP, R).four(() -> { for (int t : new int[]{-R, -4, 3, R - 1}) p.box(HULL, t, 1, -R - 3, t + 1, 8, -R - 1).box(HULL, t, 9, -R - 2, t + 1, 17, -R - 1).box(HULL, t, 18, -R - 1, t + 1, TOP - 2, -R - 1); });
            p.stage(Stage.FRAME).walls(FRAME, -R, 1, -R, R, 1, R).walls(FRAME, -R, TOP, -R, R, TOP, R).posts(FRAME, -R, 1, -R, R, TOP, R).stage(Stage.SHELL).walls(BASE, -R - 1, TOP - 1, -R - 1, R + 1, TOP - 1, R + 1).stage(Stage.FITTINGS).four(() -> { p.box(WINDOW, -1, 3, -R, 1, TOP - 3, -R); for (int t : new int[]{-2, 2}) p.box(FRAME, t, 2, -R, t, TOP - 2, -R); p.box(FRAME, -1, 2, -R, 1, 2, -R).box(FRAME, -1, TOP - 2, -R, 1, TOP - 2, -R).box(LAMP, -9, TOP - 2, -R, -6, TOP - 2, -R).box(LAMP, 6, TOP - 2, -R, 9, TOP - 2, -R); });
            // two pipes down the front into the hall
            p.stage(Stage.LINES); for (int s = -1; s < 2; s += 2) { int x = s < 0 ? -9 : 7; p.box(HULL, x, 2, -R - 5, x + 2, 15, -R - 3).box(HULL, x, 13, -R - 2, x + 2, 15, -R - 1).walls(FRAME, x, 6, -R - 5, x + 2, 6, -R - 3).walls(FRAME, x, 11, -R - 5, x + 2, 11, -R - 3).box(FRAME, x, 1, -R - 5, x + 2, 1, -R - 3); }
            // the hall with both machines in its roof
            Kit.house(p, -R, 1, -30, R, 10, -18, 6); for (int s = -1; s < 2; s += 2) { int x = 6 * s; p.stage(Stage.FRAME).walls(FRAME, x - 4, 10, -28, x + 4, 10, -20).clear(x - 3, 10, -27, x + 3, 10, -21).stage(Stage.SHELL).walls(HULL, x - 3, 10, -27, x + 3, 10, -21).stage(Stage.MACHINE); p.walls(COIL, x - 3, 8, -27, x + 3, 8, -21).posts(FRAME, x - 3, 1, -27, x + 3, 9, -21).walls(HULL, x - 2, 1, -26, x + 2, 3, -22).box(FRAME, x - 2, 4, -24, x + 2, 4, -24).box(FRAME, x, 4, -26, x, 4, -22).box(FRAME, x, 5, -24, x, 6, -24); }
            LEFT.blocks(p.stage(Stage.MACHINE)); RIGHT.blocks(p); p.stage(Stage.FITTINGS); for (int s = -1; s < 2; s += 2) p.box(WINDOW, R * s, 4, -29, R * s, 7, -25).box(WINDOW, R * s, 4, -23, R * s, 7, -19); p.box(WINDOW, -2, 5, -30, 2, 7, -30).box(LAMP, 0, 9, -29, 0, 9, -19).stage(Stage.LINES); for (int i = 0; i < 4; i++) p.set(POWER, 4, -R, 2, -28 + 3 * i);
            // the gates: each hangs in a frame before its mouth
            for (int s = -1; s < 2; s += 2) { int x = 7 * s; p.clear(x - 2, 1, -30, x + 2, 5, -30).stage(Stage.FRAME); for (int k = -1; k < 2; k += 2) p.box(FRAME, x + 3 * k, 1, -32, x + 3 * k, 14, -31); p.box(FRAME, x - 3, 14, -32, x + 3, 14, -31).stage(Stage.SHELL).box(HULL, x - 2, 15, -32, x + 2, 17, -31).stage(Stage.MACHINE).box(COIL, 1, x - 1, 15, -32, x + 1, 17, -31).box(HULL, x - 2, 1, -32, x + 2, 6, -32).box(FRAME, x - 2, 1, -32, x + 2, 1, -32).box(FRAME, x - 2, 6, -32, x + 2, 6, -32).box(FRAME, x - 2, 1, -32, x - 2, 6, -32).box(FRAME, x + 2, 1, -32, x + 2, 6, -32); }
            // the pool
            p.stage(Stage.GROUND).box(BASE, -15, 0, -48, 15, 0, -34).clear(-R, 0, POOL - 6, R, 0, POOL + 6).walls(HULL, -R - 1, -DEEP, POOL - 7, R + 1, -1, POOL + 7).box(BASE, -R, -DEEP, POOL - 6, R, -DEEP, POOL + 6).stage(Stage.FRAME).walls(FRAME, -R - 1, 0, POOL - 7, R + 1, 0, POOL + 7).stage(Stage.FITTINGS).walls(LAMP, -R - 1, -1, POOL - 7, R + 1, -1, POOL + 7);
            // the control room looks along the pool
            Kit.house(p, 15, 1, -29, 21, 6, -19, 10); p.stage(Stage.FITTINGS).box(WINDOW, 17, 3, -29, 19, 4, -29).box(WINDOW, 21, 3, -27, 21, 4, -25).box(LAMP, 21, 5, -28, 21, 5, -20).box(WINDOW, 17, 3, -19, 19, 4, -19).clear(21, 1, -21, 21, 2, -21).set(CONTROL, 5, 21, 3, -23).stage(Stage.LINES).box(HULL, 13, 3, -24, 14, 4, -24);
        });
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f(); LEFT.parts(b, "core"); RIGHT.parts(b, "core");
        for (int i = 0; i < 2; i++) { int x = i == 0 ? -7 : 7; b.opens(x - 2, 1, -32, x + 2, 6, -32).joint("bolt" + i, null, "core", none, c -> c.skin("steel_dark").blocks(skin, g, x - 2, 1, -32, x + 2, 6, -32, 0, 0, 0)); b.joint("rod" + i, null, "core", new Matrix4f().translation(x + 0.5f, 15.5f, -31.5f), c -> { c.sleeve(true).skin("steel"); for (int k = -1; k < 2; k += 2) c.px(k * 20 - 2, -16, -2, k * 20 + 2, 0, 2); }); }
        // the water: a surface, and behind each slit of glass what one sees of its depth. At the bottom all of it is inside the floor
        b.joint("water", null, "core", new Matrix4f().translation(0.5f, 1, 0.5f), c -> { c.sleeve(true).skin("water").px(-183, 6, -183, 183, 7, 183); c.aroundY(4, () -> c.px(-24, 6 - 16 * WATER, -183.5, 24, 6, -182.5)); });
        b.joint("pool", null, "core", new Matrix4f().translation(0.5f, -DEEP, POOL + 0.5f), c -> c.sleeve(true).skin("water").px(-199, 6, -103, 199, 7, 103));
        b.spot("core", "core", 21.5, 3.5, -22.5, 1, 0, 0); for (int i = 0; i < 4; i++) b.spot("port", "core", -R + 0.5, 2.5, -27.5 + 3 * i, -1, 0, 0); b.room(-16, 0, -33, 22, 27, 16).room(-15, 0, -48, 15, 14, -34).room(-R, 1 - DEEP, POOL - 6, R, -1, POOL + 6); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        float up = (float) Math.clamp(v.open / 0.9, 0, 1), gate = 7 * (float) Way.HEAVY.of(Math.clamp(v.value[7], 0, 1)) * up; for (int i = 0; i < 2; i++) { p.more("bolt" + i).translate(0, gate, 0); p.more("rod" + i).scale(1, Math.max(0.004f, up * 8.5f - gate), 1); }
        p.more("water").translate(0, WATER * v.value[1], 0); p.more("pool").translate(0, (DEEP - 0.6f) * v.value[4], 0); LEFT.spin(p, v.angle[3]); RIGHT.spin(p, -v.angle[3]); p.glow(1, v.value[2]);
    }
}
