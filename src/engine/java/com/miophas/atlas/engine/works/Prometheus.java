// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import static com.miophas.atlas.engine.works.Kit.D;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/** PROMETHEUS: the derrick. The drive goes down with the pipe, comes up again, an arm brings the next pipe. Front: +z. */
public final class Prometheus implements Work {
    private static final float FLOOR = 7, LOW = 9.5f, WAY = 27, TOP = 52;
    @Override public String id() { return "prometheus"; }
    @Override public Plant plant(int layout) { return new DrillPlant(); }
    @Override public Drawing draw(int layout, int detail, boolean seen) {
        var b = Drawing.builder(detail, seen);
        b.zone("core", d -> { Kit.slab(d, -14, -16, 20, 16); derrick(d); mud(d); silo(d); });
        b.joint("drive", null, "core", new Matrix4f().translation(0, LOW, 0), d -> {
            d.mat(SHELL).bevel(-1.6f, 1.2f, -1.3f, 1.6f, 4.8f, 1.3f, 0.25f); d.mat(FRAME).bevel(-3.3f, 2, -0.5f, 3.3f, 3, 0.5f, 0.12f).bevel(-1, 4.8f, -0.8f, 1, 6, 0.8f, 0.15f); d.mat(AMBER).box(-3.5f, 1.8f, -0.6f, -3.1f, 3.2f, 0.6f).box(3.1f, 1.8f, -0.6f, 3.5f, 3.2f, 0.6f); d.mat(COPPER).bar(-0.9f, 2, 1.35f, -0.9f, 4.2f, 1.35f, 0.3f, 8).bar(0.9f, 2, 1.35f, 0.9f, 4.2f, 1.35f, 0.3f, 8); d.mat(STEEL).bar(0, 0.4f, 0, 0, 1.3f, 0, 0.7f, 12).bar(0, 6, -0.6f, 0, 6, 0.6f, 0.9f, 14); });
        b.joint("string", null, "core", new Matrix4f().translation(0, LOW, 0), d -> { d.mat(STEEL).bar(0, -12, 0, 0, 0.6f, 0, 0.3f, 10); d.mat(AMBER).box(0.26f, -1.2f, -0.1f, 0.4f, -0.3f, 0.1f); d.mat(STEEL).bar(0, -2.2f, 0, 0, -1.3f, 0, 0.45f, 10).bar(0, -8.4f, 0, 0, -7.6f, 0, 0.45f, 10); });
        b.joint("table", null, "core", new Matrix4f().translation(0, FLOOR, 0), d -> { d.mat(FRAME).ring(0.5f, 2, 0, 0.5f, 20); d.mat(AMBER); d.around(4, 0, i -> d.box(1.4f, 0.5f, -0.2f, 1.9f, 0.62f, 0.2f)); });
        b.joint("arm", null, "core", new Matrix4f().translation(3.2f, FLOOR + 1, -3.2f), d -> { d.mat(FRAME).bar(0, -1, 0, 0, 17, 0, 0.5f, 10); d.mat(SHELL).bevel(-0.4f, 3, 0, 0.4f, 4, 4.2f, 0.1f).bevel(-0.4f, 14, 0, 0.4f, 15, 4.2f, 0.1f); d.mat(AMBER).box(-0.6f, 2.9f, 4.1f, 0.6f, 4.1f, 4.7f).box(-0.6f, 13.9f, 4.1f, 0.6f, 15.1f, 4.7f); });
        b.joint("pipe", "arm", "core", new Matrix4f().translation(0, 0, 4.55f), d -> d.mat(STEEL).bar(0, 0.2f, 0, 0, 24, 0, 0.28f, 10).bar(0, 0.2f, 0, 0, 1, 0, 0.42f, 10));
        for (int i = 0; i < 2; i++) { float z = i * 6 - 8; b.joint("crank/" + i, null, "core", new Matrix4f().translation(11, 2.2f, z), d -> { d.mat(FRAME).bar(0, 0, -0.7f, 0, 0, -0.3f, 1.5f, 18).bar(0, 0, 0.3f, 0, 0, 0.7f, 1.5f, 18); d.mat(STEEL).bar(0.9f, 0, -0.4f, 0.9f, 0, 0.4f, 0.3f, 10); d.mat(AMBER).box(-1.3f, -0.2f, 0.68f, -0.8f, 0.2f, 0.76f); }); b.joint("ram/" + i, null, "core", new Matrix4f().translation(14, 2.2f, z), d -> d.mat(STEEL).bar(0, 0, 0, 3, 0, 0, 0.35f, 10).mat(FRAME).bevel(-0.4f, -0.5f, -0.4f, 0.4f, 0.5f, 0.4f, 0.1f)); b.joint("rod/" + i, "crank/" + i, "core", new Matrix4f().translation(0.9f, 0, 0), d -> d.mat(SHELL).bevel(0, -0.2f, -0.18f, 3.2f, 0.2f, 0.18f, 0.06f)); }
        b.spot("core", "core", 0.5f, 0.5f, 15.5f, 0, 0, 1).spot("input", "core", 19.5f, 1.5f, 0.5f, 1, 0, 0).spot("input", "core", 19.5f, 1.5f, 3.5f, 1, 0, 0).spot("output", "core", -13.5f, 1.5f, 8.5f, -1, 0, 0).room(-14, 0, -16, 20, 60, 16); return b.build();
    }
    private static void derrick(Draw d) {
        for (int i = 0; i < 4; i++) { float x = (i & 1) == 0 ? -6 : 6, z = (i & 2) == 0 ? -6 : 6, s = Math.signum(x), t = Math.signum(z); d.mat(CONCRETE).piece(Stage.GROUND, () -> d.bevel(x - 1.5f, 0, z - 1.5f, x + 1.5f, 1, z + 1.5f, 0.2f)); d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(x - 0.8f, 1, z - 0.8f, x + 0.8f, FLOOR - 1, z + 0.8f, 0.2f));
            // legs that lean to each other
            for (int k = 0; k < 5; k++) { float y0 = FLOOR + 9 * k, y1 = y0 + 9, a = 5.2f - 0.62f * k, e = a - 0.62f; d.mat(FRAME).piece(Stage.FRAME, () -> d.loft(null, new float[]{s * a - 0.45f, y0, t * a - 0.45f, s * a + 0.45f, y0, t * a - 0.45f, s * a + 0.45f, y0, t * a + 0.45f, s * a - 0.45f, y0, t * a + 0.45f}, new float[]{s * e - 0.4f, y1, t * e - 0.4f, s * e + 0.4f, y1, t * e - 0.4f, s * e + 0.4f, y1, t * e + 0.4f, s * e - 0.4f, y1, t * e + 0.4f})); } }
        for (int k = 0; k < 5; k++) { float y0 = FLOOR + 9 * k, y1 = y0 + 9, a = 5.2f - 0.62f * k, e = a - 0.62f; for (int q = 0; q < 4; q++) { if (q == 3 && k < 2) continue; d.turn(90 * q * D, () -> { d.mat(FRAME).stage(Stage.FRAME).solid(false); d.bevel(e - 0.25f, y1 - 0.3f, -e, e + 0.25f, y1 + 0.2f, e, 0.08f); d.mat(SHELL).bar(a, y0 + 0.4f, -a, e, y1 - 0.3f, e, 0.2f, 6).bar(a, y0 + 0.4f, a, e, y1 - 0.3f, -e, 0.2f, 6); d.solid(true); }); } }
        // the drill floor with a wind wall of silver, open to the front
        d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(-9, FLOOR - 1, -8, 9, FLOOR - 0.4f, 8, 0.15f)); for (int i = 0; i < 4; i++) { float x = i < 2 ? -9 : 1.5f, x1 = i < 2 ? -1.5f : 9, z = (i & 1) == 0 ? -8 : 1.5f, z1 = (i & 1) == 0 ? -1.5f : 8; d.mat(DECK).piece(Stage.FITTINGS, () -> d.box(x, FLOOR - 0.5f, z, x1, FLOOR, z1)); } d.mat(DECK).piece(Stage.FITTINGS, () -> d.box(-1.5f, FLOOR - 0.5f, -8, 1.5f, FLOOR, -2).box(-1.5f, FLOOR - 0.5f, 2, 1.5f, FLOOR, 8));
        Kit.wall(d, -9, -8, 9, -8, FLOOR, FLOOR + 4, FLOOR + 9, 4.5f); Kit.wall(d, -9, 8, -9, -8, FLOOR, FLOOR + 4, FLOOR + 9, 4); d.rail(9, FLOOR, -8, 9, FLOOR, 8); d.rail(-9, FLOOR, 8, 3, FLOOR, 8); d.mat(LAMP).solid(false).box(-8.5f, FLOOR + 3.6f, -7.7f, 8.5f, FLOOR + 3.75f, -7.5f).solid(true);
        d.stairs(6.5f, 0, 15, 6.5f, FLOOR, 8, 3); // the cabin of the driller
        d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(-8.6f, FLOOR + 3.3f, 2.6f, -3.9f, FLOOR + 3.9f, 7.6f, 0.15f)); d.mat(GLASS).piece(Stage.SHELL, () -> d.box(-4.4f, FLOOR + 1, 3, -4.25f, FLOOR + 3.3f, 7.2f).box(-8.3f, FLOOR + 1, 7.1f, -4.4f, FLOOR + 3.3f, 7.25f)); d.mat(FRAME).piece(Stage.SHELL, () -> d.box(-4.5f, FLOOR, 3, -4.1f, FLOOR + 1, 7.3f).box(-8.4f, FLOOR, 6.9f, -4.5f, FLOOR + 1, 7.3f)); d.mat(SIGNAL).solid(false).box(-4.08f, FLOOR + 0.5f, 4, -4.02f, FLOOR + 0.7f, 5).solid(true);
        // the crown: blocks for the cables, a walk, a light
        d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(-3, TOP, -3, 3, TOP + 0.8f, 3, 0.15f)); d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(-2, TOP + 0.8f, -1.5f, 2, TOP + 2.6f, 1.5f, 0.2f)); d.mat(AMBER).solid(false).box(-3.05f, TOP + 0.3f, -3.05f, 3.05f, TOP + 0.5f, 3.05f).solid(true); d.mat(STEEL).solid(false); for (int s = -1; s < 2; s += 2) d.bar(s * 0.7f, FLOOR + 30, 0, s * 0.7f, TOP, 0, 0.07f, 6); d.solid(true); d.mat(LAMP).solid(false).ball(0, TOP + 3.1f, 0, 0.35f, 8).solid(true);
        for (int s = -1; s < 2; s += 2) d.mat(STEEL).stage(Stage.FRAME).solid(false).box(s * 3.55f - 0.15f, FLOOR, -0.3f, s * 3.55f + 0.15f, FLOOR + 36, 0.3f).solid(true); // rails of the drive
        // the rack: pipes that wait
        d.mat(FRAME).piece(Stage.FITTINGS, () -> d.bevel(4, FLOOR, -7.4f, 8.4f, FLOOR + 0.4f, -5, 0.08f)); d.stage(Stage.FITTINGS).solid(false).mat(STEEL); for (int i = 0; i < 12; i++) d.bar(4.4f + 0.7f * (i % 6), FLOOR + 0.4f, -6.8f + 0.8f * (i / 6), 4.3f + 0.5f * (i % 6), FLOOR + 24.5f, -5.4f + 0.7f * (i / 6), 0.26f, d.detail > 1 ? 8 : 5); d.solid(true); d.mat(FRAME).stage(Stage.FITTINGS).solid(false).box(4, FLOOR + 22, -5.9f, 7.6f, FLOOR + 22.4f, -5.6f).solid(true);
        // the well head below
        d.mat(FRAME).piece(Stage.MACHINE, () -> d.lathe(16, 0, 0, 1.6f, 0, 1.6f, 1, 1, 1.2f, 1, 4, 1.4f, 4.2f, 1.4f, 5.4f, 0, 5.4f)); d.mat(AMBER).piece(Stage.MACHINE, () -> d.bevel(-2.2f, 1.8f, -0.6f, 2.2f, 3, 0.6f, 0.12f));
    }
    private static void mud(Draw d) {
        for (int i = 0; i < 2; i++) { float z = i * 6 - 8; d.mat(CONCRETE).piece(Stage.GROUND, () -> d.bevel(9, 0, z - 1.8f, 18.6f, 0.6f, z + 1.8f, 0.15f)); d.mat(SHELL).piece(Stage.MACHINE, () -> d.bevel(16, 0.6f, z - 1.2f, 18.4f, 3.8f, z + 1.2f, 0.2f)); d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(9.2f, 0.6f, z - 1.5f, 12.8f, 1.1f, z + 1.5f, 0.1f).box(10.7f, 1, z - 1.5f, 11.3f, 2.6f, z - 1).box(10.7f, 1, z + 1, 11.3f, 2.6f, z + 1.5f)); d.mat(COPPER).solid(false).box(16.2f, 3.8f, z - 0.3f, 18.2f, 4, z + 0.3f).solid(true); }
        d.mat(STEEL).pipe(0.35f, 10, 17, 3.6f, -5, 17, 5.2f, -5, 8.5f, 5.2f, -5, 2, 5.2f, -2, 2, 4.6f, 0);
        for (int i = 0; i < 3; i++) { float z = -14.5f; float x = -12 + 7.5f * i; d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(x, 0, z, x + 6.5f, 3, z + 5, 0.2f)); d.mat(SHELL).piece(Stage.MACHINE, () -> d.bevel(x - 0.2f, 3, z - 0.2f, x + 6.7f, 3.4f, z + 5.2f, 0.1f)); d.mat(DECK).stage(Stage.FITTINGS).box(x + 0.6f, 3.4f, z + 0.6f, x + 5.9f, 3.5f, z + 4.4f); }
    }
    private static void silo(Draw d) {
        d.mat(FRAME); for (int i = 0; i < 4; i++) { float x = -12.8f + ((i & 1) == 0 ? 0 : 5), z = 5.8f + ((i & 2) == 0 ? 0 : 5.4f); d.piece(Stage.FRAME, () -> d.bevel(x - 0.3f, 0, z - 0.3f, x + 0.3f, 6, z + 0.3f, 0.08f)); } d.at(-10.3f, 0, 8.5f, () -> { d.mat(SHELL).piece(Stage.MACHINE, () -> d.lathe(24, 0, 2.4f, 0.9f, 2.4f, 3.1f, 5.6f, 3.1f, 12, 0, 12)); d.mat(FRAME).piece(Stage.FRAME, () -> d.ring(3, 3.3f, 5.5f, 6.1f, 24).ring(3, 3.3f, 11.6f, 12.2f, 24)); d.mat(SHELL).piece(Stage.SHELL, () -> d.lathe(24, 0, 12.2f, 3.1f, 12.2f, 1, 13.4f, 0, 13.4f)); });
        d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(-13, 0, 7.4f, -9.4f, 2.2f, 9.6f, 0.12f)); Kit.port(d, -13.5f, 1.5f, 8.5f, -1, 0); // the belt that lifts the ore from the shaker
        d.mat(FRAME).girder(-3.5f, 3, -3, -10.3f, 14, 7.6f, 1.2f, 0.12f, 7); d.mat(SHELL).stage(Stage.SHELL).solid(false).bevel(-11.3f, 13.2f, 7, -9.3f, 15, 9, 0.15f).solid(true); d.mat(SHELL).piece(Stage.MACHINE, () -> d.bevel(-5.5f, 1.2f, -5, -2, 3.4f, -1.6f, 0.15f));
        d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(17, 0, -0.5f, 19, 2.6f, 4.5f, 0.15f)); Kit.port(d, 19.5f, 1.5f, 0.5f, 1, 0); Kit.port(d, 19.5f, 1.5f, 3.5f, 1, 0); Kit.transformer(d, 12.5f, 8); Kit.post(d, 0.5f, 0, 15.3f);
    }
    @Override public void pose(int layout, View v, Pose p) {
        float up = WAY * v.value[1], turn = (float) (-v.angle[3] % 6.283185307); p.local("drive").translate(0, up, 0); p.local("string").translate(0, up, 0).rotateY(turn); p.local("table").rotateY(turn);
        p.local("arm").rotateY((float) (Math.PI * 0.5 * (1 - v.value[4])) - 0.78f); p.local("pipe").translate(0, v.value[4] > 0.02f ? 0 : -60, 0);
        for (int i = 0; i < 2; i++) { double a = v.angle[5] + i * Math.PI / 2, s = 0.9 * Math.sin(a), b = Math.asin(s / 3.2); p.local("crank/" + i).rotateZ((float) a); p.local("rod/" + i).rotateZ((float) (-a - b)); p.local("ram/" + i).translate((float) (0.9 * Math.cos(a) + 3.2 * Math.cos(b)) - 3, 0, 0); }
    }
}
