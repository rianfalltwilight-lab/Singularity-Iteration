// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;

/** What several buildings have in common, drawn in modules. */
final class Kit {
    private Kit() { }
    /** A square machine casing around an axis along z: hoops of frame every fourth block and glass between them, the lower half in hull. */
    static void casing(Pen p, int cx, int cy, int z0, int z1, java.util.function.IntFunction<Kind> ring) { for (int z = z0; z <= z1; z++) { var k = ring.apply(z); p.stage(k == FRAME ? Stage.FRAME : Stage.SHELL); if (k != WINDOW) p.walls3(k, cx, cy, 3, z, z); else { p.walls3(HULL, cx, cy, 3, z, z); p.set(LAMP, cx, cy - 3, z).box(WINDOW, cx - 2, cy + 3, z, cx + 2, cy + 3, z).box(WINDOW, cx - 3, cy - 1, z, cx - 3, cy + 2, z).box(WINDOW, cx + 3, cy - 1, z, cx + 3, cy + 2, z); } } }
    /** A shaft in the open between two machines: drives one by one, that turn as they are. Along z. */
    static void axle(Pen p, int x, int y, int z0, int z1) { p.stage(Stage.MACHINE).box(DRIVE, 2, x, y, z0, x, y, z1); }
    static void axle(Drawing.Builder b, String zone, String id, int x, int y, int z0, int z1) { var g = b.sofar(); var skin = new Skin(g); b.opens(x, y, z0, x, y, z1).joint(id, null, zone, new org.joml.Matrix4f().translation(x + 0.5f, y + 0.5f, 0), c -> { c.skin("steel_dark"); for (int z = z0; z <= z1; z++) c.carve(skin, g, x, y, z, x + 0.5, y + 0.5, 0); }); }
    /** A house: posts and roof beams in frame, walls of hull. Both ends included; the floor is not drawn. */
    static void house(Pen p, int x0, int y0, int z0, int x1, int y1, int z1, int bay) {
        p.stage(Stage.SHELL).walls(HULL, x0, y0, z0, x1, y1, z1).box(HULL, x0, y1, z0, x1, y1, z1).stage(Stage.FRAME); int n = Math.max(1, Math.round((z1 - z0) / (float) bay)); for (int i = 0; i <= n; i++) { int z = z0 + (z1 - z0) * i / n; p.box(FRAME, x0, y0, z, x0, y1, z).box(FRAME, x1, y0, z, x1, y1, z).box(FRAME, x0, y1, z, x1, y1, z); } p.box(FRAME, x0, y1, z0, x0, y1, z1).box(FRAME, x1, y1, z0, x1, y1, z1);
    }
    /** A square chimney with graphite edges that gets narrower in one step. */
    static void stack(Pen p, int cx, int cz, int y0, int y1) { int m = y0 + (y1 - y0) * 3 / 5; p.stage(Stage.SHELL).walls(HULL, cx - 2, y0, cz - 2, cx + 2, m, cz + 2).walls(HULL, cx - 1, m + 1, cz - 1, cx + 1, y1, cz + 1).stage(Stage.FRAME).posts(FRAME, cx - 2, y0, cz - 2, cx + 2, m, cz + 2).walls(FRAME, cx - 2, m, cz - 2, cx + 2, m, cz + 2).walls(FRAME, cx - 1, y1, cz - 1, cx + 1, y1, cz + 1).stage(Stage.FITTINGS).walls(LAMP, cx - 1, y1 - 2, cz - 1, cx + 1, y1 - 2, cz + 1); }
}
