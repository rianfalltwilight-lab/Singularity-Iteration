// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

/** The blocks of a zone in the order in which they are placed. */
public final class Cells {
    public final int[] x, y, z; public final byte[] kind, form;
    Cells(int n) { x = new int[n]; y = new int[n]; z = new int[n]; kind = new byte[n]; form = new byte[n]; }
    public int size() { return x.length; }
    public Kind kind(int i) { return Kind.ALL[kind[i]]; }
    /** A view of these blocks for {@link Skin}; only the first {@code n} are there. */
    public static Grid grid(java.util.List<Cells> zones, java.util.function.IntUnaryOperator n) { var at = new LongMap(); for (int q = 0; q < zones.size(); q++) { var c = zones.get(q); int m = Math.min(c.size(), n.applyAsInt(q)); for (int i = 0; i < m; i++) at.put(LongMap.key(c.x[i], c.y[i], c.z[i]), c.kind[i] | c.form[i] << 8); } return (x, y, z) -> { int v = at.get(LongMap.key(x, y, z)); return v == LongMap.NONE ? Grid.AIR : v; }; }
}
