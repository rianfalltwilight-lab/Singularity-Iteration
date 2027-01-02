// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import com.miophas.atlas.engine.build.Good;

/**
 * The modules of ATLAS. Each one is a whole cube that a player can hold, place by hand and read at a glance; there are no odd
 * parts. What they look like together is worked out from their neighbours ({@link Skin}), so these few are enough for everything.
 */
public enum Kind {
    /** Silver hull: closes a building. A run one block wide reads as a duct, a wall as large plates. */ HULL(0, 0, Turn.NONE, Good.PANEL, 1),
    /** Graphite frame: carries. A row is a beam, a stack a column, a crossing a node. */ FRAME(6, 4, Turn.RUN, Good.BEAM, 1),
    /** Foundation: tread plate above, concrete at the sides. */ BASE(0, 0, Turn.NONE, Good.CONCRETE, 1),
    /** Dark glass. Several make one pane. */ WINDOW(4, 4, Turn.NONE, Good.PANE, 1),
    /** Lamp. Several make one strip. */ LAMP(3, 2, Turn.NONE, Good.PANE, 1),
    /** Drive: gears and a shaft. Two by two or three by three make one machine, and a stack of these unfolds into a rotor. */ DRIVE(3, 3, Turn.SIDE, Good.BEAM, 2),
    /** Copper winding. It follows the row, and turns with it. */ COIL(4, 3, Turn.RUN, Good.WIRE, 1),
    /** Fins that give heat away or take it up. */ RADIATOR(3, 5, Turn.RUN, Good.BEAM, 1),
    /** Gold on tungsten with cells behind: takes up what shines on it. */ CAPTURE(3, 2, Turn.NONE, Good.PANEL, 2),
    /** The mouth of a coherent emitter. Three by three make one large one. */ EMITTER(4, 4, Turn.SIDE, Good.WIRE, 2),
    /** A folded mirror in its box. */ MIRROR(2, 1, Turn.SIDE, Good.PANE, 2),
    /** Dense tungsten: weight, and nothing else. */ MASS(3, 1, Turn.NONE, Good.CONCRETE, 2),
    /** The control of a building. */ CONTROL(4, 3, Turn.SIDE, Good.WIRE, 2),
    /** Energy in and out. */ POWER(4, 3, Turn.SIDE, Good.WIRE, 2),
    /** Goods and fluids in and out. */ PORT(4, 3, Turn.SIDE, Good.BEAM, 2),
    /** The free-piston generator: a machine of its own in one block. */ PISTON(3, 12, Turn.SIDE, Good.BEAM, 2);

    /** What the form number means: nothing; the way a row runs (0 by itself, 1 x, 2 y, 3 z: set by hand); the side that it looks to. */
    public enum Turn { NONE, RUN, SIDE }
    public static final Kind[] ALL = values();
    /** In 1/32 of a block: how wide the rim is at an open edge, and how deep the field lies behind it. */
    public final int rim, deep; public final Turn turn;
    /** What a builder makes it from, and how many times as much of it as for a plain block. */
    public final Good good; public final int worth;
    Kind(int rim, int deep, Turn turn, Good good, int worth) { this.rim = rim; this.deep = deep; this.turn = turn; this.good = good; this.worth = worth; }
    /** In eighths of a block. */
    public int amount() { return 8 * worth; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public boolean clear() { return this == WINDOW; }
    public int light() { return this == LAMP ? 15 : 0; }
    /** Those that close a wall together with the hull: only their front is different. */
    public boolean hull() { return this == HULL || this == CONTROL || this == POWER || this == PORT || this == PISTON; }

    // the faces of the game: down, up, north, south, west, east. As seen from outside: out, to the right, down
    public static final int[][] OUT = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}}, RIGHT = {{1, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 0, -1}}, DOWN = {{0, 0, -1}, {0, 0, 1}, {0, -1, 0}, {0, -1, 0}, {0, -1, 0}, {0, -1, 0}};
    private static final int[] QUARTER = {0, 1, 5, 4, 2, 3};
    /** A face after quarter turns from north to east. */
    public static int turned(int face, int quarters) { for (int i = 0; i < (quarters & 3); i++) face = QUARTER[face]; return face; }
    /** The form after quarter turns. */
    public int turnedForm(int form, int quarters) { return turn == Turn.SIDE ? turned(form, quarters) : turn == Turn.RUN && (quarters & 1) == 1 && (form & 1) == 1 ? 4 - form : form; }
}
