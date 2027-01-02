// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/** The free-piston generator: one block. The cylinder lies across it, half open, and both pistons are seen from the front and from above. Front: +z. */
public final class Piston implements Work {
    @Override public String id() { return "piston"; }
    @Override public Plant plant(int layout) { return new PistonPlant(); }
    @Override public Drawing draw(int layout, int detail, boolean seen) {
        var b = Drawing.builder(detail, seen); float p = 1 / 16f;
        b.zone("core", d -> d.at(0.5f, 0, 0.5f, () -> {
            d.mat(SHELL).bevel(-8 * p, 0, -8 * p, 8 * p, 3 * p, 8 * p, p * 0.6f); d.mat(FRAME).box(-7 * p, 3 * p, -7 * p, 7 * p, 4 * p, 7 * p);
            // end plates with the gas springs
            for (int s = -1; s < 2; s += 2) { d.mat(SHELL).bevel(s * 6.5f * p - 1.5f * p, 3 * p, -7.5f * p, s * 6.5f * p + 1.5f * p, 15 * p, 7.5f * p, p * 0.6f); d.mat(FRAME).bar(s * 8.1f * p, 9 * p, 0, s * 4.5f * p, 9 * p, 0, 3.6f * p, 14); d.mat(STEEL).bar(s * 8.3f * p, 9 * p, 0, s * 8 * p, 9 * p, 0, 2.2f * p, 12);
                d.mat(COPPER).bar(s * 4.4f * p, 9 * p, 0, s * 3.7f * p, 9 * p, 0, 4.4f * p, 16).bar(s * 3.2f * p, 9 * p, 0, s * 2.5f * p, 9 * p, 0, 4.4f * p, 16); }
            // back half of the cylinder, and a beam over it
            d.mat(FRAME).with(new Matrix4f().translation(-5 * p, 9 * p, 0).rotateZ((float) (-Math.PI / 2)), () -> d.turned(-62 * Kit.D, 148 * Kit.D, 20, 3.4f * p, 0, 4 * p, 0, 4 * p, 10 * p, 3.4f * p, 10 * p));
            d.mat(SHELL).bevel(-5 * p, 13.4f * p, -7 * p, 5 * p, 15 * p, -2 * p, p * 0.5f).box(-5 * p, 4 * p, -7.4f * p, 5 * p, 14 * p, -5.6f * p); d.mat(LAMP).box(-4 * p, 13.1f * p, -3 * p, 4 * p, 13.45f * p, -2.4f * p); d.mat(HOT).bar(-1.2f * p, 9 * p, 0, 1.2f * p, 9 * p, 0, 2.2f * p, 14);
            d.mat(SIGNAL).box(-7 * p, 1 * p, 7.9f * p, -5 * p, 2 * p, 8.05f * p); d.mat(AMBER).box(-4.6f * p, 3.9f * p, 6 * p, 4.6f * p, 4.15f * p, 6.5f * p);
        }));
        for (int s = -1; s < 2; s += 2) { int q = s; b.joint(s < 0 ? "left" : "right", null, "core", new Matrix4f().translation(0.5f + s * 3.2f * p, 9 * p, 0.5f), d -> {
            d.mat(STEEL).bar(-1.1f * p, 0, 0, 1.1f * p, 0, 0, 3.2f * p, 18); d.mat(AMBER).bar(-0.25f * p, 0, 0, 0.25f * p, 0, 0, 3.3f * p, 18); d.mat(STEEL).bar(q * 1.1f * p, 0, 0, q * 3 * p, 0, 0, 1.1f * p, 10); }); }
        return b.build();
    }
    @Override public void pose(int layout, View v, Pose p) {
        // a free piston turns round fast at the fire and slowly at the gas spring
        double a = v.angle[1], s = 0.5 - 0.5 * Math.cos(a); float x = (float) ((Math.pow(s, 0.75) - 0.5) * 2) * 1.6f / 16 * v.value[2];
        p.local("left").translate(-x, 0, 0); p.local("right").translate(x, 0, 0);
    }
}
