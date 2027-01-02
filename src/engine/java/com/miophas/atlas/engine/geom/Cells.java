// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

/** The blocks of a zone in the order in which they are placed. */
public final class Cells {
    public final int[] x, y, z; public final byte[] kind, form;
    Cells(int n) { x = new int[n]; y = new int[n]; z = new int[n]; kind = new byte[n]; form = new byte[n]; }
    public int size() { return x.length; }
    public Kind kind(int i) { return Kind.ALL[kind[i]]; }
    public static long key(int x, int y, int z) { return (long) (x + 32768) << 32 | (long) (y + 32768) << 16 | z + 32768; }
}
