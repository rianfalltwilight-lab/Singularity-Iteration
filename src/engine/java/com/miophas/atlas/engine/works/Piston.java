// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.plant.*;
import org.joml.Matrix4f;

/** The free-piston generator: one block with a window. Two pistons fly at each other behind the glass; where they meet it burns. */
public final class Piston extends Base {
    @Override public String id() { return "piston"; }
    @Override public Plant plant(int l) { return new PistonPlant(); }
    @Override protected Drawing make(int l) {
        var b = Drawing.builder().zone("core", p -> p.set(Kind.PISTON, 2, 0, 0, 0));
        b.joint("body", null, "core", new Matrix4f(), c -> { c.skin("steel_dark").px(1.6, 3.9, 2.4, 14.4, 4.9, 5.9).px(1.6, 11.1, 2.4, 14.4, 12.1, 5.9).skin("copper").px(1.6, 4.9, 2.9, 3.6, 11.1, 5.9).px(12.4, 4.9, 2.9, 14.4, 11.1, 5.9).px(4.6, 4.9, 4.9, 6, 11.1, 5.9).px(10, 4.9, 4.9, 11.4, 11.1, 5.9).skin("steel").px(7.2, 12.1, 3, 8.8, 14.4, 4.8); });
        for (int s = 0; s < 2; s++) b.joint(s == 0 ? "left" : "right", null, "core", new Matrix4f().translation(0.5f, 0.5f, 0.25f).rotateY(s * (float) Math.PI), c -> c.skin("steel").px(-4.6, -2.5, -1.2, -2.2, 2.5, 1.2).skin("amber").px(-3.9, -2.55, -1.25, -3.5, 2.55, 1.25).skin("steel_dark").px(-7, -0.8, -0.8, -4.6, 0.8, 0.8));
        b.joint("fire", null, "core", new Matrix4f(), c -> c.skin("light").glow(2).px(6.8, 5.2, 3.2, 9.2, 10.8, 5.4)); b.joint("lights", null, "core", new Matrix4f(), c -> { c.skin("light").glow(3); for (int i = 0; i < 3; i++) c.px(3 + i * 1.6, 2.2, 3.6, 4 + i * 1.6, 3.2, 4.4); });
        b.spot("core", "core", 0.5, 0.5, 0.5, 0, 0, -1); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) {
        double beat = v.angle[1], near = 0.5 + 0.5 * Math.cos(beat), x = (0.1 + near * 0.9) * v.value[2] * 2.0 / 16; p.more("left").translate((float) x, 0, 0); p.more("right").translate((float) x, 0, 0);
        double fire = Math.pow(near, 6) * v.value[2]; var m = p.more("fire"); float w = (float) Math.max(0.02, fire * 0.9); m.translate(0.5f, 0.5f, 0.27f).scale(w, 0.4f + 0.6f * w, w).translate(-0.5f, -0.5f, -0.27f); p.glow(2, 0.55 * v.value[3] + fire); p.glow(3, v.value[4]); p.glow(1, v.value[4]);
    }
}
