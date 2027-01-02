// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.build;

/** The world as a building site sees it, in the coordinates of the sheet. The mod gives the real one, the tests a small one that they can damage. */
public interface Ground {
    enum Look {
        /** Air. */ FREE,
        /** Grass, snow, water: gives way without asking. */ SOFT,
        /** Natural ground and trees: gives way only when the player has allowed it. */ EARTH,
        /** Just what the sheet wants. */ RIGHT,
        /** Our own block in another form. */ OURS,
        /** A block that somebody has put there and that does as well: it stays, and nobody is asked to pay for it. */ KEEP,
        /** Something that somebody has built. It is never touched. */ FOREIGN,
        /** Not loaded. */ AWAY,
        /** The owner of the site may not build here. */ DENIED
    }
    Look look(int x, int y, int z, int what);
    /** Puts the block there. False when the world did not take it. */
    boolean place(int x, int y, int z, int what);
    /** Takes ground away, or our own block; what it gives goes to the store. */
    boolean clear(int x, int y, int z);
    /** Takes away a module that the site never paid for; the block itself goes to the store. False when there is no room for it. */
    default boolean salvage(int x, int y, int z) { return clear(x, y, z); }
    /** Pays for the work; true when all of it was there. */
    boolean pay(long eu);
    /** Goods from and to the store of the site, all or nothing. */
    boolean take(String good, int count);
    boolean give(String good, int count);
}
