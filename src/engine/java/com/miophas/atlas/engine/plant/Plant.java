// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plant;

import java.util.List;
import java.util.Map;

/** The running part of a work: a small model of the machine, one step for each tick. It knows nothing of the game. */
public interface Plant {
    /** One tick. */
    void step(Site site);
    /** What the player asked for: run or stand still. */
    void order(boolean run);
    boolean ordered();
    /** Stops at once and safely. */
    default void trip() { order(false); }
    /** Whether the machine must stand unfolded: from the order to start until the last wheel stands still. */
    default boolean opens() { return ordered() || !phase().equals("rest"); }
    /** The numbers that others see, always in the same order. */
    List<Channel> channels();
    /** Writes the numbers of {@link #channels}. */
    void read(float[] out);
    /** The state to save, as plain numbers by name, and back. Unknown names are ignored, missing ones keep their start value. */
    void save(Map<String, Double> out);
    void load(Map<String, Double> in);
    /** Whether energy may pass through this port of the building now. */
    default boolean gate(int port) { return true; }
    /** Whether its ports, that else give, have to bring energy in now. */
    default boolean hungry() { return false; }
    /** EU made in the last tick. */
    default double output() { return 0; }
    /** One word for what it does now, a key of the language file. */
    String phase();
    /** What holds it back, a key of the language file, or an empty text. */
    default String holdup() { return ""; }
}
