// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.motion.Rig;

/** Keeps the drawing and the time line of each layout: they are made once, and any thread may ask for them. */
abstract class Base implements Work {
    private final Drawing[] drawings = new Drawing[16]; private final Rig[] rigs = new Rig[16];
    protected abstract Drawing make(int layout);
    /** What unfolds, and when. */
    protected void unfold(int layout, Rig rig) { }
    @Override public final synchronized Drawing draw(int layout) { if (drawings[layout] == null) drawings[layout] = make(layout); return drawings[layout]; }
    protected final synchronized Rig rig(int layout) { if (rigs[layout] == null) { var r = new Rig(draw(layout)); unfold(layout, r); rigs[layout] = r; } return rigs[layout]; }
    @Override public final double unfold(int layout) { return rig(layout).length(); }
    /** The running machine on top of what has unfolded. */
    protected abstract void run(int layout, View v, Pose p);
    @Override public final void pose(int layout, View v, Pose p) { p.reset(); rig(layout).pose(v.open, p); run(layout, v, p); }
}
