// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import static com.miophas.atlas.engine.geom.Kind.*;
import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.motion.Rig;
import com.miophas.atlas.engine.plant.*;
import java.util.List;

/** The drive array: the smallest machine that unfolds. Nine drives in a frame, a ring of copper around them. Closed it is a silver block with a socket; open it is a generator. Front: north. */
public final class Array extends Base {
    private static final int[] DEEP = {2, 4, 8};
    @Override public String id() { return "array"; }
    @Override public List<String> layouts() { return List.of("2", "4", "8"); }
    private static Rotor rotor(int l) { return new Rotor("rotor", 0, 4, 0, 2, DEEP[l], true); }
    @Override protected void unfold(int l, Rig r) { rotor(l).rig(r, 0.2); }
    @Override public Plant plant(int l) { return new SpinPlant(DEEP[l]); }
    @Override protected Drawing make(int l) {
        int n = DEEP[l]; var b = Drawing.builder();
        b.zone("core", p -> { p.stage(Stage.GROUND).box(BASE, -4, 0, -1, 4, 0, n + 1); p.stage(Stage.FRAME).walls3(FRAME, 0, 4, 3, 0, 0).walls3(FRAME, 0, 4, 3, n, n); p.stage(Stage.MACHINE); for (int z = 1; z < n; z++) p.walls3((z - 1) % 4 == 3 ? FRAME : COIL, 0, 4, 3, z, z); rotor(l).blocks(p);
            p.stage(Stage.SHELL).box(HULL, -2, 2, n, 2, 6, n).box(RADIATOR, -1, 3, n, 1, 5, n).box(HULL, 4, 1, 0, 4, 3, n).box(HULL, -4, 1, 0, -4, 3, n).set(CONTROL, 5, 4, 2, 0).set(CONTROL, 2, 4, 3, 0).set(POWER, 5, 4, 2, n).set(POWER, 4, -4, 2, n); if (n > 3) p.box(RADIATOR, 4, 2, 2, 4, 3, n - 2).box(RADIATOR, -4, 2, 2, -4, 3, n - 2); });
        rotor(l).parts(b, "core"); b.spot("core", "core", 4.5, 3.5, 0.5, 0, 0, -1).spot("port", "core", 4.5, 2.5, n + 0.5, 1, 0, 0).room(-4, 0, -2, 4, 8, n + 1); return b.build();
    }
    @Override protected void run(int l, View v, Pose p) { rotor(l).spin(p, v.angle[1]); p.glow(1, v.value[2]); }
}
