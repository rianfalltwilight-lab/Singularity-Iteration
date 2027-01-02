// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Mat.*;
import com.miophas.atlas.engine.geom.Draw;
import com.miophas.atlas.engine.geom.Mat;
import com.miophas.atlas.engine.geom.Stage;
import org.joml.Matrix4f;

/** Parts that more than one building has. All of them stand on y = 0. */
final class Kit {
    static final float D = (float) (Math.PI / 180);
    private Kit() { }

    /** A slab one block thick with its top at 0, a kerb with a line of light around it. Nothing has to be dug. */
    static void slab(Draw d, float x0, float z0, float x1, float z1) {
        for (float x = x0; x < x1; x += 8) for (float z = z0; z < z1; z += 8) { float a = x, b = z, c = Math.min(x + 8, x1), e = Math.min(z + 8, z1); d.mat(CONCRETE).piece(Stage.GROUND, () -> d.box(a, -1, b, c, 0, e)); }
        d.mat(FRAME).piece(Stage.GROUND, () -> d.box(x0, 0, z0, x1, 0.5f, z0 + 0.6f).box(x0, 0, z1 - 0.6f, x1, 0.5f, z1).box(x0, 0, z0 + 0.6f, x0 + 0.6f, 0.5f, z1 - 0.6f).box(x1 - 0.6f, 0, z0 + 0.6f, x1, 0.5f, z1 - 0.6f));
        d.solid(false).mat(LAMP).box(x0 + 0.5f, 0.14f, z0 - 0.05f, x1 - 0.5f, 0.3f, z0 + 0.02f).box(x0 + 0.5f, 0.14f, z1 - 0.02f, x1 - 0.5f, 0.3f, z1 + 0.05f).box(x0 - 0.05f, 0.14f, z0 + 0.5f, x0 + 0.02f, 0.3f, z1 - 0.5f).box(x1 - 0.02f, 0.14f, z0 + 0.5f, x1 + 0.05f, 0.3f, z1 - 0.5f).solid(true);
    }
    /** An upright polygon in the plane x, y, from z0 to z1. */
    static void plate(Draw d, float z0, float z1, float... xy) { float[] q = xy.clone(); for (int i = 1; i < q.length; i += 2) q[i] = -q[i]; d.with(new Matrix4f().rotationX((float) (Math.PI / 2)), () -> d.prism(z0, z1, q)); }
    /** The same in the plane z, y, from x0 to x1. */
    static void side(Draw d, float x0, float x1, float... zy) { float[] q = new float[zy.length]; for (int i = 0; i < q.length; i += 2) { q[i] = -zy[i]; q[i + 1] = -zy[i + 1]; } d.turn((float) (Math.PI / 2), () -> d.with(new Matrix4f().rotationX((float) (Math.PI / 2)), () -> d.prism(x0, x1, q))); }

    /** A round tank with a walk on top. */
    static void tank(Draw d, float x, float z, float r, float h, Mat band) {
        d.at(x, 0, z, () -> {
            d.mat(CONCRETE).piece(Stage.GROUND, () -> d.lathe(32, 0, 0, r + 0.7f, 0, r + 0.7f, 0.8f, 0, 0.8f));
            for (int i = 0; i < 4; i++) { int k = i; d.mat(SHELL).piece(Stage.MACHINE, () -> d.sector((90 * k + 0.6f) * D, (90 * k + 89.4f) * D, r - 0.5f, r, 0.8f, h, 32)); }
            d.mat(FRAME).piece(Stage.FRAME, () -> d.ring(r - 0.6f, r + 0.12f, h * 0.36f, h * 0.36f + 0.5f, 32).ring(r - 0.6f, r + 0.12f, h * 0.72f, h * 0.72f + 0.5f, 32).ring(r - 0.8f, r + 0.15f, h - 0.1f, h + 0.3f, 32));
            d.mat(SHELL).piece(Stage.SHELL, () -> d.lathe(32, 0, h, r - 0.4f, h, r - 0.4f, h + 0.3f, 1.2f, h + 1.4f, 0, h + 1.4f)); d.mat(band).solid(false).ring(r - 0.1f, r + 0.07f, h * 0.36f + 0.55f, h * 0.36f + 0.75f, 32).solid(true);
            d.mat(FRAME).piece(Stage.LINES, () -> d.bar(r + 0.5f, 0, 0, r + 0.5f, h * 0.6f, 0, 0.3f, 8).bar(r + 0.5f, h * 0.6f, 0, r - 0.3f, h * 0.6f, 0, 0.3f, 8));
        });
    }
    static void transformer(Draw d, float x, float z) {
        d.at(x, 0, z, () -> { d.mat(FRAME).piece(Stage.MACHINE, () -> d.bevel(-1.8f, 0.5f, -2.3f, 1.8f, 4.6f, 2.3f, 0.2f)); d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(-2, 4.6f, -2.5f, 2, 5.1f, 2.5f, 0.15f));
            for (int i = 0; i < 7; i++) { float q = -2 + 0.66f * i; d.mat(SHELL).piece(Stage.MACHINE, () -> d.box(-2.4f, 1, q - 0.08f, -1.8f, 4.2f, q + 0.08f).box(1.8f, 1, q - 0.08f, 2.4f, 4.2f, q + 0.08f)); }
            for (int i = -1; i < 2; i++) { float q = i * 1.4f; d.mat(CONCRETE).piece(Stage.LINES, () -> { for (int r = 0; r < 4; r++) d.bar(0, 5.1f + 0.45f * r, q, 0, 5.45f + 0.45f * r, q, 0.36f, 0.27f, 10); }); d.mat(COPPER).stage(Stage.LINES).bar(0, 5.1f, q, 0, 7.4f, q, 0.12f, 8); } });
    }
    /** A wide duct with a grille for a fan at the height {@code y}; the fan itself is a joint. */
    static void duct(Draw d, float x, float y, float z, float r) { d.at(x, 0, z, () -> { d.mat(SHELL).piece(Stage.MACHINE, () -> d.lathe(24, r, y, r + 0.7f, y, r + 0.4f, y + 2.4f, r - 0.05f, y + 2.4f)); d.mat(FRAME).solid(false).ring(r - 0.15f, r + 0.5f, y + 2.3f, y + 2.6f, 24).box(-r, y + 0.5f, -0.12f, r, y + 0.75f, 0.12f).box(-0.12f, y + 0.5f, -r, 0.12f, y + 0.75f, r).solid(true); }); }
    static void fan(Draw d, float r) { d.mat(FRAME).bar(0, -0.4f, 0, 0, 0.4f, 0, r * 0.16f, 10).mat(SHELL); d.around(7, 0, q -> d.tilt(0.42f, 0, () -> d.box(r * 0.14f, -0.05f, -r * 0.13f, r * 0.96f, 0.05f, r * 0.13f))); }

    /** A tube along z, closed at both ends. */
    static void tube(Draw d, float y, float z0, float z1, float r0, float r1, int n) { d.bar(0, y, z0, 0, y, z1, r0, r1, n); }
    /** A turbine case along z, open to +x under glass: what turns in it is the thing to see. */
    static void casing(Draw d, float y, float z0, float z1, float r0, float r1) {
        d.piece(Stage.MACHINE, () -> d.with(new Matrix4f().translation(0, y, z0).rotateX((float) (Math.PI / 2)), () -> { float l = z1 - z0, t = 0.35f;
            d.mat(SHELL).turned(62 * D, 298 * D, 24, r0, 0, r0 + t, 0, r1 + t, l, r1, l);
            d.mat(FRAME).turned(55 * D, 305 * D, 24, 0.9f, 0, r0 + 0.6f, 0, r0 + 0.6f, 0.35f, 0.9f, 0.35f).turned(55 * D, 305 * D, 24, 0.9f, l - 0.35f, r1 + 0.6f, l - 0.35f, r1 + 0.6f, l, 0.9f, l);
            d.solid(false).mat(GLASS).turned(-62 * D, 62 * D, 24, r0 + 0.1f, 0.3f, r0 + 0.18f, 0.3f, r1 + 0.18f, l - 0.3f, r1 + 0.1f, l - 0.3f).solid(true); }));
    }
    /** Bladed wheels on a shaft along z, for a {@link #casing} with the same numbers. */
    static void blades(Draw d, float z0, float z1, float r0, float r1, int stages) {
        for (int i = 0; i < stages; i++) { float s = (i + 0.6f) / stages, z = z0 + (z1 - z0) * s, r = (r0 + (r1 - r0) * s) - 0.12f, w = Math.min(0.18f, (z1 - z0) / stages * 0.3f);
            d.mat(STEEL).bar(0, 0, z - w, 0, 0, z + w, r * 0.55f, 12); int n = d.detail > 1 ? 20 : d.detail > 0 ? 12 : 0;
            for (int k = 0; k < n; k++) { float q = (float) (2 * Math.PI * k / n), c = (float) Math.cos(q), v = (float) Math.sin(q), h = 0.1f * r;
                d.loft(null, new float[]{c * r * 0.5f - v * h, v * r * 0.5f + c * h, z - w, c * r * 0.5f - v * h * 0.6f, v * r * 0.5f + c * h * 0.6f, z - w, c * r * 0.5f + v * h, v * r * 0.5f - c * h, z + w, c * r * 0.5f + v * h * 0.6f, v * r * 0.5f - c * h * 0.6f, z + w},
                    new float[]{c * r - v * h, v * r + c * h, z - w, c * r - v * h * 0.6f, v * r + c * h * 0.6f, z - w, c * r + v * h, v * r - c * h, z + w, c * r + v * h * 0.6f, v * r - c * h * 0.6f, z + w}); } }
    }
    /** A plug for a cable of the main mod, and the block in front of it is where the cable goes. */
    static void port(Draw d, float x, float y, float z, float dx, float dz) { d.mat(COPPER).piece(Stage.LINES, () -> d.bevel(x - 0.5f, y - 0.5f, z - 0.5f, x + 0.5f, y + 0.5f, z + 0.5f, 0.1f)); d.mat(FRAME).solid(false).bevel(x - 0.62f + dx * 0.1f, y - 0.62f, z - 0.62f + dz * 0.1f, x + 0.62f - dx * 0.5f, y + 0.62f, z + 0.62f - dz * 0.5f, 0.05f).solid(true); }
    /** The post with the work core: here one opens the book of the building. */
    static void post(Draw d, float x, float y, float z) { d.mat(SHELL).stage(Stage.MACHINE).bevel(x - 0.6f, y, z - 0.6f, x + 0.6f, y + 0.5f, z + 0.6f, 0.1f); }
    /** A wall of silver plates between two points, with a frame post at each joint. {@code glass}: from this height up it is glass. */
    static void wall(Draw d, float x0, float z0, float x1, float z1, float y0, float y1, float glass, float bay) {
        float l = (float) Math.hypot(x1 - x0, z1 - z0); int n = Math.max(1, Math.round(l / bay)); float ux = (x1 - x0) / l, uz = (z1 - z0) / l; var place = new Matrix4f().translation(x0, 0, z0).rotateY((float) Math.atan2(-uz, ux));
        d.with(place, () -> { for (int i = 0; i <= n; i++) { float x = l * i / n; d.mat(FRAME).piece(Stage.FRAME, () -> d.bevel(x - 0.3f, y0, -0.45f, x + 0.3f, y1, 0.45f, 0.1f)); }
            for (int i = 0; i < n; i++) { float a = l * i / n + 0.3f, e = l * (i + 1) / n - 0.3f; if (glass > y0) d.mat(SHELL).piece(Stage.SHELL, () -> d.bevel(a, y0, -0.25f, e, Math.min(glass, y1), 0.25f, 0.06f)); if (glass < y1) d.mat(GLASS).piece(Stage.SHELL, () -> d.box(a, Math.max(glass, y0), -0.08f, e, y1, 0.08f)); } });
    }
}
