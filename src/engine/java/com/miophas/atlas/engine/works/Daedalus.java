// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import static com.miophas.atlas.engine.works.Kit.D;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plan.Shop;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/** DAEDALUS: a long hall of glass with six arms on both sides of a belt, a crane above them, racks at one end and two furnaces at the other. Front: +z. */
public final class Daedalus implements Work {
    private static final float X = 27, Z = 14, H = 13;
    @Override public String id() { return "daedalus"; }
    @Override public Plant plant(int layout) { return new FactoryPlant(); }
    @Override public Drawing draw(int layout, int detail, boolean seen) {
        var b = Drawing.builder(detail, seen);
        b.zone("core", d -> { Kit.slab(d, -X - 2, -Z - 2, X + 2, Z + 2); hall(d); floor(d); racks(d); furnaces(d); });
        b.joint("bridge", null, "core", new Matrix4f().translation(0, H - 3, 0), d -> { for (int s = -1; s < 2; s += 2) { d.mat(AMBER).bevel(s * 1.1f - 0.35f, 0, -12.6f, s * 1.1f + 0.35f, 1.1f, 12.6f, 0.08f); d.mat(FRAME).bevel(-1.9f, -0.5f, s * 12.6f - 0.5f, 1.9f, 0.6f, s * 12.6f + 0.5f, 0.1f); } });
        b.joint("trolley", "bridge", "core", new Matrix4f(), d -> { d.mat(SHELL).bevel(-1.6f, 1.1f, -1.2f, 1.6f, 2.1f, 1.2f, 0.15f); d.mat(STEEL).bar(-0.7f, 1, 0, 0.7f, 1, 0, 0.45f, 12); });
        b.joint("hook", "trolley", "core", new Matrix4f(), d -> { d.mat(STEEL).solid(false).bar(-0.5f, 0, 0, -0.5f, 8, 0, 0.06f, 5).bar(0.5f, 0, 0, 0.5f, 8, 0, 0.06f, 5); d.mat(FRAME).bevel(-0.9f, -0.5f, -0.7f, 0.9f, 0, 0.7f, 0.1f); d.mat(AMBER).box(-0.92f, -0.3f, -0.72f, 0.92f, -0.15f, 0.72f); for (int s = -1; s < 2; s += 2) d.mat(STEEL).bevel(s * 0.75f - 0.1f, -1.3f, -0.4f, s * 0.75f + 0.1f, -0.4f, 0.4f, 0.04f); });
        for (int i = 0; i < Shop.TABLES; i++) { float x = FactoryPlant.tableX(i), z = FactoryPlant.tableZ(i); boolean back = z < 0;
            b.joint("turn/" + i, null, "core", new Matrix4f().translation(x - 3.2f, 1, z * 0.62f).rotateY(back ? 0 : (float) Math.PI), d -> { d.mat(FRAME).bar(0, 0, 0, 0, 0.8f, 0, 0.95f, 16); d.mat(SHELL).bevel(-0.75f, 0.8f, -0.6f, 0.75f, 2.4f, 0.6f, 0.15f); d.mat(FRAME).bar(-0.95f, 1.9f, 0, 0.95f, 1.9f, 0, 0.55f, 14); });
            b.joint("upper/" + i, "turn/" + i, "core", new Matrix4f().translation(0, 1.9f, 0), d -> { d.mat(SHELL).bevel(-0.38f, -0.3f, -0.42f, 0.38f, 3.5f, 0.42f, 0.14f); d.mat(AMBER).box(-0.4f, 1.3f, -0.44f, 0.4f, 1.55f, 0.44f); d.mat(FRAME).bar(-0.6f, 3.2f, 0, 0.6f, 3.2f, 0, 0.45f, 12); });
            b.joint("fore/" + i, "upper/" + i, "core", new Matrix4f().translation(0, 3.2f, 0), d -> { d.mat(SHELL).bevel(-0.3f, -0.3f, -0.34f, 0.3f, 2.7f, 0.34f, 0.12f); d.mat(FRAME).bar(-0.45f, 2.7f, 0, 0.45f, 2.7f, 0, 0.34f, 12); d.mat(COPPER).bar(0.38f, 0, 0, 0.38f, 2.6f, 0, 0.08f, 6); });
            b.joint("hand/" + i, "fore/" + i, "core", new Matrix4f().translation(0, 2.7f, 0), d -> { d.mat(FRAME).bar(0, 0, 0, 0, 0.7f, 0, 0.24f, 10); d.mat(STEEL).bevel(-0.5f, 0.6f, -0.18f, 0.5f, 0.85f, 0.18f, 0.05f).box(-0.46f, 0.85f, -0.12f, -0.32f, 1.3f, 0.12f).box(0.32f, 0.85f, -0.12f, 0.46f, 1.3f, 0.12f); d.mat(LENS).bar(0, 0.84f, 0, 0, 0.92f, 0, 0.12f, 8); }); }
        for (int i = 0; i < 8; i++) { int k = i; b.joint("crate/" + i, null, "core", new Matrix4f().translation(0, 1.95f, 0), d -> { d.mat(k % 3 == 0 ? SHELL : k % 3 == 1 ? FRAME : COPPER).bevel(-0.55f, 0, -0.45f, 0.55f, 0.75f, 0.45f, 0.06f); d.mat(AMBER).box(-0.57f, 0.3f, -0.47f, 0.57f, 0.42f, 0.47f); }); }
        b.spot("core", "core", 0.5f, 0.5f, 15.5f, 0, 0, 1).spot("input", "core", -28.5f, 1.5f, 3.5f, -1, 0, 0).spot("goods", "core", -28.5f, 1.5f, -3.5f, -1, 0, 0).spot("goods", "core", -28.5f, 1.5f, 0.5f, -1, 0, 0).room((int) -X - 2, 0, (int) -Z - 2, (int) X + 2, (int) H + 5, (int) Z + 2); return b.build();
    }
    private static void hall(Draw d) {
        // seven portals; between them a roof of saw teeth: silver to the south, glass to the north
        for (int i = 0; i <= 6; i++) { float x = -X + 9 * i; for (int s = -1; s < 2; s += 2) { float z = s * (Z + 0.3f); d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(x - 0.45f, 0, z - 0.5f, x + 0.45f, H, z + 0.5f, 0.12f)); } d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(x - 0.35f, H - 0.4f, -Z - 0.8f, x + 0.35f, H + 0.5f, Z + 0.8f, 0.1f)); }
        for (int i = 0; i < 6; i++) { float x = -X + 9 * i + 0.4f, e = x + 8.2f; d.mat(SHELL); for (int k = 0; k < 4; k++) { float z = -Z - 0.9f + 7.45f * k; d.piece(Stage.SHELL, () -> d.with(new Matrix4f().translation(0, 0, 0), () -> Kit.plate(d, z + 0.06f, z + 7.39f, x, H + 0.5f, e - 0.4f, H + 3.3f, e - 0.4f, H + 3.7f, x, H + 0.9f))); }
            d.mat(GLASS).piece(Stage.SHELL, () -> d.box(e - 0.35f, H + 0.5f, -Z - 0.5f, e - 0.2f, H + 3.4f, Z + 0.5f)); d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(e - 0.5f, H + 3.3f, -Z - 0.9f, e, H + 3.8f, Z + 0.9f, 0.08f)); for (int s = -1; s < 2; s += 2) { float z = s * (Z + 0.45f); d.mat(SHELL).piece(Stage.SHELL, () -> Kit.plate(d, z - 0.12f, z + 0.12f, x, H + 0.5f, e - 0.4f, H + 0.5f, e - 0.4f, H + 3.3f)); } d.mat(LAMP).solid(false); for (int s = -1; s < 2; s++) d.box(x + 1, H - 0.1f, s * 8 - 0.15f, e - 1, H + 0.05f, s * 8 + 0.15f); d.solid(true);
            for (int s = -1; s < 2; s += 2) { float z = s * (Z + 0.3f); boolean door = s > 0 && (i == 2 || i == 3); if (!door) { d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(x + 0.1f, 0, z - 0.25f, e - 0.1f, 1.6f, z + 0.25f, 0.06f)); d.mat(GLASS).piece(Stage.SHELL, () -> d.box(x + 0.1f, 1.6f, z - 0.08f, e - 0.1f, H - 2.2f, z + 0.08f)); } else d.mat(GLASS).piece(Stage.SHELL, () -> d.box(x + 0.1f, 5, z - 0.08f, e - 0.1f, H - 2.2f, z + 0.08f)); d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(x, H - 2.2f, z - 0.4f, e, H - 0.2f, z + 0.4f, 0.1f)); if (door) { d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(x, 4.5f, z - 0.4f, e, 5, z + 0.4f, 0.08f)); d.mat(AMBER).solid(false).box(x, 4.6f, z + 0.38f, e, 4.75f, z + 0.46f).solid(true); } } }
        for (int s = -1; s < 2; s += 2) { Kit.wall(d, s * (X + 0.1f), -Z, s * (X + 0.1f), Z, 0, H, s < 0 ? 20 : 20, 7); d.mat(FRAME).stage(Stage.FRAME).bevel(-X + 0.5f, H - 3.9f, s * 12.6f - 0.3f, X - 0.5f, H - 3.5f, s * 12.6f + 0.3f, 0.06f); }
    }
    private static void floor(Draw d) {
        d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(-21, 1, -1, 19, 1.75f, 1, 0.1f)); d.mat(RUBBER).solid(false).box(-20.9f, 1.75f, -0.8f, 18.9f, 1.83f, 0.8f).solid(true); d.mat(FRAME); for (int i = 0; i < 11; i++) { float x = -20 + 3.8f * i; d.piece(Stage.MACHINE, () -> d.box(x - 0.2f, 0, -0.7f, x + 0.2f, 1, 0.7f)); } d.mat(SHELL).solid(false).box(-21, 1.75f, -1.08f, 19, 2.02f, -0.9f).box(-21, 1.75f, 0.9f, 19, 2.02f, 1.08f).mat(LAMP).box(-20.5f, 1.3f, -1.05f, 18.5f, 1.42f, -0.98f).box(-20.5f, 1.3f, 0.98f, 18.5f, 1.42f, 1.05f).solid(true);
        for (int i = 0; i < Shop.TABLES; i++) { float x = FactoryPlant.tableX(i), z = FactoryPlant.tableZ(i), s = Math.signum(z); d.mat(CONCRETE).piece(Stage.GROUND, () -> d.bevel(x - 4.5f, 0, z * 0.62f - 1.3f, x - 1.9f, 1, z * 0.62f + 1.3f, 0.12f)); d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(x - 2, 0, z - 2, x + 3, 1.5f, z + 2, 0.12f)); d.mat(STEEL).piece(Stage.MACHINE, () -> d.bevel(x - 2.1f, 1.5f, z - 2.1f, x + 3.1f, 1.8f, z + 2.1f, 0.05f)); d.mat(SHELL).piece(Stage.MACHINE, () -> d.bevel(x + 1.7f, 1.8f, z + s * 0.6f - 1.1f, x + 3, 4.2f, z + s * 0.6f + 1.1f, 0.12f)); d.mat(SIGNAL).solid(false).box(x + 2, 4.2f, z - 0.1f, x + 2.6f, 4.34f, z + 0.1f).solid(true); d.mat(AMBER).solid(false).box(x - 1.6f, 1.79f, z - s * 1.9f - 0.08f, x + 1.4f, 1.83f, z - s * 1.9f + 0.08f).solid(true); }
        d.mat(DECK).piece(Stage.GROUND, () -> d.box(-3, -0.02f, Z + 1, 4, 0.03f, Z + 2)); Kit.post(d, 0.5f, 0, 15.4f);
    }
    private static void racks(Draw d) {
        for (int s = -1; s < 2; s += 2) { int q = s; d.mat(FRAME); for (int i = 0; i < 4; i++) { float z = q * (2.4f + 3.3f * i); d.piece(Stage.FRAME, () -> d.box(-26, 0, z - 0.12f, -25.7f, 9, z + 0.12f).box(-23.2f, 0, z - 0.12f, -22.9f, 9, z + 0.12f)); } for (int k = 0; k < 5; k++) { float y = 0.4f + 1.9f * k; d.mat(DECK).piece(Stage.FITTINGS, () -> d.box(-26, y, Math.min(q * 2.4f, q * 12.3f), -22.9f, y + 0.18f, Math.max(q * 2.4f, q * 12.3f)));
            for (int i = 0; i < 6; i++) { int h = (i * 7 + k * 5 + (q > 0 ? 3 : 0)) % 9; if (h < 2) continue; float z = q * (3.3f + 1.62f * i); d.mat(h < 5 ? SHELL : h < 7 ? FRAME : COPPER).piece(Stage.MACHINE, () -> d.bevel(-25.5f, y + 0.18f, z - 0.62f, -23.5f, y + 1.2f + 0.3f * (h % 2), z + 0.62f, 0.07f)); } } }
        d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(-28.2f, 0, -5, -27, 3, 5, 0.12f)); Kit.port(d, -28.5f, 1.5f, 3.5f, -1, 0); for (float z : new float[]{-3.5f, 0.5f}) { d.mat(AMBER).piece(Stage.LINES, () -> d.bevel(-29, 1, z - 0.5f, -28.2f, 2, z + 0.5f, 0.1f)); }
    }
    private static void furnaces(Draw d) {
        for (int s = -1; s < 2; s += 2) { float z = s * 8; d.mat(SHELL).piece(Stage.MACHINE, () -> d.bevel(20, 0, z - 4, 26, 6, z + 4, 0.25f)); d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(19.7f, 1.2f, z - 2.3f, 20.2f, 4.4f, z + 2.3f, 0.1f)); d.mat(HOT).solid(false); for (int i = 0; i < 6; i++) d.bar(19.62f, 1.7f + 0.45f * i, z - 1.9f, 19.62f, 1.7f + 0.45f * i, z + 1.9f, 0.14f, 6); d.solid(true).mat(FRAME).piece(Stage.MACHINE, () -> d.at(23, 0, z, () -> d.lathe(16, 0, 6, 1.1f, 6, 0.9f, 12.6f, 0, 12.6f))); d.mat(COPPER).solid(false).box(20.4f, 6, z - 3, 25.6f, 6.15f, z - 2.7f).box(20.4f, 6, z + 2.7f, 25.6f, 6.15f, z + 3).solid(true); }
    }
    @Override public void pose(int layout, View v, Pose p) {
        float x = (v.value[3] - 13) * 2, z = (v.value[4] - 6) * 2; p.local("bridge").translate(x, 0, 0); p.local("trolley").translate(0, 0, z); p.local("hook").translate(0, -1.2f - 4.6f * v.value[5], 0);
        for (int i = 0; i < Shop.TABLES; i++) { float on = v.value[7 + i]; double a = v.angle[13 + i], swing = Math.tanh(2.2 * Math.sin(a)) / 0.976, dip = Math.pow(0.5 - 0.5 * Math.cos(2 * a), 3) ; // over the belt, down, up, over the table, down, up
            float turn = (float) (0.55 + on * (0.95 * swing - 0.1)), lean = (float) (0.35 + on * (0.35 + 0.34 * dip)), bend = (float) (1.15 + on * (0.45 + 0.05 * dip)); p.local("turn/" + i).rotateY(turn + 1.35f); p.local("upper/" + i).rotateX(lean); p.local("fore/" + i).rotateX(bend); p.local("hand/" + i).rotateX((float) Math.PI - lean - bend).rotateY(-turn); }
        boolean on = v.value[0] > 0.5f; for (int i = 0; i < 8; i++) { double s = (v.angle[6] * 0.6 + i * 5.0) % 40; p.local("crate/" + i).translate((float) s - 21, on ? 0 : -50, 0); }
    }
}
