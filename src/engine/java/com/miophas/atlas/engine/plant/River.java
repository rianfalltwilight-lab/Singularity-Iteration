// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

/** The dam high above a power house, as the power house sees it. One block of water is one cubic metre. */
public interface River {
    /** Which dam it is, 0: none. Another number means another tunnel. */
    long id();
    /** Blocks from the wheels up to the water. */
    double height();
    /** Blocks of rock between the two: how long the tunnel gets. */
    double way();
    /** Takes up to so much water out of the basin; returns what came. */
    double draw(double water);
}
