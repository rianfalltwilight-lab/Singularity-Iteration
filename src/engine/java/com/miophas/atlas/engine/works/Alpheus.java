// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * ALPHEUS, the river under the ground. A tower where the tunnel from the dam comes in, and at each side of it up to three wheels in open bays. Closed,
 * a wheel is a square plate of five by five. Its sixteen outer blocks go out on straight ways, turn to their places, and are the buckets of a wheel; two jets
 * as thick as an arm hit them from both sides, and what falls off runs away in the canal before the house.
 */
public final class Alpheus extends Base {
    /** The wheel: its plane and the height of its middle; the front and the back of the house; the roof. */
    private static final int WHEEL = -7, MID = 6, FRONT = -9, REAR = 6, ROOF = 12, BAY = 12, FIRST = 11, CANAL = -15; private static final double FAR = 3.72;
    @Override public String id() { return "alpheus"; }
    @Override public java.util.List<String> layouts() { return java.util.List.of("2", "4", "6"); }
    @Override public Plant plant(int l) { return new HydroPlant(2 * l + 2); }
    /** The middle of a wheel: pairs from the tower outwards, first right, then left. */
    private static int mid(int i) { return (FIRST + BAY * (i / 2)) * ((i & 1) == 0 ? 1 : -1); }
    /** The sixteen outer blocks of the plate, against the clock from the right. */
    private static final int[][] RING = new int[16][]; static { int n = 0; for (int k = 0; k < 16; k++) { double a = Math.PI / 8 * k, m = Math.max(Math.abs(Math.cos(a)), Math.abs(Math.sin(a))); RING[n++] = new int[]{(int) Math.round(2 * Math.cos(a) / m), (int) Math.round(2 * Math.sin(a) / m)}; } }
    /** By how much a block turns so that the side that looks back in the ring looks back on the wheel. */
    private static double twist(int k) { double a = 22.5 * k; int q = k < 3 || k > 14 ? 0 : k < 7 ? 90 : k < 11 ? 180 : 270; double t = a - q; return t > 180 ? t - 360 : t; }
    @Override protected void unfold(int l, Rig r) {
        for (int i = 0; i < 2 * l + 2; i++) { double t = 0.4 + 0.35 * (i / 2); for (int k = 0; k < 16; k++) { double a = Math.PI / 8 * k, w = 0.03 * k; int[] q = RING[k]; var j = "bucket" + i + "/" + k; r.slide(j, t + w, t + w + 2.1, Way.HEAVY, 16 * (FAR * Math.cos(a) - q[0]), 16 * (FAR * Math.sin(a) - q[1]), 0); if (Math.abs(twist(k)) > 0.1) r.turn(j, t + w + 1.5, t + w + 2.6, Way.HEAVY, twist(k), 0, 0, 1, 16 * q[0], 16 * q[1], 0); }
            for (int s = -1; s < 2; s += 2) r.slide("nozzle" + i + "/" + s, t + 2.9, t + 3.7, Way.HEAVY, -24 * s, 0, 0); }
    }
    @Override protected Drawing make(int l) {
        int wheels = 2 * l + 2; var b = Drawing.builder(); b.zone("core", p -> {
            p.stage(Stage.GROUND).box(BASE, -6, 0, FRONT - 1, 6, 0, 14).box(BASE, -6, 0, CANAL - 3, 6, 0, CANAL); canal(p, -6, 6); p.stage(Stage.GROUND).box(BASE, -2, 0, CANAL, 2, 0, FRONT - 1).stage(Stage.FRAME).box(FRAME, 1, -2, -1, CANAL, 2, -1, CANAL).box(FRAME, 1, -2, -1, FRONT - 1, 2, -1, FRONT - 1);
            // the control house: a door over the bridge, and a large pane from which one sees both rows
            Kit.house(p, -6, 1, FRONT, 6, ROOF, 4, 7); for (int s = -1; s < 2; s += 2) p.stage(Stage.SHELL).box(HULL, 4 * s, 1, FRONT + 1, 6 * s, ROOF - 1, FRONT + 4); p.stage(Stage.FRAME).box(FRAME, 2, -4, 1, FRONT, -4, ROOF, FRONT).box(FRAME, 2, 4, 1, FRONT, 4, ROOF, FRONT).box(FRAME, 1, -3, 5, FRONT, 3, 5, FRONT).box(FRAME, 1, -6, 1, FRONT, 6, 1, FRONT); p.stage(Stage.FITTINGS).box(WINDOW, -3, 6, FRONT, 3, 10, FRONT).clear(-1, 1, FRONT, 1, 3, FRONT).box(LAMP, -1, 4, FRONT, 1, 4, FRONT).set(CONTROL, 2, 3, 2, FRONT).stage(Stage.LINES).set(POWER, 2, -5, 2, FRONT).set(POWER, 2, 5, 2, FRONT); p.stage(Stage.GROUND).box(BASE, -5, 5, FRONT + 1, 5, 5, 3).stage(Stage.FITTINGS).box(LAMP, -5, 11, -2, 5, 11, -2);
            // the tower over the end of the tunnel: slits show how high the water stands in it
            p.stage(Stage.SHELL).walls(HULL, -4, 1, 4, 4, 20, 12).walls(HULL, -3, 21, 5, 3, 26, 11).box(HULL, -3, 26, 5, 3, 26, 11).stage(Stage.FRAME).posts(FRAME, -4, 1, 4, 4, 20, 12).walls(FRAME, -4, 20, 4, 4, 20, 12).walls(FRAME, -3, 26, 5, 3, 26, 11).posts(FRAME, -3, 21, 5, 3, 26, 11).walls(FRAME, -4, ROOF, 4, 4, ROOF, 12).stage(Stage.FITTINGS).four(() -> { }); for (int z = 4; z < 13; z += 8) p.box(WINDOW, -1, ROOF + 2, z, 1, 18, z); for (int x = -4; x < 5; x += 8) p.box(WINDOW, x, ROOF + 6, 7, x, 18, 9); p.walls(LAMP, -3, 23, 5, 3, 23, 11).stage(Stage.FRAME).posts(FRAME, -3, 21, 5, 3, 26, 11); p.stage(Stage.LINES).set(POWER, 3, -2, 2, 12).set(POWER, 3, 2, 2, 12).stage(Stage.GROUND).box(BASE, -3, 1, 5, 3, 1, 11);
        });
        for (int i = 0; i < wheels; i += 2) { int k = i / 2, x0 = 7 + BAY * k; b.zone("pair/" + k, p -> { for (int s = 0; s < 2; s++) { Runnable one = () -> bay(p, x0, k == l); if (s == 0) one.run(); else p.mirror(0, one); } }); }
        var g = b.sofar(); var skin = new Skin(g); var none = new Matrix4f();
        for (int n = 0; n < wheels; n++) { int i = n, x = mid(n); String zone = "pair/" + i / 2; double ox = x + 0.5, oy = MID + 0.5, oz = WHEEL + 0.5; var at = new Matrix4f().translation((float) ox, (float) oy, (float) oz);
            b.opens(x - 2, MID - 2, WHEEL, x + 2, MID + 2, WHEEL).opens(x - 1, MID - 1, -2, x + 1, MID + 1, 0);
            b.joint("wheel" + i, null, zone, at, c -> { c.skin("steel_dark").blocks(skin, g, x - 1, MID - 1, WHEEL, x + 1, MID + 1, WHEEL, ox, oy, oz); c.blocks(skin, g, x - 1, MID - 1, -2, x + 1, MID + 1, 0, ox, oy, oz); });
            for (int k = 0; k < 16; k++) { int[] q = RING[k]; int face = k < 3 || k > 14 ? 0 : k < 7 ? 1 : k < 11 ? 2 : 3; var in = new Matrix4f().translation(q[0], q[1], 0).rotateZ((float) (Math.PI / 2 * face));
                b.joint("bucket" + i + "/" + k, "wheel" + i, zone, none, c -> { c.skin("steel").blocks(skin, g, x + q[0], MID + q[1], WHEEL, x + q[0], MID + q[1], WHEEL, ox, oy, oz); c.sleeve(true).with(in, () -> { c.skin("steel_dark").px(-29, -2.5, -2.5, -7, 2.5, 2.5).skin("steel").px(-7.5, -10.5, -7.4, 7.5, -7.5, -5).px(-7.5, -10.5, 5, 7.5, -7.5, 7.4).px(-7.5, -10.5, -1, 7.5, -7.5, 1).skin("copper").px(-7.5, -8.6, -5, 7.5, -7.9, 5); }); }); }
            // two nozzles in the piers beside it, the jets, and what flies off the wheel
            for (int s = -1; s < 2; s += 2) { int w = s; double y = MID + 0.5 + w * 3.65; b.joint("nozzle" + i + "/" + s, null, zone, new Matrix4f().translation(x + 0.5f + w * 4.5f, (float) y, (float) oz), c -> c.sleeve(true).skin("steel").px(w > 0 ? 1 : -33, -7, -7, w > 0 ? 33 : -1, 7, 7).skin("copper").px(w > 0 ? 0.5 : -4, -7.6, -7.6, w > 0 ? 4 : -0.5, 7.6, 7.6).skin("steel_dark").px(w > 0 ? 0.2 : -2, -5, -5, w > 0 ? 2 : -0.2, 5, 5)); b.joint("jet" + i + "/" + s, null, zone, new Matrix4f().translation(x + 0.5f + w * 3.05f, (float) y, (float) oz), c -> c.sleeve(true).skin("water").tone(1.18).px(w > 0 ? -16 : 0, -4, -4, w > 0 ? 0 : 16, 4, 4).skin("foam").px(w > 0 ? -16 : 0, -4.4, -2, w > 0 ? 0 : 16, -3.9, 1).px(w > 0 ? -16 : 0, 3.9, -3, w > 0 ? 0 : 16, 4.4, 0)); }
            for (int q = 0; q < 3; q++) { int seed = 17 * i + q; b.joint("spray" + i + "/" + q, null, zone, new Matrix4f().translation((float) ox, 0, (float) oz), c -> { c.sleeve(true); var r = new java.util.Random(seed); for (int e = 0; e < 22; e++) { double a = -60 + r.nextInt(112), h = r.nextInt(120), z = (r.nextBoolean() ? 1 : -1) * (9 + r.nextInt(11)), w = 1.5 + r.nextInt(3); c.skin(e % 3 == 0 ? "water" : "foam").tone(e % 3 == 0 ? 1.25 : 1).px(a, h, z, a + w, h + w * (1 + r.nextInt(3)), z + w); } }); }
            // the valve over the house: a lever with a weight that falls shut by itself
            int a = x > 0 ? x + 3 : x - 3; b.opens(a, ROOF + 2, 2, a, ROOF + 2, 6).joint("lever" + i, null, zone, new Matrix4f().translation(a + 0.5f, ROOF + 2.5f, 2.5f), c -> c.skin("steel_dark").blocks(skin, g, a, ROOF + 2, 2, a, ROOF + 2, 4, a + 0.5, ROOF + 2.5, 2.5).blocks(skin, g, a, ROOF + 2, 5, a, ROOF + 2, 6, a + 0.5, ROOF + 2.5, 2.5)); }
        // the canal, and the water in the tower
        double end = 16 * (7 + BAY * (l + 1)) - 16; b.joint("canal", null, "core", none, c -> c.sleeve(true).skin("water").px(-end + 16, 2, 16 * CANAL + 16, end, 6, 16 * FRONT - 16)); for (int i = 0; i < wheels; i += 2) { int k = i; b.joint("tail" + i, null, "pair/" + i / 2, none, c -> { c.sleeve(true).skin("water"); for (int q = 0; q < 2; q++) { int x = mid(k + q); c.px(16 * (x - 4), 2, 16 * FRONT - 16, 16 * (x + 5), 6, 16 * FRONT + 64); } }); }
        for (int q = 0; q < 3; q++) { int seed = q; b.joint("drift" + q, null, "core", none, c -> { c.sleeve(true).skin("foam"); var r = new java.util.Random(91 + seed); for (int i = 0; i < wheels; i++) for (int e = 0; e < 9; e++) { double x = 16 * (mid(i) - 4) + r.nextInt(138), z = 16 * FRONT + 10 + r.nextInt(40), w = 3 + r.nextInt(6); c.px(x, 4, z, x + w, 6.6, z + 2 + r.nextInt(3)); } }); }
        b.joint("surge", null, "core", new Matrix4f().translation(0.5f, 2, 8.5f), c -> c.sleeve(true).skin("water").tone(1.1).px(-54, -16, -54, 54, 0, 54));
        b.spot("core", "core", 3.5, 2.5, FRONT + 0.5, 0, 0, -1).spot("port", "core", -4.5, 2.5, FRONT + 0.5, 0, 0, -1).spot("port", "core", 5.5, 2.5, FRONT + 0.5, 0, 0, -1).spot("port", "core", -1.5, 2.5, 12.5, 0, 0, 1).spot("port", "core", 2.5, 2.5, 12.5, 0, 0, 1); int far = 6 + BAY * (l + 1);
        for (int i = 0; i < wheels; i++) b.room(mid(i) - 4, -2, FRONT - 1, mid(i) + 4, 0, FRONT + 3);
        return b.room(-far, 0, CANAL - 3, far, 21, 14).room(-5, 22, 3, 5, 27, 13).room(-far + 1, -2, CANAL + 1, far - 1, -1, FRONT - 2).build();
    }
    private static void canal(Pen p, int x0, int x1) { p.stage(Stage.GROUND).box(BASE, x0, -3, CANAL, x1, -3, FRONT - 1).stage(Stage.SHELL).box(HULL, x0, -2, CANAL, x1, -1, CANAL).box(HULL, x0, -2, FRONT - 1, x1, -1, FRONT - 1).stage(Stage.FRAME).box(FRAME, 1, x0, 0, CANAL, x1, 0, CANAL).box(FRAME, 1, x0, 0, FRONT - 1, x1, 0, FRONT - 1).stage(Stage.FITTINGS).box(LAMP, x0, -1, CANAL, x1, -1, CANAL); }
    /** One bay from x0 on: an opening of nine and a pier of three. */
    private static void bay(Pen p, int x0, boolean last) {
        int m = x0 + 4, x1 = x0 + BAY - 1; p.stage(Stage.GROUND).box(BASE, x0, 0, FRONT - 1, x1, 0, 14).box(BASE, x0, 0, CANAL - 3, x1, 0, CANAL); canal(p, x0, x1); if (last) p.stage(Stage.SHELL).box(HULL, x1, -2, CANAL, x1, -1, FRONT - 1).stage(Stage.FRAME).box(FRAME, 3, x1, 0, CANAL, x1, 0, FRONT - 1);
        // the pit under the wheel is open to the canal
        p.clear(x0, 0, FRONT - 1, x0 + 8, 0, FRONT + 3).clear(x0, -2, FRONT - 1, x0 + 8, -1, FRONT - 1).stage(Stage.GROUND).box(BASE, x0 - 1, -3, FRONT, x0 + 9, -3, FRONT + 4).stage(Stage.SHELL).box(HULL, x0, -2, FRONT + 4, x0 + 8, 0, FRONT + 4).box(HULL, x0 - 1, -2, FRONT, x0 - 1, -1, FRONT + 4).box(HULL, x0 + 9, -2, FRONT, x0 + 9, -1, FRONT + 4).stage(Stage.FRAME).box(FRAME, 1, x0 - 1, 0, FRONT - 1, x1, 0, FRONT - 1);
        // front: an opening in a frame, a pier, and the pipe for both nozzles that runs along over the pane
        p.stage(Stage.FRAME).box(FRAME, 1, x0, 1, FRONT, x0 + 8, 1, FRONT).box(FRAME, 1, x0, 11, FRONT, x0 + 8, 11, FRONT); p.stage(Stage.SHELL).box(HULL, x0 + 10, 1, FRONT, x0 + 10, ROOF, FRONT + 4).stage(Stage.FRAME).box(FRAME, 2, x0 + 9, 1, FRONT, x0 + 9, ROOF, FRONT).box(FRAME, 2, x0 + 11, 1, FRONT, x0 + 11, ROOF, FRONT).stage(Stage.SHELL).box(HULL, x0 + 9, 1, FRONT + 1, x0 + 9, ROOF, FRONT + 4).box(HULL, x0 + 11, 1, FRONT + 1, x0 + 11, ROOF, FRONT + 4).box(HULL, x0, ROOF, FRONT, x0 + 8, ROOF, REAR).stage(Stage.FITTINGS).box(LAMP, x0 + 10, 3, FRONT, x0 + 10, 9, FRONT);
        // behind the wheel: a wall with lamps, the hall and its generator
        p.stage(Stage.SHELL).box(MASS, x0 + 1, 1, FRONT + 4, x0 + 7, 11, FRONT + 4).stage(Stage.FITTINGS).box(LAMP, x0, 1, FRONT + 4, x0, 11, FRONT + 4).box(LAMP, x0 + 8, 1, FRONT + 4, x0 + 8, 11, FRONT + 4).stage(Stage.SHELL).box(HULL, x0, 1, REAR, x1, ROOF, REAR).box(HULL, x0 + 9, ROOF, FRONT + 5, x1, ROOF, REAR).stage(Stage.FRAME).box(FRAME, 1, x0, ROOF, REAR, x1, ROOF, REAR).box(FRAME, 1, x0, 1, REAR, x1, 1, REAR).box(FRAME, 2, x0 + 10, 1, REAR, x0 + 10, ROOF, REAR).box(FRAME, 1, x0, ROOF, FRONT + 4, x1, ROOF, FRONT + 4).stage(Stage.FITTINGS).box(WINDOW, x0, ROOF, -3, x0 + 2, ROOF, 1).box(WINDOW, x0 + 6, ROOF, -3, x0 + 8, ROOF, 1).box(WINDOW, x0 + 1, 7, REAR, x0 + 7, 9, REAR);
        if (last) { p.stage(Stage.SHELL).box(HULL, x1, 1, FRONT + 4, x1, ROOF, REAR).stage(Stage.FRAME).box(FRAME, 2, x1, 1, REAR, x1, ROOF, REAR).box(FRAME, 2, x1, 1, FRONT + 4, x1, ROOF, FRONT + 4).box(FRAME, 3, x1, ROOF, FRONT, x1, ROOF, REAR).box(FRAME, 3, x1, 1, FRONT, x1, 1, REAR).stage(Stage.FITTINGS).box(WINDOW, x1, 4, -3, x1, 9, 3).clear(x1, 1, 4, x1, 3, 5); }
        p.stage(Stage.MACHINE).walls3(COIL, m, MID, 3, -2, 0).stage(Stage.FRAME).walls3(FRAME, m, MID, 3, -3, -3).walls3(FRAME, m, MID, 3, 1, 1).stage(Stage.GROUND).box(BASE, m - 3, 1, -3, m + 3, 2, 1).stage(Stage.MACHINE).box(DRIVE, 2, m - 1, MID - 1, -2, m + 1, MID + 1, 0).box(HULL, m - 1, 1, 3, m + 1, 7, 4).box(COIL, 2, m, 2, 3, m, 7, 3);
        p.stage(Stage.MACHINE).box(HULL, m - 2, MID - 2, WHEEL, m + 2, MID + 2, WHEEL).box(DRIVE, 2, m - 1, MID - 1, WHEEL, m + 1, MID + 1, WHEEL);
        // bearings
        p.box(HULL, m - 1, MID - 1, WHEEL + 1, m + 1, MID + 1, WHEEL + 1).stage(Stage.FRAME).box(FRAME, 3, m, MID, -4, m, MID, -3).box(FRAME, 3, m, MID, 1, m, MID, 2);
        // pipes: the header behind the house, a branch over the roof, and along the front to the next pier
        p.stage(Stage.LINES).box(HULL, x0 - (x0 == 7 ? 2 : 0), ROOF + 1, 8, x1, ROOF + 3, 10).box(HULL, m - 1, ROOF + 1, FRONT + 3, m + 1, ROOF + 3, 7).box(HULL, x0 - 2, ROOF + 1, FRONT, x0 + 10, ROOF + 3, FRONT + 2).stage(Stage.FRAME); for (int z : new int[]{-3, 6}) { p.box(FRAME, 2, m - 2, ROOF + 1, z, m - 2, ROOF + 4, z).box(FRAME, 2, m + 2, ROOF + 1, z, m + 2, ROOF + 4, z).box(FRAME, 1, m - 2, ROOF + 4, z, m + 2, ROOF + 4, z); }
        for (int x : new int[]{x0 - 2, x0 + 10}) p.box(FRAME, 2, x, ROOF + 1, FRONT, x, ROOF + 3, FRONT).box(FRAME, 3, x, ROOF + 3, FRONT, x, ROOF + 3, FRONT + 2); p.box(FRAME, 1, x0 - 2, ROOF + 3, FRONT, x0 + 10, ROOF + 3, FRONT); for (int x : new int[]{x0 + 10}) p.box(FRAME, 2, x, 1, 8, x, ROOF + 3, 8).box(FRAME, 2, x, 1, 10, x, ROOF + 3, 10).box(FRAME, 3, x, ROOF + 4, 8, x, ROOF + 4, 10).box(FRAME, 3, x, 6, 8, x, 6, 10);
        // the valve: a ring around the branch and the lever beside it
        p.box(FRAME, 2, m - 2, ROOF + 1, 1, m - 2, ROOF + 4, 3).box(FRAME, 2, m + 2, ROOF + 1, 1, m + 2, ROOF + 4, 3).box(FRAME, 1, m - 1, ROOF + 4, 1, m + 1, ROOF + 4, 3).stage(Stage.FITTINGS).box(LAMP, m - 1, ROOF + 4, 2, m + 1, ROOF + 4, 2).stage(Stage.MACHINE).box(FRAME, 3, m + 3, ROOF + 2, 2, m + 3, ROOF + 2, 4).box(MASS, m + 3, ROOF + 2, 5, m + 3, ROOF + 2, 6);
    }
    @Override protected void run(int l, View v, Pose p) {
        int wheels = 2 * l + 2; double open = Math.clamp(v.open / 1.5, 0, 1), most = 0, q = v.clock;
        for (int i = 0; i < wheels; i++) { float valve = v.value[3 + 3 * i], jet = v.value[4 + 3 * i], spin = v.value[5 + 3 * i]; most = Math.max(most, Math.min(1, spin / 2.5)); p.more("wheel" + i).rotateZ((float) v.angle[5 + 3 * i]); p.more("lever" + i).rotateX(-(float) (Math.PI / 2 * Way.HEAVY.of(Math.clamp(valve, 0, 1))));
            for (int s = -1; s < 2; s += 2) { var j = p.more("jet" + i + "/" + s); if (jet < 0.01) { j.translate(3 * s, 0, 0); continue; } float w = (float) Math.sqrt(Math.min(1, jet)) * (1 + 0.05f * (float) Math.sin(q * 31 + i)); j.scale((float) Math.min(1, jet * 9) * 2.5f, 0.35f + 0.65f * w, 0.35f + 0.65f * w); }
            for (int e = 0; e < 3; e++) { double u = q * 1.7 + e / 3.0 + 0.13 * i; u -= Math.floor(u); var j = p.more("spray" + i + "/" + e); if (jet < 0.12 || spin < 0.5) j.translate(0, -13, 0); else j.translate(0, (float) (2.2 - 1.2 * u - 3.6 * u * u), 0); } }
        float water = (float) (-3.35 + 0.6 * open + 1.75 * most + 0.02 * Math.sin(q * 1.3)); p.more("canal").translate(0, water, 0); for (int i = 0; i < wheels; i += 2) p.more("tail" + i).translate(0, water, 0); for (int e = 0; e < 3; e++) { double u = q * 0.45 + e / 3.0; u -= Math.floor(u); p.more("drift" + e).translate(0, most > 0.3 ? water : -3.4f, (float) (-5.6 * u)); }
        float high = v.value[2]; p.more("surge").scale(1, Math.max(0.01f, 0.9f + 17.3f * high * (float) (1 + 0.004 * Math.sin(q * 0.8))), 1).translate(0, 1, 0); if (high <= 0) p.more("surge").translate(0, -1.02f, 0); p.glow(1, v.value[1]);
    }
}
