// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.draw;

import com.miophas.atlas.engine.geom.Cubes;
import com.miophas.atlas.engine.geom.Quads;

/** The small machine that carries blocks at a site: a squared body, four arms with square rotor guards, and a grip below. Its middle is at zero. */
public final class Drone {
    public static final Quads BODY = body(), ROTOR = new Cubes().skin("graphite").px(-3, -0.25, -0.5, 3, 0.25, 0.5).px(-0.5, -0.24, -3, 0.5, 0.24, 3).quads;
    /** The middles of the rotors, in blocks. */
    public static final float[] AT = {-0.5f, 0.16f, -0.5f, 0.5f, 0.16f, -0.5f, -0.5f, 0.16f, 0.5f, 0.5f, 0.16f, 0.5f};
    private static Quads body() {
        var c = new Cubes(); c.skin("silver").px(-4, -2, -5, 4, 2, 5).skin("graphite").px(-3, 2, -4, 3, 3, 4).px(-5, -1, -2, -4, 1, 2).px(4, -1, -2, 5, 1, 2).skin("light").glow(1).px(-2, -0.5, -5.25, 2, 0.5, -5).px(-2, -0.5, 5, 2, 0.5, 5.25);
        for (int i = 0; i < 4; i++) { float x = (i & 1) * 2 - 1, z = (i >> 1) * 2 - 1, mx = 8 * x, mz = 8 * z; c.skin("steel_dark").px(Math.min(3 * x, mx) - (x > 0 ? 0 : 0), 0, mz * 0.55 - 0.75, Math.max(3 * x, mx), 1.5, mz * 0.55 + 0.75).px(mx - 0.75, 0, Math.min(mz * 0.5, mz), mx + 0.75, 1.5, Math.max(mz * 0.5, mz)).skin("steel").px(mx - 3.5, 1.5, mz - 3.5, mx + 3.5, 3.5, mz - 3).px(mx - 3.5, 1.5, mz + 3, mx + 3.5, 3.5, mz + 3.5).px(mx - 3.5, 1.5, mz - 3, mx - 3, 3.5, mz + 3).px(mx + 3, 1.5, mz - 3, mx + 3.5, 3.5, mz + 3).skin("steel_dark").px(mx - 1, 1.5, mz - 1, mx + 1, 2.3, mz + 1); }
        c.skin("steel_dark").px(-2, -4, -0.75, 2, -2, 0.75).skin("steel").px(-3, -6, -1, -2, -3, 1).px(2, -6, -1, 3, -3, 1); return c.quads;
    }
    private Drone() { }
}
