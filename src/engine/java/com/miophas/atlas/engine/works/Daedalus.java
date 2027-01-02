// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * DAEDALUS. A hall of glass and steel with six tables, two furnaces, racks and a crane. At each table stands a square column: two
 * halves side by side, that fold out into an arm. When there is no work it is a column again.
 */
public final class Daedalus extends Base {
    private static final int X0 = -24, X1 = 26, Z = 14, ROOF = 17, RAIL = 12; private static final float LONG = 2, TIP = 3, LIFT = 5 / 16f;
    @Override public String id() { return "daedalus"; }
    @Override public Plant plant(int l) { return new FactoryPlant(); }
    private static int tx(int i) { return -15 + 15 * (i % 3); } private static int side(int i) { return i < 3 ? -1 : 1; }
    @Override protected void unfold(int l, Rig r) { for (int i = 0; i < 6; i++) { double t = 0.4 + 0.35 * i; r.slide("turret" + i, t, t + 1, Way.HEAVY, 0, LIFT * 16, 0).slide("tool" + i, t + 3.2, t + 3.8, Way.SNAP, 0, -8, 0).slide("wait" + i, t + 1, t + 3.2, Way.EVEN, 0, 1, 0); } }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, X0 - 2, 0, -Z - 2, X1 + 2, 0, Z + 2);
            // the hall: a bay every ten blocks, glass between, a roof with skylights
            p.stage(Stage.SHELL).walls(HULL, X0, 1, -Z, X1, ROOF, Z).box(HULL, X0, ROOF, -Z, X1, ROOF, Z); for (int s = -1; s < 2; s += 2) for (int i = 0; i < 5; i++) { int a = X0 + 10 * i + 1; p.box(WINDOW, a + 1, 3, s * Z, a + 7, 10, s * Z).box(LAMP, a + 1, 15, s * Z, a + 7, 15, s * Z); } for (int i = 0; i < 5; i++) { int a = X0 + 10 * i + 1; for (int s = -1; s < 2; s += 2) p.box(WINDOW, a + 1, ROOF, s * 3 - 1, a + 7, ROOF, s * 3 + 1).walls(HULL, a + 1, ROOF + 1, s * 10 - 2, a + 7, ROOF + 2, s * 10 + 2).box(RADIATOR, 1, a + 2, ROOF + 2, s * 10 - 1, a + 6, ROOF + 2, s * 10 + 1); }
            for (int t = -1; t < 2; t += 2) for (int i = 0; i < 5; i++) p.stage(Stage.FITTINGS).box(LAMP, X0 + 10 * i + 2, ROOF - 1, 8 * t, X0 + 10 * i + 8, ROOF - 1, 8 * t).box(LAMP, X0 + 10 * i + 2, 0, 3 * t, X0 + 10 * i + 8, 0, 3 * t);
            p.stage(Stage.SHELL).clear(X0 + 1, ROOF, -5, X1 - 1, ROOF, 5).walls(HULL, X0, ROOF + 1, -6, X1, ROOF + 4, 6).box(HULL, X0, ROOF + 4, -6, X1, ROOF + 4, 6).stage(Stage.FITTINGS); for (int s = -1; s < 2; s += 2) for (int i = 0; i < 5; i++) p.box(WINDOW, X0 + 10 * i + 2, ROOF + 1, 6 * s, X0 + 10 * i + 8, ROOF + 3, 6 * s); p.stage(Stage.FRAME).frame(FRAME, X0, ROOF + 1, -6, X1, ROOF + 4, 6); for (int i = 0; i <= 5; i++) { int a = X0 + 10 * i; p.box(FRAME, a, ROOF, -6, a, ROOF + 4, -6).box(FRAME, a, ROOF, 6, a, ROOF + 4, 6).box(FRAME, a, ROOF + 4, -6, a, ROOF + 4, 6).box(FRAME, a, ROOF, -5, a, ROOF, 5); }
            p.stage(Stage.GROUND).box(BASE, X0 - 9, 0, -7, X0 - 3, 0, 7).stage(Stage.SHELL).box(HULL, X0 - 7, 11, -6, X0 - 1, 11, 6).stage(Stage.FRAME).walls(FRAME, X0 - 7, 11, -6, X0 - 1, 11, 6).box(FRAME, X0 - 7, 1, -6, X0 - 7, 10, -6).box(FRAME, X0 - 7, 1, 6, X0 - 7, 10, 6).stage(Stage.FITTINGS).box(LAMP, X0 - 4, 11, -4, X0 - 4, 11, 4).stage(Stage.SHELL);
            p.stage(Stage.FRAME); for (int i = 0; i <= 5; i++) { int a = X0 + 10 * i; p.box(FRAME, a, 1, -Z, a, ROOF, -Z).box(FRAME, a, 1, Z, a, ROOF, Z).box(FRAME, a, ROOF, -Z, a, ROOF, Z); } p.walls(FRAME, X0, ROOF, -Z, X1, ROOF, Z).walls(FRAME, X0, RAIL, -Z, X1, RAIL, Z).walls(FRAME, X0, 1, -Z, X1, 1, Z); for (int s = -1; s < 2; s += 2) p.box(FRAME, X0 + 1, RAIL - 1, s * (Z - 1), X1 - 1, RAIL - 1, s * (Z - 1)).box(FRAME, 5, X0 + 1, 1, 5 * s, X0 + 1, 1, 5 * s);
            // the gate to the west with goods on both sides, lamps along the middle
            p.stage(Stage.SHELL).clear(X0, 1, -3, X0, 8, 3).stage(Stage.FRAME).box(FRAME, X0, 1, -4, X0, 9, -4).box(FRAME, X0, 1, 4, X0, 9, 4).box(FRAME, X0, 9, -4, X0, 9, 4).stage(Stage.FITTINGS).box(LAMP, X0, 10, -3, X0, 10, 3).set(CONTROL, 4, X0, 3, 6).set(PORT, 4, X0, 2, -7).set(PORT, 4, X0, 2, -9).set(PORT, 4, X0, 2, 9).set(PORT, 4, X0, 2, 11); for (int i = 0; i < 4; i++) p.set(POWER, 5, X1, 2, -6 + 4 * i); for (int i = 0; i < 5; i++) p.box(LAMP, X0 + 10 * i + 2, ROOF + 3, 0, X0 + 10 * i + 8, ROOF + 3, 0);
            for (int i = 0; i < 6; i++) { int x = tx(i), s = side(i); p.stage(Stage.MACHINE).box(FRAME, x - 2, 1, 7 * s, x + 2, 1, 9 * s).box(HULL, x - 1, 1, 8 * s, x + 1, 1, 8 * s).box(HULL, x - 3, 1, 10 * s, x - 3, 2, 10 * s).set(CONTROL, s < 0 ? 3 : 2, x - 3, 2, 10 * s).box(BASE, x - 1, 1, 10 * s, x + 1, 1, 12 * s).box(DRIVE, 1, x, 2, 11 * s, x, 4, 11 * s); p.box(RADIATOR, 1, x - 1, 0, 5 * s, x + 1, 0, 5 * s); }
            for (int s = -1; s < 2; s += 2) { int z = 5 * s; p.stage(Stage.MACHINE).walls(HULL, 19, 1, z - 2, 23, 5, z + 2).box(HULL, 19, 5, z - 2, 23, 5, z + 2).walls(COIL, 19, 3, z - 2, 23, 3, z + 2).posts(FRAME, 19, 1, z - 2, 23, 5, z + 2).box(CAPTURE, 19, 2, z - 1, 19, 4, z + 1).box(FRAME, 21, 6, z, 21, 7, z); for (int i = 0; i < 3; i++) p.stage(Stage.FITTINGS).box(FRAME, -22, 1 + 3 * i, 9 * s, -19, 1 + 3 * i, 12 * s).box(i == 1 ? COIL : HULL, -22, 2 + 3 * i, 10 * s, -20, 2 + 3 * i, 12 * s); }
            // the crane: two beams with a gap for the rope, a trolley on top, a magnet below
            p.stage(Stage.MACHINE).box(FRAME, 3, -1, RAIL, 1 - Z, -1, RAIL, Z - 1).box(FRAME, 3, 1, RAIL, 1 - Z, 1, RAIL, Z - 1).set(FRAME, 0, RAIL, 1 - Z).set(FRAME, 0, RAIL, Z - 1).box(HULL, -1, RAIL + 1, -1, 1, RAIL + 2, 1).box(COIL, 1, -1, RAIL - 2, -1, 1, RAIL - 2, 1);
        });
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f();
        b.opens(-1, RAIL, 1 - Z, 1, RAIL, Z - 1).joint("bridge", null, "core", none, c -> c.skin("steel_dark").blocks(skin, g, -1, RAIL, 1 - Z, -1, RAIL, Z - 1, 0, 0, 0).blocks(skin, g, 1, RAIL, 1 - Z, 1, RAIL, Z - 1, 0, 0, 0).blocks(skin, g, 0, RAIL, 1 - Z, 0, RAIL, 1 - Z, 0, 0, 0).blocks(skin, g, 0, RAIL, Z - 1, 0, RAIL, Z - 1, 0, 0, 0));
        b.opens(-1, RAIL + 1, -1, 1, RAIL + 2, 1).joint("trolley", "bridge", "core", none, c -> c.blocks(skin, g, -1, RAIL + 1, -1, 1, RAIL + 2, 1, 0, 0, 0)).opens(-1, RAIL - 2, -1, 1, RAIL - 2, 1).joint("hook", "trolley", "core", none, c -> c.blocks(skin, g, -1, RAIL - 2, -1, 1, RAIL - 2, 1, 0, 0, 0)).joint("rope", "trolley", "core", new Matrix4f().translation(0.5f, RAIL + 1, 0.5f), c -> c.sleeve(true).skin("steel_dark").px(-2, -16, -2, 2, 0, 2));
        for (int i = 0; i < 6; i++) { int x = tx(i), z = 11 * side(i); double ox = x + 0.5, oz = z + 0.5; b.opens(x, 2, z, x, 4, z).joint("turret" + i, null, "core", new Matrix4f().translation((float) ox, 2.5f, (float) oz), c -> c.sleeve(true).skin("steel_dark").px(-5, -14, -5, 5, -6, 5));
            b.joint("wait" + i, null, "core", none, c -> { });   // no body: its way is the share of the folded arm in the movement
            b.joint("upper" + i, "turret" + i, "core", new Matrix4f(), c -> { c.skin("silver"); for (int y = 2; y < 5; y++) c.carve(skin, g, x, y, z, 0, 0, 0, 8, 16, 16, ox, 2.5, oz); c.sleeve(true).skin("steel", "amber").px(-4.5, -3, -3, 4.5, 3, 3).px(-4.5, 29, -3, 4.5, 35, 3); });
            b.joint("fore" + i, "upper" + i, "core", new Matrix4f().translation(0, LONG, 0), c -> { c.skin("steel"); for (int y = 2; y < 5; y++) c.carve(skin, g, x, y, z, 8, 0, 0, 16, 16, 16, ox, 4.5, oz); });
            b.joint("tool" + i, "fore" + i, "core", new Matrix4f(), c -> c.sleeve(true).skin("steel_dark", "copper").px(2, -39.5, -2, 6, -28, 2)); b.joint("spark" + i, "fore" + i, "core", new Matrix4f().translation(0.25f, -TIP, 0), c -> c.light(3).px(-1.5, -1.5, -1.5, 1.5, 1.5, 1.5)); }
        for (int s = -1; s < 2; s += 2) b.joint("fire" + (s + 1) / 2, null, "core", new Matrix4f().translation(19, 3.5f, 5 * s + 0.5f), c -> c.light(2).px(-1, -20, -20, 1, 20, 20));
        b.spot("core", "core", X0 + 0.5, 3.5, 6.5, -1, 0, 0); for (int i = 0; i < 4; i++) b.spot("port", "core", X1 + 0.5, 2.5, -5.5 + 4 * i, 1, 0, 0); for (int z : new int[]{-7, -9, 9, 11}) b.spot("goods", "core", X0 + 0.5, 2.5, z + 0.5, -1, 0, 0); b.room(X0 - 9, 0, -Z - 2, X1 + 2, ROOF + 4, Z + 2); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        float x = (v.value[3] - 13) * 2, z = (v.value[4] - 6) * 2, y = v.value[5] * 6; boolean live = v.open >= unfold(l) - 1e-6; if (!live) { x = 0; z = 0; y = 0; } p.more("bridge").translate(x, 0, 0); p.more("trolley").translate(0, 0, z); p.more("hook").translate(0, -y, 0); p.more("rope").scale(1, (2 + y) * rope(v), 1); p.glow(1, v.value[1]);
        for (int i = 0; i < 6; i++) { int s = side(i); double out = p.more("wait" + i).m31() * 16, busy = live ? v.value[7 + i] : 0, beat = v.angle[13 + i];
            // where the tool is: over the table, from one spot of the work to the next, down and up again
            double reach = 3.1 - 0.5 * busy + 0.45 * busy * Math.sin(beat * 0.5), high = 1.6 - busy * (1.35 - 0.5 * Math.abs(Math.sin(beat))), yaw = busy * 0.22 * Math.sin(beat * 0.37); double d = Math.sqrt(reach * reach + high * high), a = Math.atan2(reach, high), e = Math.acos(Math.clamp((LONG * LONG + TIP * TIP - d * d) / (2 * LONG * TIP), -1, 1)), u = Math.acos(Math.clamp((LONG * LONG + d * d - TIP * TIP) / (2 * LONG * d), -1, 1));
            double w = out * out * (3 - 2 * out), up = (a - u) * w, bend = -e * w; p.more("turret" + i).rotateY((float) (yaw * w)); p.more("upper" + i).rotateX((float) (s < 0 ? up : -up)); p.more("fore" + i).rotateX((float) (s < 0 ? bend : -bend)); p.more("spark" + i).scale(busy > 0.9 && Math.sin(beat) < -0.2 ? 1 : 0.0001f); }
        for (int k = 0; k < 2; k++) p.more("fire" + k).scale(v.value[2] > 0.02f ? 1 : 0.0001f); p.glow(2, v.value[2] * 1.3); p.glow(3, 1.4);
    }
}
