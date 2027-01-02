// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.motion.Way;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/**
 * One mirror of the field. It is a block like any other: nine panes lie in it one on the other. A post lifts them, two stacks of
 * three go out to the sides, two panes of each stack go out the other way, and a mirror of three by three blocks looks at the sun.
 */
public final class Mirror extends Base {
    /** Pixels: the drive under the panes, one pane, and how far the post lifts. */
    static final double FOOT = 2.5, PANE = 1.5, LIFT = 28;
    public static final float PIVOT = (float) (LIFT / 16);
    @Override public String id() { return "mirror"; }
    @Override public Plant plant(int l) { return new GardenPlant(1); }
    private interface Part { void of(String joint, boolean aimed, java.util.function.Consumer<Cubes> what); }
    /** The moving frames, for a block whose lower middle is at the origin of {@code rest}. */
    static void joints(Drawing.Builder b, String zone, Matrix4f rest) {
        b.joint("lift", null, zone, rest, c -> { }); b.joint("lift2", "lift", zone, new Matrix4f(), c -> { }); b.joint("head", "lift2", zone, new Matrix4f(), c -> { });
        for (int i = 0; i < 3; i++) { b.joint("wing" + i, "head", zone, new Matrix4f(), c -> { }); for (int k = 0; k < 3; k++) b.joint("pane" + i + "/" + k, "wing" + i, zone, new Matrix4f(), c -> { }); }
    }
    /** What hangs in each frame. */
    private static void parts(Part b) {
        Grid one = (x, y, z) -> x == 0 && y == 0 && z == 0 ? Grid.of(MIRROR, 1) : x == 0 && y == -1 && z == 0 ? Grid.of(BASE, 0) : Grid.AIR; var skin = new Skin(one);
        b.of("lift", false, c -> c.sleeve(true).skin("steel_dark").px(-3, -15, -3, 3, 1, 3)); b.of("lift2", false, c -> c.sleeve(true).skin("steel").px(-2, -15, -2, 2, 1, 2));
        b.of("head", true, c -> c.skin("steel_dark").carve(skin, one, 0, 0, 0, 0, 0, 0, 16, FOOT, 16, 0.5, 0, 0.5).sleeve(true).skin("steel").px(-2.5, -1.5, -2.5, 2.5, 0.2, 2.5).sleeve(false));
        for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) { double y = FOOT + PANE * (3 * i + k); b.of("pane" + i + "/" + k, true, c -> c.plate("steel", "mirror_face", "steel_dark").carve(skin, one, 0, 0, 0, 0, y, 0, 16, y + PANE, 16, 0.5, 0, 0.5)); }
    }
    static void swarm(Drawing.Builder b, String zone, float[] places, float tx, float ty, float tz) { parts((j, aimed, what) -> b.swarm(j, zone, places, tx, ty, tz, j, "head", aimed, what)); }
    static void time(Rig r) {
        r.slide("lift", 0.2, 1.7, Way.HEAVY, 0, LIFT / 2, 0).slide("lift2", 1.2, 2.7, Way.HEAVY, 0, LIFT / 2, 0);
        for (int i = 1; i < 3; i++) { double t = 2.9 + 0.25 * i; r.slide("wing" + i, t, t + 1.1, Way.HEAVY, i == 1 ? 16 : -16, 0, 0).slide("wing" + i, t + 1.15, t + 1.5, Way.HEAVY, 0, -3 * PANE * i, 0); }
        for (int i = 0; i < 3; i++) for (int k = 1; k < 3; k++) { double t = 4.9 + 0.12 * i + 0.25 * k; r.slide("pane" + i + "/" + k, t, t + 1.1, Way.HEAVY, 0, 0, k == 1 ? 16 : -16).slide("pane" + i + "/" + k, t + 1.15, t + 1.4, Way.SNAP, 0, -PANE * k, 0); }
    }
    @Override protected void unfold(int l, Rig r) { time(r); }
    @Override protected Drawing make(int l) { var b = Drawing.builder(); b.zone("core", p -> p.set(BASE, 0, 0, 0).set(MIRROR, 1, 0, 1, 0)); b.opens(0, 1, 0, 0, 1, 0); joints(b, "core", new Matrix4f().translation(0.5f, 1, 0.5f)); var draw = new java.util.HashMap<String, java.util.function.Consumer<Cubes>>(); parts((j, a, what) -> draw.put(j, what)); draw.forEach((j, what) -> b.joint(j + "!", j, "core", new Matrix4f(), what)); return b.room(-2, 0, -2, 2, 4, 2).build(); }
    /** Turn about the post and tip of the head, radians, that send the sun to a point {@code to} seen from the head. The shader of the field does just this. */
    public static float[] aim(org.joml.Vector3f to, org.joml.Vector3f sun, double aim) { var n = new org.joml.Vector3f(to).normalize().add(sun).normalize(); return new float[]{(float) (Math.atan2(n.x, n.z) * step(0, 0.6, aim)), (float) (Math.acos(Math.clamp(n.y, -1, 1)) * step(0.25, 1, aim))}; }
    private static double step(double a, double b, double x) { x = Math.clamp((x - a) / (b - a), 0, 1); return x * x * (3 - 2 * x); }
    @Override protected void run(int l, View v, Pose p) { var a = aim(new org.joml.Vector3f(0, 30, -60), new org.joml.Vector3f(v.sun[0], v.sun[1], v.sun[2]).normalize(), v.value[1]); p.more("head").rotateY(a[0]).rotateX(a[1]); }
}
