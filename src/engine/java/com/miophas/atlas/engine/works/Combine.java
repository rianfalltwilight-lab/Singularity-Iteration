// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import static com.miophas.atlas.engine.works.Kit.D;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plant.*;
import java.util.List;
import org.joml.Matrix4f;

/** The combined cycle: air house, gas turbine, boiler with its stack, and beside them the steam turbine. Everything that turns is under glass on the side where one walks. Front: +x. */
public final class Combine implements Work {
    private static final float Y = 5;
    @Override public String id() { return "combine"; }
    @Override public Plant plant(int layout) { return new CombinedPlant(); }
    @Override public Drawing draw(int layout, int detail, boolean seen) {
        var b = Drawing.builder(detail, seen);
        b.zone("core", d -> { Kit.slab(d, -8, -23, 17, 21); turbine(d); boiler(d); steam(d); roof(d); });
        b.joint("gas", null, "core", new Matrix4f().translation(0, Y, 0), d -> { d.mat(STEEL).bar(0, 0, -20, 0, 0, 1.2f, 0.45f, 10); Kit.blades(d, -14, -8, 2.5f, 1.7f, 9); Kit.blades(d, -3.6f, 0.6f, 1.9f, 2.7f, 4); d.mat(AMBER).box(0.35f, -0.16f, -14.9f, 0.6f, 0.16f, -14.3f); d.mat(FRAME).bar(0, 0, -15.2f, 0, 0, -14.8f, 1, 12); });
        b.joint("steam", null, "core", new Matrix4f().translation(11, 4, 0), d -> { d.mat(STEEL).bar(0, 0, -9, 0, 0, 12, 0.4f, 10); Kit.blades(d, -8, -3.4f, 1.5f, 2.2f, 6); Kit.blades(d, -2, 3.6f, 2.3f, 2.9f, 6); d.mat(AMBER).box(0.3f, -0.15f, 4.2f, 0.55f, 0.15f, 4.8f); d.mat(FRAME).bar(0, 0, 4.1f, 0, 0, 4.5f, 0.9f, 12); });
        for (int i = 0; i < 3; i++) b.joint("fan/" + i, null, "core", new Matrix4f().translation(11.5f, 10.6f, -17 + 6.2f * i), d -> Kit.fan(d, 2.5f));
        for (int i = 0; i < 5; i++) b.joint("vane/" + i, null, "core", new Matrix4f().translation(0, 7.2f + 1.5f * i, -22.6f), d -> { d.mat(SHELL).bevel(-5.4f, -0.08f, -0.65f, 5.4f, 0.08f, 0.65f, 0.04f); d.mat(STEEL).bar(-5.7f, 0, 0, 5.7f, 0, 0, 0.1f, 6); });
        b.spot("core", "core", 16.5f, 0.5f, 18.5f, 1, 0, 0);
        for (int i = 0; i < 3; i++) b.spot("port", "core", 16.5f, 1.5f, 8.5f + 2 * i, 1, 0, 0);
        b.spot("supply", "core", -7.5f, 1.5f, -5.5f, -1, 0, 0).room(-8, 0, -23, 17, 15, 21);
        return b.build();
    }

    private static void turbine(Draw d) {
        // the air house: five wide louvres, a hood and the way down to the compressor
        d.mat(FRAME); for (int s = -1; s < 2; s += 2) { float x = s * 5.9f; d.piece(Stage.FRAME, () -> d.bevel(x - 0.35f, 0, -22.9f, x + 0.35f, 14.5f, -22.2f, 0.1f)); d.piece(Stage.FRAME, () -> d.bevel(x - 0.35f, 0, -17, x + 0.35f, 14.5f, -16.3f, 0.1f)); }
        for (int s = -1; s < 2; s += 2) { float x = s * 5.8f; d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(x - 0.25f, 6.4f, -22.2f, x + 0.25f, 14, -17, 0.08f)); }
        d.mat(SHELL).piece(Stage.SHELL, () -> Kit.side(d, -6.3f, 6.3f, -23, 14, -16.2f, 14, -16.2f, 14.9f, -23.6f, 15.3f)); d.piece(Stage.SHELL, () -> d.bevel(-5.5f, 6, -17, 5.5f, 14, -16.5f, 0.08f)); d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(-6.2f, 5.7f, -22.9f, 6.2f, 6.4f, -16.3f, 0.1f));
        d.mat(SHELL).piece(Stage.MACHINE, () -> d.loft(null, new float[]{-4.5f, 6, -21.5f, 4.5f, 6, -21.5f, 4.5f, 6, -17.3f, -4.5f, 6, -17.3f}, new float[]{-2.9f, 2, -16.6f, 2.9f, 2, -16.6f, 2.9f, 7.6f, -14.6f, -2.9f, 7.6f, -14.6f})); d.mat(LAMP).solid(false).box(-5, 14, -19.7f, 5, 13.9f, -19.4f).solid(true);
        // the generator at the cold end
        d.mat(CONCRETE).piece(Stage.MACHINE, () -> d.bevel(-3, 0, -22.5f, 3, 1.4f, 4, 0.2f));
        d.mat(SHELL).piece(Stage.MACHINE, () -> Kit.tube(d, Y - 0.6f, -22.3f, -17.2f, 2.3f, 2.3f, 20)); d.mat(COPPER).piece(Stage.MACHINE, () -> { Kit.tube(d, Y - 0.6f, -21.6f, -21.2f, 2.42f, 2.42f, 20); Kit.tube(d, Y - 0.6f, -18.3f, -17.9f, 2.42f, 2.42f, 20); });
        // compressor, ring of burners, turbine
        Kit.casing(d, Y, -14.2f, -8, 2.6f, 1.8f); d.mat(SHELL).piece(Stage.MACHINE, () -> Kit.tube(d, Y, -8, -7.2f, 2.6f, 3.3f, 20)); d.mat(FRAME).piece(Stage.MACHINE, () -> Kit.tube(d, Y, -7.2f, -6.7f, 3.4f, 3.4f, 20)); d.mat(SHELL).piece(Stage.MACHINE, () -> Kit.tube(d, Y, -4.5f, -3.7f, 3.3f, 2.6f, 20));
        d.at(0, Y, 0, () -> { for (int i = 0; i < 10; i++) { float q = (float) (2 * Math.PI * (i + 0.5f) / 10), c = (float) Math.cos(q), s = (float) Math.sin(q); d.mat(STEEL).piece(Stage.MACHINE, () -> d.bar(c * 3.5f, s * 3.5f, -7.4f, c * 2.5f, s * 2.5f, -4.4f, 0.72f, 0.66f, 12)); d.mat(FRAME).piece(Stage.MACHINE, () -> d.bar(c * 3.75f, s * 3.75f, -8.1f, c * 3.5f, s * 3.5f, -7.4f, 0.5f, 0.78f, 12)); d.mat(HOT).solid(false).bar(c * 3.1f, s * 3.1f, -6.2f, c * 2.83f, s * 2.83f, -5.4f, 0.755f, 12).solid(true); d.mat(COPPER).solid(false).bar(c * 3.75f, s * 3.75f, -8, c * 2.9f, s * 2.9f, -8.9f, 0.1f, 6).solid(true); } });
        Kit.casing(d, Y, -3.7f, 0.8f, 2, 2.8f); d.mat(SHELL).piece(Stage.MACHINE, () -> Kit.tube(d, Y, 0.8f, 4.2f, 3.1f, 4.3f, 24)); d.mat(FRAME).piece(Stage.MACHINE, () -> Kit.tube(d, Y, 1.8f, 2.2f, 3.6f, 3.6f, 24));
        d.mat(FRAME); for (float z : new float[]{-14.8f, -7.6f, -3, 1.6f}) d.piece(Stage.MACHINE, () -> d.bevel(-1.5f, 1.4f, z - 0.35f, 1.5f, 3.4f, z + 0.35f, 0.1f));
        // fuel
        d.mat(AMBER).pipe(0.28f, 8, -7, 1.5f, -5.5f, -5.4f, 1.5f, -5.5f, -5.4f, 5, -5.5f, -3.9f, 5, -5.8f); d.mat(STEEL).piece(Stage.LINES, () -> d.bevel(-8, 1, -6, -7, 2, -5, 0.1f));
    }

    private static void boiler(Draw d) {
        // the flue: wider and wider, then the banks of tubes one after the other, each cooler than the one before
        d.mat(SHELL).piece(Stage.SHELL, () -> d.loft(null, new float[]{-3.4f, 1.4f, 3.8f, 3.4f, 1.4f, 3.8f, 3.4f, 8.8f, 3.8f, -3.4f, 8.8f, 3.8f}, new float[]{-5, 0.8f, 7, 5, 0.8f, 7, 5, 12, 7, -5, 12, 7}));
        d.mat(FRAME); for (int i = 0; i < 5; i++) { float z = 7 + 2.5f * i; d.piece(Stage.FRAME, () -> d.bevel(-5.4f, 0, z - 0.25f, -4.8f, 12.4f, z + 0.25f, 0.08f).bevel(4.8f, 0, z - 0.25f, 5.4f, 12.4f, z + 0.25f, 0.08f).bevel(-5.4f, 12, z - 0.25f, 5.4f, 12.5f, z + 0.25f, 0.08f)); }
        d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(-5, 0.3f, 7.2f, -4.7f, 12, 17, 0.05f)); d.piece(Stage.SHELL, () -> d.bevel(-5, 12, 7.2f, 5, 12.35f, 17, 0.05f)); d.piece(Stage.SHELL, () -> d.bevel(-5, 0.3f, 16.8f, 5, 12, 17.2f, 0.06f)); d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(4.8f, 0.3f, 7.2f, 5.05f, 2.5f, 17, 0.05f)); d.mat(GLASS).piece(Stage.SHELL, () -> d.box(4.85f, 2.5f, 7.2f, 5, 12, 17));
        for (int i = 0; i < 4; i++) { float z = 8.25f + 2.5f * i; int k = i; d.piece(Stage.MACHINE, () -> { for (int r = 0; r < (d.detail > 0 ? 9 : 4); r++) for (int c = 0; c < 2; c++) { float y = 1.4f + (d.detail > 0 ? 1.15f : 2.6f) * r; d.mat(k < 2 ? HOT : STEEL).bar(-4.6f, y, z + c * 0.9f - 0.45f, 4.6f, y, z + c * 0.9f - 0.45f, 0.26f, 8); } }); }
        // drums on the roof and the stack
        d.mat(SHELL).piece(Stage.MACHINE, () -> d.bar(-4, 13.6f, 9.5f, 4, 13.6f, 9.5f, 1.05f, 16)); d.mat(FRAME).piece(Stage.MACHINE, () -> d.bar(-2.6f, 13.6f, 9.5f, -2.2f, 13.6f, 9.5f, 1.15f, 16).bar(2.2f, 13.6f, 9.5f, 2.6f, 13.6f, 9.5f, 1.15f, 16));
        d.mat(SHELL).piece(Stage.SHELL, () -> d.at(0, 0, 14.6f, () -> d.lathe(24, 1.5f, 12.3f, 2.3f, 12.3f, 1.9f, 14.5f, 1.8f, 27, 1.4f, 27, 1.4f, 14.5f))); d.mat(FRAME).solid(false); for (float y : new float[]{16, 20, 24}) d.at(0, 0, 14.6f, () -> d.ring(1.78f, 2, y, y + 0.35f, 24)); d.at(0, 0, 14.6f, () -> d.mat(AMBER).ring(1.38f, 1.95f, 26.6f, 27.1f, 24)); d.solid(true);
        // steam to the other machine
        d.mat(SHELL).pipe(0.6f, 12, 3, 13.6f, 9.5f, 7.6f, 13.6f, 9.5f, 7.6f, 7.5f, -5.6f, 9.2f, 6, -5.6f); d.mat(SHELL).pipe(0.45f, 10, 5.4f, 1.2f, 12, 8.4f, 1.2f, 12, 8.4f, 1.2f, 3);
    }

    private static void steam(Draw d) { d.at(11, 0, 0, () -> {
        d.mat(CONCRETE).piece(Stage.MACHINE, () -> d.bevel(-2.6f, 0, -9.5f, 2.6f, 1, 12.5f, 0.2f)); Kit.casing(d, 4, -8, -3.4f, 1.6f, 2.3f); Kit.casing(d, 4, -2, 3.6f, 2.4f, 3);
        d.mat(SHELL).piece(Stage.MACHINE, () -> Kit.tube(d, 4, 5.2f, 11.4f, 2.3f, 2.3f, 20)); d.mat(COPPER).piece(Stage.MACHINE, () -> { Kit.tube(d, 4, 5.9f, 6.3f, 2.45f, 2.45f, 20); Kit.tube(d, 4, 10.2f, 10.6f, 2.45f, 2.45f, 20); });
        d.mat(FRAME); for (float z : new float[]{-8.8f, -2.7f, 4.4f, 11.8f}) d.piece(Stage.MACHINE, () -> { d.bevel(-1.2f, 1, z - 0.4f, 1.2f, 3.6f, z + 0.4f, 0.12f); Kit.tube(d, 4, z - 0.4f, z + 0.4f, 1, 1, 12); }); d.piece(Stage.MACHINE, () -> d.bevel(-1.8f, 1, 5.4f, 1.8f, 2.6f, 11.2f, 0.12f));
        // the condenser with its three fans
        d.mat(FRAME); for (int i = 0; i < 4; i++) { float z = -20 + 6.2f * i; for (int s = -1; s < 2; s += 2) { float x = s * 3; d.piece(Stage.FRAME, () -> d.bevel(x - 0.25f, 0, z - 0.25f, x + 0.25f, 9, z + 0.25f, 0.08f)); } }
        for (int s = -1; s < 2; s += 2) { int q = s; d.mat(SHELL).piece(Stage.MACHINE, () -> Kit.plate(d, -20, -1.4f, q * 3.1f, 3.2f, q * 3.4f, 3.2f, q * 0.9f, 8.6f, q * 0.5f, 8.6f)); } d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(-3.3f, 8.8f, -20.3f, 4.1f, 9.6f, -1.1f, 0.12f));
        for (int i = 0; i < 3; i++) Kit.duct(d, 0.5f, 9.6f, -17 + 6.2f * i, 2.6f);
        // the way out for the power
        Kit.transformer(d, -1, 16); for (int i = 0; i < 3; i++) Kit.port(d, 5.5f, 1.5f, 8.5f + 2 * i, 1, 0); d.mat(COPPER).pipe(0.16f, 6, 0, 6.3f, 9, 0, 7.4f, 11, 0, 7.4f, 14.6f, -1, 7.4f, 14.6f); d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(3.6f, 0, 7.6f, 5, 3, 13.4f, 0.15f)); d.mat(SIGNAL).solid(false).box(4.98f, 2.3f, 8, 5.06f, 2.6f, 9).solid(true);
        Kit.post(d, 5.5f, 0, 18.5f);
    }); }

    private static void roof(Draw d) {
        // a light roof over the gas turbine, open to the side
        d.mat(FRAME); for (int i = 0; i < 4; i++) { float z = -14.6f + 5.6f * i; d.piece(Stage.FRAME, () -> d.bevel(-6.6f, 0, z - 0.3f, -6, 11.4f, z + 0.3f, 0.1f).bevel(5.6f, 0, z - 0.3f, 6.2f, 10.2f, z + 0.3f, 0.1f)); d.piece(Stage.FRAME, () -> Kit.plate(d, z - 0.2f, z + 0.2f, -6.6f, 10.6f, 6.6f, 9.4f, 6.6f, 10.2f, -6.6f, 11.4f)); }
        for (int i = 0; i < 3; i++) { float z = -14.3f + 5.6f * i; d.mat(SHELL).piece(Stage.SHELL, () -> Kit.plate(d, z, z + 5, -6.9f, 11.4f, -1.2f, 10.9f, -1.2f, 11.3f, -6.9f, 11.8f)); d.piece(Stage.SHELL, () -> Kit.plate(d, z, z + 5, 2.4f, 10.6f, 7, 10.15f, 7, 10.5f, 2.4f, 10.95f)); d.mat(GLASS).piece(Stage.SHELL, () -> Kit.plate(d, z, z + 5, -1.2f, 10.98f, 2.4f, 10.65f, 2.4f, 10.8f, -1.2f, 11.15f)); }
        d.mat(LAMP).solid(false).box(-4, 10.55f, -14, -3.7f, 10.7f, 2).box(4, 9.8f, -14, 4.3f, 9.95f, 2).solid(true); Kit.wall(d, -6.3f, 2.2f, -6.3f, -14.6f, 0, 10.4f, 20, 5.6f);
    }
    @Override public void pose(int layout, View v, Pose p) {
        p.local("gas").rotateZ((float) (v.angle[3] % 6.283185307)); p.local("steam").rotateZ((float) (v.angle[4] % 6.283185307)); for (int i = 0; i < 3; i++) p.local("fan/" + i).rotateY((float) (v.angle[4] * 0.8 + i));
        for (int i = 0; i < 5; i++) p.local("vane/" + i).rotateX(1.35f - 1.2f * Math.min(1, v.value[3] / 14 * (0.35f + 0.65f * v.value[7])));
    }
}
