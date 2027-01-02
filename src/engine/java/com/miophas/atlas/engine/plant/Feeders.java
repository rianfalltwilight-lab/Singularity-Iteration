// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

/** The lines of a switchyard as its plant sees them: what the player has set for each, and what went through it. */
public interface Feeders {
    /** Whether the account gives to this line; if not, it is filled from it. */
    boolean gives(int i);
    /** 0: served first and left out last. 2: left out first. */
    int rank(int i);
    /** Whether the player wants this line. */
    boolean wanted(int i);
    /** Whether the cable of this line would burn at the voltage that is set. */
    boolean blocked(int i);
    /** EU that went through in the last tick, either way. */
    double moved(int i);
    /** EU that may leave: what lies above the reserve. */
    double free();
}
