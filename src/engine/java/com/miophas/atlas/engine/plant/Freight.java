// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

/** What a freight station knows of its network. Goods change their place only in {@link #launched} and {@link #landed}, each in one step. */
public interface Freight {
    /** EU for the load that waits for this station; 0: there is none. */
    double price();
    /** The capsule has left: what it carries is no longer here. */
    void launched();
    /** Whether a capsule is above this station, and there is room for what it brings. */
    boolean arriving();
    /** The capsule stands in the hall. Returns the EU that its brakes have given back. */
    double landed();
    /** Whether the sky over the tower is free. */
    boolean sky();
}
