// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import static com.miophas.atlas.engine.works.Kit.D;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plant.*;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The sunflower field. The mirrors stand as the seeds of a sunflower do, each 137.5 degrees after the one before: so none stands in the way of another and the field is equally full everywhere. */
public final class Garden implements Work {
    private static final int[] MIRRORS = {120, 270, 480}; private static final float[] TOWER = {42, 56, 70};
    @Override public String id() { return "garden"; }
    @Override public List<String> layouts() { return List.of("small", "medium", "large"); }
    @Override public Plant plant(int layout) { return new GardenPlant(MIRRORS[layout]); }
    public static float tower(int layout) { return TOWER[layout]; }

    /** Places of the mirrors: middle of a block, post foot at 0. The way in (towards +z) and the machines in the middle stay free. */
    public static float[] places(int layout) {
        float[] o = new float[MIRRORS[layout] * 3]; int n = 0; var taken = new java.util.HashSet<Long>();
        for (int i = 0; n < o.length; i++) { double r = 2.95 * Math.sqrt(i + 60), a = i * 2.399963229728653; int x = (int) Math.floor(Math.cos(a) * r), z = (int) Math.floor(Math.sin(a) * r); if (Math.abs(x + 0.5) < 4 && z > 0 || r < 23) continue; if (!taken.add(x * 4096L + z)) continue; o[n++] = x + 0.5f; o[n++] = 3; o[n++] = z + 0.5f; }
        return o;
    }
    /** How a mirror at {@code from} must face to send the sun to {@code to}: half way between both. The vertex shader does the same. */
    public static Vector3f facing(Vector3f from, Vector3f to, Vector3f sun) { return new Vector3f(to).sub(from).normalize().add(sun).normalize(); }

    @Override public Drawing draw(int layout, int detail, boolean seen) {
        float h = TOWER[layout]; var b = Drawing.builder(detail, seen); float[] at = places(layout); float far = 0; for (int i = 0; i < at.length; i += 3) far = Math.max(far, Math.max(Math.abs(at[i]), Math.abs(at[i + 2])));
        b.zone("core", d -> { Kit.slab(d, -18, -12, 18, 14); tower(d, h); Kit.tank(d, -11, -3, 5.2f, 8, AMBER); Kit.tank(d, 11, -3, 5.2f, 8, LAMP); hall(d); });
        b.zone("field", false, List.of("core"), d -> { for (int i = 0; i < at.length; i += 3) { float x = at[i], z = at[i + 2]; d.mat(CONCRETE).piece(Stage.GROUND, () -> d.box(x - 0.5f, -1, z - 0.5f, x + 0.5f, 0.02f, z + 0.5f)); d.mat(FRAME).piece(Stage.FRAME, () -> d.bar(x, 0, z, x, 2.8f, z, 0.26f, 0.2f, d.detail > 0 ? 8 : 4)); } });
        b.swarm("mirrors", "field", at, 0, h - 4, 0, d -> {
            // drawn upright, looking along +z: six panes in a frame, slightly hollow
            d.mat(FRAME).box(-0.16f, -0.16f, -0.45f, 0.16f, 0.16f, -0.1f).box(-1.9f, -0.1f, -0.25f, 1.9f, 0.1f, -0.1f); if (d.detail > 0) for (int s = -1; s < 2; s++) d.box(s * 1.25f - 0.06f, -1.4f, -0.2f, s * 1.25f + 0.06f, 1.4f, -0.08f);
            if (d.detail == 0) d.mat(MIRROR).box(-1.95f, -1.45f, -0.07f, 1.95f, 1.45f, 0.02f); else for (int i = -1; i < 2; i++) for (int k = 0; k < 2; k++) { float x = i * 1.32f, y = k * 1.48f - 0.74f; d.with(new Matrix4f().translation(x, y, 0).rotateY(-i * 0.018f).rotateX(y * 0.02f), () -> d.mat(SHELL).box(-0.63f, -0.71f, -0.08f, 0.63f, 0.71f, -0.01f).mat(MIRROR).box(-0.62f, -0.7f, -0.02f, 0.62f, 0.7f, 0.02f)); } });
        b.joint("rotor", null, "core", new Matrix4f().translation(0, 4, 8.5f).rotateY((float) (Math.PI / 2)), d -> { d.mat(STEEL).bar(0, 0, -8, 0, 0, 8.5f, 0.35f, 10); Kit.blades(d, -6.5f, -0.6f, 1.3f, 2.2f, 7); d.mat(AMBER).box(0.28f, -0.14f, 0.3f, 0.5f, 0.14f, 0.8f); d.mat(FRAME).bar(0, 0, 0.2f, 0, 0, 0.6f, 0.8f, 12); });
        for (int i = 0; i < 2; i++) b.joint("fan/" + i, null, "core", new Matrix4f().translation(-3.4f + 6.8f * i, 10.4f, 6), d -> Kit.fan(d, 2.2f));
        b.spot("glow", "core", 0, h - 4, 0, 0, 1, 0).spot("core", "core", 0.5f, 0.5f, 13.5f, 0, 0, 1); for (int i = 0; i < 2; i++) b.spot("port", "core", 17.5f, 1.5f, 7.5f + 2 * i, 1, 0, 0).spot("port", "core", -17.5f, 1.5f, 7.5f + 2 * i, -1, 0, 0);
        int w = (int) far + 3; b.room(-w, 0, -w, w, 5, w).room(-18, 0, -12, 18, (int) h + 6, 14); return b.build();
    }

    private static void tower(Draw d, float h) {
        d.at(0, 0, -3, () -> { });
        d.mat(CONCRETE).piece(Stage.GROUND, () -> d.lathe(16, 0, 0, 5, 0, 5, 1, 4, 1.6f, 0, 1.6f));
        int n = Math.round((h - 12) / 8); float step = (h - 12) / n;
        for (int i = 0; i < n; i++) { float y0 = 1.6f + step * i, y1 = y0 + step, r0 = 3.5f - 1.5f * i / n, r1 = 3.5f - 1.5f * (i + 1) / n; d.mat(SHELL); for (int k = 0; k < 4; k++) { float a = (90 * k + 6) * D, e = (90 * k + 84) * D; d.piece(Stage.SHELL, () -> d.turned(a, e, 16, r0 - 0.4f, y0 + 0.15f, r0, y0 + 0.15f, r1, y1 - 0.15f, r1 - 0.4f, y1 - 0.15f)); } d.mat(FRAME).piece(Stage.FRAME, () -> d.lathe(16, r0 - 1, y0, r0 - 0.35f, y0, r1 - 0.35f, y1, r1 - 1, y1)); }
        for (int k = 0; k < 4; k++) d.turn(90 * k * D, () -> d.mat(LAMP).solid(false).loft(null, new float[]{3.2f, 2, -0.07f, 3.2f, 2, 0.07f, 3.34f, 2, 0.07f, 3.34f, 2, -0.07f}, new float[]{1.75f, h - 11, -0.07f, 1.75f, h - 11, 0.07f, 1.89f, h - 11, 0.07f, 1.89f, h - 11, -0.07f}).solid(true));
        // the head: a deck, the ring of tubes that takes the light, and a cap
        d.mat(FRAME).piece(Stage.FRAME, () -> d.lathe(24, 0, h - 10.4f, 1.8f, h - 10.4f, 3.8f, h - 8.6f, 3.8f, h - 8, 0, h - 8)); d.mat(DECK).piece(Stage.FITTINGS, () -> d.ring(2, 4.4f, h - 8.3f, h - 8, 24)); float[] rim = new float[17 * 3]; for (int i = 0; i < 17; i++) { rim[3 * i] = (float) (4.25 * Math.cos(i * Math.PI / 8)); rim[3 * i + 1] = h - 8; rim[3 * i + 2] = (float) (4.25 * Math.sin(i * Math.PI / 8)); } d.rail(rim);
        d.mat(FRAME).piece(Stage.MACHINE, () -> d.lathe(24, 0, h - 8, 1.9f, h - 8, 1.9f, h, 0, h)); d.around(d.detail > 0 ? 24 : 12, 0, i -> d.mat(HOT).stage(Stage.MACHINE).bar(2.2f, h - 7.4f, 0, 2.2f, h - 0.6f, 0, d.detail > 0 ? 0.27f : 0.5f, 6)); d.mat(SHELL).piece(Stage.SHELL, () -> d.lathe(24, 0, h - 0.4f, 2.7f, h - 0.4f, 2.7f, h + 0.5f, 1.4f, h + 1.6f, 0, h + 1.6f)); d.mat(AMBER).solid(false).ring(2.6f, 2.78f, h - 0.1f, h + 0.15f, 24).solid(true); d.mat(STEEL).stage(Stage.FITTINGS).bar(0, h + 1.6f, 0, 0, h + 6, 0, 0.1f, 6); d.mat(LAMP).solid(false).ball(0, h + 6, 0, 0.25f, 8).solid(true);
        // salt up and down
        d.mat(STEEL).pipe(0.4f, 10, -6.4f, 2, -1, -4, 2, 0, -3.1f, 4, 0); d.mat(STEEL).pipe(0.4f, 10, 6.4f, 2, -1, 4, 2, 0, 3.1f, 4, 0);
    }
    private static void hall(Draw d) {
        d.mat(FRAME); for (int i = 0; i < 5; i++) { float x = -9 + 4.5f * i; d.piece(Stage.FRAME, () -> d.bevel(x - 0.3f, 0, 3.6f, x + 0.3f, 8, 4.2f, 0.1f).bevel(x - 0.3f, 0, 12.3f, x + 0.3f, 7, 12.9f, 0.1f)); d.piece(Stage.FRAME, () -> Kit.side(d, x - 0.2f, x + 0.2f, 3.6f, 7.5f, 13.2f, 6.5f, 13.2f, 7.1f, 3.6f, 8.1f)); }
        for (int i = 0; i < 4; i++) { float x = -8.7f + 4.5f * i; d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(x, 0, 3.7f, x + 3.9f, 7.6f, 4.1f, 0.08f)); d.mat(GLASS).piece(Stage.SHELL, () -> d.box(x, 1, 12.55f, x + 3.9f, 6.6f, 12.7f)); d.mat(FRAME).piece(Stage.SHELL, () -> d.box(x, 0, 12.4f, x + 3.9f, 1, 12.8f)); d.mat(SHELL).piece(Stage.SHELL, () -> Kit.side(d, x, x + 3.9f, 3.3f, 8.1f, 13.6f, 7.05f, 13.6f, 7.45f, 3.3f, 8.5f)); }
        d.mat(LAMP).solid(false).box(-8.5f, 7.15f, 9, 8.5f, 7.3f, 9.25f).solid(true); d.mat(CONCRETE).piece(Stage.MACHINE, () -> d.bevel(-8.5f, 0, 6.6f, 9, 1, 10.4f, 0.2f));
        d.at(0, 0, 8.5f, () -> d.turn((float) (Math.PI / 2), () -> { Kit.casing(d, 4, -6.6f, -0.5f, 1.4f, 2.3f); d.mat(SHELL).piece(Stage.MACHINE, () -> Kit.tube(d, 4, 1.4f, 7.4f, 2, 2, 20)); d.mat(COPPER).piece(Stage.MACHINE, () -> { Kit.tube(d, 4, 2, 2.4f, 2.12f, 2.12f, 20); Kit.tube(d, 4, 6.3f, 6.7f, 2.12f, 2.12f, 20); }); d.mat(FRAME); for (float z : new float[]{-7.4f, 0.4f, 7.9f}) d.piece(Stage.MACHINE, () -> d.bevel(-1, 1, z - 0.35f, 1, 3.6f, z + 0.35f, 0.1f)); d.piece(Stage.MACHINE, () -> d.bevel(-1.6f, 1, 1.6f, 1.6f, 2.6f, 7.2f, 0.1f)); }));
        for (int i = 0; i < 2; i++) Kit.duct(d, -3.4f + 6.8f * i, 8.2f, 6, 2.3f);
        for (int s = -1; s < 2; s += 2) { Kit.transformer(d, s * 13.5f, 8.5f); for (int i = 0; i < 2; i++) Kit.port(d, s * 17.5f, 1.5f, 7.5f + 2 * i, s, 0); } Kit.post(d, 0.5f, 0, 13.4f);
        d.mat(DECK).piece(Stage.FITTINGS, () -> d.box(-3, -0.02f, 14, 4, 0.04f, 22));
    }
    @Override public void pose(int layout, View v, Pose p) { p.local("rotor").rotateZ((float) (v.angle[5] % 6.283185307)); for (int i = 0; i < 2; i++) p.local("fan/" + i).rotateY((float) (v.angle[5] * 0.9 + i)); }
}
