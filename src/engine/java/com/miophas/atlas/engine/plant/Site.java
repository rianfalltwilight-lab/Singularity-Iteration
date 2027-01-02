// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

/** What a plant finds around it in one tick. The mod gives the real account, tanks and sky; the laboratory and the tests give their own. */
public interface Site {
    /** EU in the account now. */
    long stored();
    long capacity();
    /** Pays from the account; returns what was really paid. */
    long consume(long eu);
    /** Puts generated energy into the account; returns what found room. */
    long generate(long eu);
    /** EU that left through the ports in the last tick, and whether they would have taken more. */
    long delivered();
    boolean wantsMore();
    /** Whether this zone and all it needs stand and are loaded. */
    boolean zone(String id);
    /** Takes up to {@code amount} of a supply ("water", "fuel" ...) and returns what there was. */
    double take(String supply, double amount);
    /** Gives up to {@code amount} of a product and returns what found room. */
    double give(String product, double amount);
    /** Whether the machine stands unfolded and locked. Nothing may run before. */
    default boolean ready() { return true; }
    /** The way to the sun (x east, y up) and how much of its light arrives, 0 to 1. */
    default float[] sun() { return new float[]{0, 1, 0}; }
    default double daylight() { return 1; }
    /** The network of a freight station; null for everything else. */
    default Freight freight() { return null; }
    /** The lines of a switchyard; null for everything else. */
    default Feeders feeders() { return null; }
    /** EU a tick that rain and a river bring into a high basin. */
    default double inflow() { return 0; }
    /** Cubic metres a second that the country around brings into a basin in the hills. */
    default double stream() { return 0; }
    /** The dam above a power house; null or a number of 0: there is none. */
    default River river() { return null; }
    /** How fast the tide runs: the mean of the cube of it is 1, more than 0 is flood and less is ebb. */
    default double tide() { return 0; }
    /** Height of the waves, 0 to 1, and how much of the space for the wheels is really sea. */
    default double waves() { return 0; }
    default double sea() { return 1; }
    /** How hot the rock is under this place: 1 is plain ground, more with lava under it. */
    default double ground() { return 1; }
}
