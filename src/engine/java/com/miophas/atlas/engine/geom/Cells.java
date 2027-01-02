// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/**
 * The blocks of a zone, found from the shapes that were drawn. Each block is cut into eight small cubes of half a block; a small
 * cube is there when its middle lies in a shape. So a round wall, a ramp and a floor of half a block all stop a player where he
 * sees them, and one kind of block with 255 forms is enough for every building.
 */
public final class Cells {
    /** Block positions, the order in which they are placed. */
    public final int[] x, y, z;
    /** Bit 0: low x, y, z; bit 1: high x; bit 2: high y; bit 4: high z. */
    public final byte[] mask;
    /** The material that fills most of the block, as {@link Mat#ordinal}. */
    public final byte[] mat;
    /** The triangle index up to which the zone is seen when this block is placed. */
    public final int[] shows;

    private Cells(int n) { x = new int[n]; y = new int[n]; z = new int[n]; mask = new byte[n]; mat = new byte[n]; shows = new int[n]; }
    public int size() { return x.length; }
    public int octants() { int n = 0; for (byte b : mask) n += Integer.bitCount(b & 255); return n; }

    static long key(int x, int y, int z) { return ((long) (x + 32768) << 32) | ((long) (y + 32768) << 16) | (z + 32768); }

    /** Pieces in building order; {@code taken} holds the blocks of other zones, which stay theirs. */
    static Cells of(List<Draw.Piece> pieces, int[] ends, Map<Long, Integer> taken, int zone) {
        var at = new HashMap<Long, int[]>(); // mask, mat, order of first piece
        var v = new Vector3f();
        for (int p = 0; p < pieces.size(); p++) {
            var piece = pieces.get(p);
            for (int s = 0; s < piece.volumes.size(); s++) {
                var volume = piece.volumes.get(s); int mat = piece.stuff.get(s).ordinal(); float[] b = volume.box;
                int x0 = (int) Math.floor(b[0] * 2), y0 = (int) Math.floor(b[1] * 2), z0 = (int) Math.floor(b[2] * 2), x1 = (int) Math.ceil(b[3] * 2), y1 = (int) Math.ceil(b[4] * 2), z1 = (int) Math.ceil(b[5] * 2);
                for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) for (int x = x0; x < x1; x++) {
                    if (!volume.contains(v.set(x * 0.5f + 0.25f, y * 0.5f + 0.25f, z * 0.5f + 0.25f))) continue;
                    long k = key(x >> 1, y >> 1, z >> 1);
                    Integer owner = taken.putIfAbsent(k, zone);
                    if (owner != null && owner != zone) continue;
                    var cell = at.get(k);
                    if (cell == null) at.put(k, cell = new int[]{0, mat, p});
                    int bit = 1 << ((x & 1) | (y & 1) << 1 | (z & 1) << 2);
                    if ((cell[0] & bit) == 0) { cell[0] |= bit; if (piece.stuff.get(s) == Mat.LAMP) cell[1] = mat; }
                }
            }
        }
        Long[] keys = at.keySet().toArray(Long[]::new);
        Arrays.sort(keys, (i, j) -> { int[] a = at.get(i), b = at.get(j); return a[2] != b[2] ? Integer.compare(a[2], b[2]) : Integer.compare((int) (i >> 16 & 65535), (int) (j >> 16 & 65535)) != 0 ? Integer.compare((int) (i >> 16 & 65535), (int) (j >> 16 & 65535)) : Long.compare(i, j); });
        var out = new Cells(keys.length);
        for (int i = 0; i < keys.length; i++) {
            long k = keys[i]; int[] c = at.get(k);
            out.x[i] = (int) (k >>> 32) - 32768; out.y[i] = (int) (k >> 16 & 65535) - 32768; out.z[i] = (int) (k & 65535) - 32768;
            out.mask[i] = (byte) c[0]; out.mat[i] = (byte) c[1]; out.shows[i] = ends[c[2]];
        }
        return out;
    }
}
