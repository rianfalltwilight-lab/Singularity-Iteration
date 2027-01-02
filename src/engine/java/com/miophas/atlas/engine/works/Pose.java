// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import com.miophas.atlas.engine.geom.Drawing;
import org.joml.Matrix4f;

/** Where each moving part of a drawing stands. {@link #local} is set for each picture, {@link #solve} works out the places in the building. */
public final class Pose {
    private final Drawing drawing; private final Matrix4f[] local, place; private final float[] glow = new float[8];
    public Pose(Drawing drawing) { this.drawing = drawing; int n = drawing.joints.size(); local = new Matrix4f[n]; place = new Matrix4f[n]; for (int i = 0; i < n; i++) { local[i] = new Matrix4f(); place[i] = new Matrix4f(); } }
    public Drawing drawing() { return drawing; }
    /** The part's own movement, set to none. */
    public Matrix4f local(int joint) { return local[joint].identity(); }
    public void reset() { for (var m : local) m.identity(); java.util.Arrays.fill(glow, 0); }
    public Matrix4f local(String joint) { return local(drawing.joint(joint)); }
    /** The movement as it is, to add something to it. */
    public Matrix4f more(String joint) { return local[drawing.joint(joint)]; }
    public Matrix4f more(int joint) { return local[joint]; }
    public Matrix4f place(int joint) { return place[joint]; }
    /** How bright the faces of a group shine (see Cubes.glow). Group 1 is the lamps. */
    public void glow(int group, double v) { glow[group] = (float) v; }
    public float glow(int group) { return glow[group]; }
    /** Parents come before their children in every drawing. */
    public void solve() { for (var j : drawing.joints) { var p = place[j.index()]; if (j.parent() < 0) p.set(j.rest()); else place[j.parent()].mul(j.rest(), p); p.mul(local[j.index()]); } }
}
