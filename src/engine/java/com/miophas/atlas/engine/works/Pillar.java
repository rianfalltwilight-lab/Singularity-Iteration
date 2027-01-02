// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import static com.miophas.atlas.engine.works.Kit.D;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/** The pillar: a weight as large as a house that climbs a column of magnets. How high it hangs is how much is stored. Front: +z. */
public final class Pillar implements Work {
    public static final float LOW = 7, WAY = 66, TOP = 92;
    @Override public String id() { return "pillar"; }
    @Override public Plant plant(int layout) { return new PillarPlant(); }
    @Override public Drawing draw(int layout, int detail, boolean seen) {
        var b = Drawing.builder(detail, seen);
        b.zone("core", Pillar::foot).zone("core", Pillar::column);
        b.joint("weight", null, "core", new Matrix4f().translation(0, LOW, 0), Pillar::weight);
        for (int i = 0; i < 8; i++) { int k = i; b.joint("shoe/" + i, "weight", "core", new Matrix4f().rotationY((22.5f + 45 * i) * D), d -> { d.mat(FRAME).bevel(5.4f, 1, -0.7f, 7.6f, 2.6f, 0.7f, 0.1f).bevel(5.4f, 11, -0.7f, 7.6f, 12.6f, 0.7f, 0.1f); d.mat(AMBER).box(5.3f, 1.4f, -0.45f, 5.45f, 2.2f, 0.45f).box(5.3f, 11.4f, -0.45f, 5.45f, 12.2f, 0.45f); }); }
        b.spot("core", "core", 0.5f, 0.5f, 22.5f, 0, 0, 1); for (int i = 0; i < 4; i++) { b.spot(i < 2 ? "input" : "port", "core", i % 2 * 3 - 1 + (i < 2 ? -8 : 7.5f) + (i < 2 ? 0.5f : 0), 1.5f, -22.5f, 0, 0, -1); }
        b.room(-23, 0, -23, 23, 99, 23); return b.build();
    }
    private static void foot(Draw d) {
        d.around(16, 11.25f * D, i -> d.mat(CONCRETE).piece(Stage.GROUND, () -> d.sector(-11.25f * D, 11.25f * D, 8, 23, -1, 0, 32))); d.mat(CONCRETE).piece(Stage.GROUND, () -> d.lathe(32, 0, -1, 8, -1, 8, 0, 0, 0));
        d.around(16, 11.25f * D, i -> { d.mat(FRAME).sector(-11.25f * D, 11.25f * D, 22.2f, 23, 0, 0.5f, 32); d.mat(LAMP).solid(false).sector(-10.6f * D, 10.6f * D, 22.95f, 23.05f, 0.14f, 0.3f, 32).solid(true); });
        // the cradle on which the weight rests, with its dampers
        d.around(8, 0, i -> { d.mat(CONCRETE).piece(Stage.FRAME, () -> Kit.plate(d, -1.1f, 1.1f, 5.5f, 0, 19, 0, 17.5f, 3.4f, 6, 5.5f)); d.mat(STEEL).piece(Stage.MACHINE, () -> d.bar(14, 3.5f, 0, 14, 6, 0, 0.8f, 12)); d.mat(RUBBER).piece(Stage.MACHINE, () -> d.bar(14, 6, 0, 14, 6.7f, 0, 1.2f, 14)); d.mat(AMBER).solid(false).bar(14, 5.7f, 0, 14, 5.9f, 0, 0.95f, 14).solid(true); });
        // converter houses between the ribs
        d.around(8, 22.5f * D, i -> { if (i == 5) return; d.mat(SHELL).piece(Stage.MACHINE, () -> d.bevel(12.2f, 0, -2.6f, 17, 3, 2.6f, 0.25f)); d.mat(FRAME).solid(false).box(17, 0.6f, -1.8f, 17.06f, 2.3f, 1.8f).solid(true); d.mat(LAMP).solid(false).box(17.04f, 2.45f, -1.8f, 17.1f, 2.58f, 1.8f).solid(true); d.mat(COPPER).pipe(0.3f, 8, 12.4f, 1.6f, 0, 6, 1.6f, 0); });
        for (int i = 0; i < 2; i++) { float x = i == 0 ? -7 : 9; d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(x - 4, 0, -22, x + 2, 3, -19.4f, 0.15f)); d.mat(i == 0 ? AMBER : LAMP).solid(false).box(x - 3.6f, 2.5f, -22.06f, x + 1.6f, 2.65f, -22).solid(true); } for (int i = 0; i < 4; i++) Kit.port(d, i % 2 * 3 - 1 + (i < 2 ? -7.5f : 7.5f), 1.5f, -22.5f, 0, -1);
        Kit.post(d, 0.5f, 0, 22.3f);
    }
    private static void column(Draw d) {
        // core of concrete, eight rails, and a ring of coils every four blocks
        int n = 22; for (int i = 0; i < n; i++) { float y0 = TOP * i / n, y1 = TOP * (i + 1) / n; d.mat(CONCRETE).piece(Stage.FRAME, () -> d.lathe(16, 2.4f, y0, 4, y0, 4, y1, 2.4f, y1)); d.mat(COPPER).piece(Stage.LINES, () -> d.ring(3.9f, 4.55f, y0 + 1.4f, y0 + 2.5f, 32)); d.mat(FRAME).piece(Stage.LINES, () -> d.ring(3.9f, 4.7f, y0 + 1.1f, y0 + 1.4f, 32).ring(3.9f, 4.7f, y0 + 2.5f, y0 + 2.8f, 32)); }
        d.around(8, 22.5f * D, i -> { for (int k = 0; k < 8; k++) { float y0 = TOP * k / 8, y1 = TOP * (k + 1) / 8; d.mat(STEEL).piece(Stage.FRAME, () -> d.box(4, y0, -0.4f, 5.2f, y1, 0.4f)); } });
        // marks on the rails: each ring of light is one tenth
        for (int i = 0; i <= 10; i++) { float y = LOW + 6.5f + WAY * i / 10; d.mat(LAMP).solid(false).ring(4.68f, 4.78f, y - 0.1f, y + 0.1f, 32).solid(true); }
        // the crown
        d.mat(FRAME).piece(Stage.FRAME, () -> d.lathe(32, 3, TOP - 2, 4.4f, TOP - 2, 10, TOP + 1, 10, TOP + 1.6f, 0, TOP + 1.6f, 0, TOP)); d.around(16, 0, i -> d.mat(SHELL).piece(Stage.SHELL, () -> d.sector(-10.8f * D, 10.8f * D, 7, 10.6f, TOP + 1.6f, TOP + 3.2f, 32))); d.mat(DECK).piece(Stage.FITTINGS, () -> d.ring(0, 7, TOP + 1.6f, TOP + 2, 32)); d.mat(LAMP).solid(false).ring(10.5f, 10.7f, TOP + 2.2f, TOP + 2.5f, 32).solid(true); d.mat(AMBER).solid(false).ring(9.8f, 10.1f, TOP + 1.1f, TOP + 1.3f, 32).solid(true);
        d.around(4, 0, i -> d.mat(FRAME).piece(Stage.FRAME, () -> Kit.plate(d, -0.3f, 0.3f, 1, TOP + 2, 4.5f, TOP + 2, 1, TOP + 7))); d.mat(STEEL).stage(Stage.FITTINGS).bar(0, TOP + 2, 0, 0, TOP + 12, 0, 0.35f, 0.08f, 8); d.mat(AMBER).solid(false).ball(0, TOP + 12, 0, 0.3f, 8).solid(true);
    }
    private static void weight(Draw d) {
        // sixteen wedges of heavy concrete in a silver corset
        d.around(16, 0, i -> { d.mat(CONCRETE).sector(-10.9f * D, 10.9f * D, 7.4f, 17.4f, 0.5f, 13, 32); d.mat(SHELL).sector(-10.6f * D, 10.6f * D, 17.3f, 17.8f, 1.2f, 5.6f, 32).sector(-10.6f * D, 10.6f * D, 17.3f, 17.8f, 7.9f, 12.3f, 32); });
        d.mat(FRAME).lathe(32, 7.2f, 0, 17.9f, 0, 17.9f, 1, 7.2f, 1).ring(7.2f, 17.9f, 12.5f, 13.5f, 32).ring(17.2f, 17.75f, 5.7f, 7.8f, 32); d.mat(LAMP).ring(17.7f, 17.85f, 6.5f, 7, 64); d.mat(AMBER).ring(17.85f, 17.97f, 0.35f, 0.6f, 32).ring(17.85f, 17.97f, 12.9f, 13.15f, 32);
        d.around(8, 0, i -> d.mat(STEEL).bar(15.6f, 13.5f, 0, 15.6f, 14, 0, 0.8f, 12).mat(FRAME).box(8, 13.5f, -0.35f, 15, 14, 0.35f)); d.mat(COPPER).ring(6.2f, 7.3f, 4, 9.5f, 32); d.mat(FRAME).ring(6, 7.3f, 3.5f, 4, 32).ring(6, 7.3f, 9.5f, 10, 32);
    }
    @Override public void pose(int layout, View v, Pose p) { p.local("weight").translate(0, WAY * v.value[1], 0); for (int i = 0; i < 8; i++) p.local("shoe/" + i).translate(-0.08f * Math.max(v.value[3], v.value[4]), 0, 0); }
}
