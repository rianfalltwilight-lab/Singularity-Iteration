// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.works;

import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.plant.Plant;
import java.util.List;

/**
 * One kind of building: a drawing in blocks, a model of what runs in it, and how its parts stand for the numbers of that model. The
 * mod, the laboratory and the tests all use exactly this.
 */
public interface Work {
    String id();
    /** The sizes or forms a player can choose from. */
    default List<String> layouts() { return List.of("standard"); }
    Drawing draw(int layout);
    Plant plant(int layout);
    /** Seconds from closed blocks to a machine that is ready. 0: nothing unfolds. */
    default double unfold(int layout) { return 0; }
    /** Sets every part for the numbers of the plant. */
    void pose(int layout, View view, Pose pose);

    /** What is known in one picture: how far it has unfolded in seconds, the channels, the angles of those that turn, the time and the sun. */
    final class View {
        public final float[] value; public final double[] angle; public double open, clock; public float[] sun = {0.35f, 0.8f, 0.48f}; public float daylight = 1;
        public View(int channels) { value = new float[channels]; angle = new double[channels]; }
    }
}
