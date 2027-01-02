// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.Arrays;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Flat faces, as the game draws them: four corners each, a picture, and a mark for those that shine by themselves. */
public final class Quads {
    /** For each face: 12 numbers for the corners, 8 for the picture (0 to 1), 3 for the way it looks. */
    public float[] at = new float[1200], uv = new float[800], way = new float[300]; public short[] skin = new short[100]; public byte[] glow = new byte[100]; public int count;

    /** The corners of each face of the unit cube, as seen from outside: upper left, lower left, lower right, upper right. */
    private static final int[][][] CORNER = {{{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}}, {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}}, {{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}}, {{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}}, {{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}}, {{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}}};

    /** One face of the box {@code b} (in blocks, inside the unit cell at {@code ox oy oz}). The picture lies as the game puts it on a cube. */
    void face(float[] b, int face, float ox, float oy, float oz, String skin, boolean glows, Matrix4f turn) {
        if (count == this.skin.length) { int n = count * 2; at = Arrays.copyOf(at, n * 12); uv = Arrays.copyOf(uv, n * 8); way = Arrays.copyOf(way, n * 3); this.skin = Arrays.copyOf(this.skin, n); glow = Arrays.copyOf(glow, n); }
        boolean lies = skin.endsWith("/"); var v = new Vector3f(); int q = count++;
        for (int i = 0; i < 4; i++) { int[] c = CORNER[face][i]; float x = c[0] == 0 ? b[0] : b[3], y = c[1] == 0 ? b[1] : b[4], z = c[2] == 0 ? b[2] : b[5];
            float u = switch (face) { case 0, 1, 3 -> x; case 2 -> 1 - x; case 4 -> z; default -> 1 - z; }, w = switch (face) { case 0 -> 1 - z; case 1 -> z; default -> 1 - y; };
            uv[8 * q + 2 * i] = lies ? w : u; uv[8 * q + 2 * i + 1] = lies ? 1 - u : w; v.set(x + ox, y + oy, z + oz); if (turn != null) turn.transformPosition(v); at[12 * q + 3 * i] = v.x; at[12 * q + 3 * i + 1] = v.y; at[12 * q + 3 * i + 2] = v.z; }
        v.set(Kind.WAY[face][0], Kind.WAY[face][1], Kind.WAY[face][2]); if (turn != null) turn.transformDirection(v).normalize(); way[3 * q] = v.x; way[3 * q + 1] = v.y; way[3 * q + 2] = v.z; this.skin[q] = (short) Skins.of(lies ? skin.substring(0, skin.length() - 1) : skin); glow[q] = (byte) (glows ? 1 : 0);
    }
}
