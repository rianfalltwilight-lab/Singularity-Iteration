// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.draw;

import com.miophas.atlas.engine.geom.Quads;
import java.nio.ByteBuffer;
import org.joml.Matrix4f;

/**
 * Writes faces as the corners that a graphics card takes, without anything of the game: 32 bytes for a corner of a block (place, colour, picture, light,
 * direction) and 16 for one that only shines (place, colour). The brightness of a side is that of the game: above 1, north and south 0.8, east and west 0.6, below 0.5.
 */
public final class Mesh {
    public static final int BLOCK = 128, PLAIN = 64, FULL = 0xF000F0;
    /** Where the light of a place comes from, packed as the game packs it. */
    @FunctionalInterface public interface Light { int at(float x, float y, float z, float nx, float ny, float nz); }
    private Mesh() { }

    public static float shade(float x, float y, float z) { return x * x * 0.6f + z * z * 0.8f + y * y * (y > 0 ? 1f : 0.5f); }

    /**
     * One part.
     * @param sprite u0, v0, u1, v1 of every picture on the sheet @param light the light of each face, or null for full @param glow how bright each group shines, 0 to 1
     * @param eye the place of the viewer: faces that look away from it are left out; null: none are @return how many faces were written
     */
    public static int part(ByteBuffer out, Quads q, Matrix4f m, float[] sprite, int[] light, float[] glow, float[] eye) {
        int n = 0, p = out.position(); float a = m.m00(), b = m.m01(), c = m.m02(), d = m.m10(), e = m.m11(), f = m.m12(), g = m.m20(), h = m.m21(), i = m.m22(), x = m.m30(), y = m.m31(), z = m.m32(); float[] at = q.at, uv = q.uv, way = q.way;
        if (Math.abs(m.determinant3x3()) < 1e-9f) return 0;   // drawn in to nothing, like a flame that is out
        for (int k = 0; k < q.count; k++) {
            float wx = way[3 * k], wy = way[3 * k + 1], wz = way[3 * k + 2], nx = a * wx + d * wy + g * wz, ny = b * wx + e * wy + h * wz, nz = c * wx + f * wy + i * wz; int o = 12 * k; float vx = at[o], vy = at[o + 1], vz = at[o + 2], px = a * vx + d * vy + g * vz + x, py = b * vx + e * vy + h * vz + y, pz = c * vx + f * vy + i * vz + z;
            if (eye != null && nx * (eye[0] - px) + ny * (eye[1] - py) + nz * (eye[2] - pz) <= 0) continue; n++;
            int group = q.glow[k]; float shine = group > 0 ? Math.min(1, glow[group]) : 0, s = q.tone[k] * shade(nx, ny, nz); s += (q.tone[k] - s) * shine; int t = Math.min(255, Math.max(0, (int) (s * 255 + 0.5f))), colour = 0xFF000000 | t << 16 | t << 8 | t, lit = light == null ? FULL : light[k];
            if (shine > 0) { int l = lit & 0xFFFF, r = lit >>> 16; lit = l + (int) ((240 - l) * shine) | r + (int) ((240 - r) * shine) << 16; }
            int way4 = (int) (nx * 127) & 255 | ((int) (ny * 127) & 255) << 8 | ((int) (nz * 127) & 255) << 16, r = 4 * q.skin[k], w = 8 * k; float u0 = sprite[r], v0 = sprite[r + 1], us = sprite[r + 2] - u0, vs = sprite[r + 3] - v0;
            for (int j = 0; j < 4; j++, p += 32) { if (j > 0) { vx = at[o + 3 * j]; vy = at[o + 3 * j + 1]; vz = at[o + 3 * j + 2]; px = a * vx + d * vy + g * vz + x; py = b * vx + e * vy + h * vz + y; pz = c * vx + f * vy + i * vz + z; } out.putFloat(p, px).putFloat(p + 4, py).putFloat(p + 8, pz).putInt(p + 12, colour).putFloat(p + 16, u0 + us * uv[w + 2 * j]).putFloat(p + 20, v0 + vs * uv[w + 2 * j + 1]).putInt(p + 24, lit).putInt(p + 28, way4); }
        }
        out.position(p); return n;
    }
    /** The light of every face of a part where it stands now. */
    public static int[] light(Quads q, Matrix4f m, Light light) {
        var out = new int[q.count]; for (int k = 0; k < q.count; k++) { float wx = q.way[3 * k], wy = q.way[3 * k + 1], wz = q.way[3 * k + 2], nx = m.m00() * wx + m.m10() * wy + m.m20() * wz, ny = m.m01() * wx + m.m11() * wy + m.m21() * wz, nz = m.m02() * wx + m.m12() * wy + m.m22() * wz; int o = 12 * k; float x = (q.at[o] + q.at[o + 6]) / 2, y = (q.at[o + 1] + q.at[o + 7]) / 2, z = (q.at[o + 2] + q.at[o + 8]) / 2;
            out[k] = light.at(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), nx, ny, nz); }
        return out;
    }
    /** One corner that only shines. {@code abgr}: as the card reads it. */
    public static void plain(ByteBuffer out, int p, float x, float y, float z, int abgr) { out.putFloat(p, x).putFloat(p + 4, y).putFloat(p + 8, z).putInt(p + 12, abgr); }
    private static final int[][] CUBE = {{0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1}, {0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0}, {1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 1, 0}, {0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1, 1}, {0, 1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1}, {1, 1, 1, 1, 0, 1, 1, 0, 0, 1, 1, 0}};
    private static final float[] SIDE = {0.84f, 1, 0.90f, 0.90f, 0.95f, 0.95f};
    /** A shining block: only the sides that the viewer can see. */
    public static int cube(ByteBuffer out, float x, float y, float z, float edge, int rgb, float[] eye) { return box(out, x - edge / 2, y - edge / 2, z - edge / 2, x + edge / 2, y + edge / 2, z + edge / 2, rgb, 255, eye); }
    public static int box(ByteBuffer out, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int alpha, float[] eye) {
        int n = 0, p = out.position(); for (int f = 0; f < 6; f++) { if (eye != null && !(f == 0 ? eye[1] < y0 : f == 1 ? eye[1] > y1 : f == 2 ? eye[2] < z0 : f == 3 ? eye[2] > z1 : f == 4 ? eye[0] < x0 : eye[0] > x1)) continue; n++; int c = tint(rgb, SIDE[f], alpha); int[] k = CUBE[f]; for (int j = 0; j < 4; j++, p += 16) plain(out, p, k[3 * j] == 0 ? x0 : x1, k[3 * j + 1] == 0 ? y0 : y1, k[3 * j + 2] == 0 ? z0 : z1, c); }
        out.position(p); return n;
    }
    public static int tint(int rgb, float s, int alpha) { return alpha << 24 | (int) ((rgb & 255) * s) << 16 | (int) ((rgb >> 8 & 255) * s) << 8 | (int) ((rgb >> 16 & 255) * s); }
}
