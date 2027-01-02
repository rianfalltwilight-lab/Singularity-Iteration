// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.motion;

import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.works.Pose;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;

/**
 * How a closed block of modules turns into a machine. Every movement has a begin and an end on one time line, and the whole machine is
 * a function of one number: the second at which it stands. So it can be stopped, turned back, saved and sent to others at any moment
 * with that single number, and it always comes back to exactly the blocks it was.
 */
public final class Rig {
    private record Step(int joint, double from, double to, Way way, boolean turn, float amount, float x, float y, float z, float px, float py, float pz) { }
    private final Drawing drawing; private final List<Step> steps = new ArrayList<>(); private double length;
    public Rig(Drawing drawing) { this.drawing = drawing; }
    /** Movements of one part: each later one sits on the one before, as a hinge on a carriage. Lengths in sixteenths of a block. */
    public Rig slide(String joint, double from, double to, Way way, double x, double y, double z) { return add(new Step(drawing.joint(joint), from, to, way, false, 1 / 16f, (float) x, (float) y, (float) z, 0, 0, 0)); }
    /** Turns by {@code degrees} around an axis through a place of the part, in sixteenths of a block. */
    public Rig turn(String joint, double from, double to, Way way, double degrees, double x, double y, double z, double px, double py, double pz) { return add(new Step(drawing.joint(joint), from, to, way, true, (float) Math.toRadians(degrees), (float) x, (float) y, (float) z, (float) px / 16, (float) py / 16, (float) pz / 16)); }
    private Rig add(Step s) { if (s.to <= s.from || s.from < 0) throw new IllegalArgumentException("A movement needs time"); steps.add(s); length = Math.max(length, s.to); return this; }
    public double length() { return length; }
    public void pose(double second, Pose pose) {
        for (var s : steps) { double u = Math.clamp((second - s.from) / (s.to - s.from), 0, 1); if (u <= 0) continue; float a = (float) (u >= 1 ? 1 : s.way.of(u)) * s.amount; Matrix4f m = pose.more(s.joint);
            if (s.turn) m.translate(s.px, s.py, s.pz).rotate(a, s.x, s.y, s.z).translate(-s.px, -s.py, -s.pz); else m.translate(a * s.x, a * s.y, a * s.z); }
    }
}
