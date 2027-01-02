// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

/** The blocks around a place, as far as a picture needs them. */
@FunctionalInterface
public interface Grid {
    /** Nothing there; a full block of another mod or of the game; something that hides nothing. */
    int AIR = -1, OTHER = -2, THIN = -3;
    /** The module as {@code kind | form << 8}, or one of the numbers above. */
    int at(int x, int y, int z);
    static int of(Kind k, int form) { return k.ordinal() | form << 8; }
    static Kind kind(int v) { return v < 0 ? null : Kind.ALL[v & 255]; }
    static int form(int v) { return v >> 8; }
    /** Whether it hides the face behind it. */
    static boolean hides(int v) { return v == OTHER || v >= 0 && !Kind.ALL[v & 255].clear(); }
}
