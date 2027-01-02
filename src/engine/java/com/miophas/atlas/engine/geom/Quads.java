// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.Arrays;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Flat faces as the game draws them: four corners, a picture of 32 by 32, a tone, and a mark for those that shine by themselves. */
public final class Quads {
    /** For each face: 12 numbers for the corners, 8 for the picture (0 to 1), 3 for the way it looks. */
    public float[] at = new float[768], uv = new float[512], way = new float[192], tone = new float[64]; public short[] skin = new short[64]; public byte[] glow = new byte[64]; public int count;
    /** For the side of a step: one more than the number of the face that the step is cut into. Light falls in from there. */
    public byte[] side = new byte[64];
    private final Vector3f v = new Vector3f(); private int ox, oy, oz;
    /** Corners are measured from here: far from the middle of a world a small step would be lost in the rounding. */
    public void origin(int x, int y, int z) { ox = x; oy = y; oz = z; }

    private void room() { if (count < skin.length) return; int n = count * 2; at = Arrays.copyOf(at, n * 12); uv = Arrays.copyOf(uv, n * 8); way = Arrays.copyOf(way, n * 3); tone = Arrays.copyOf(tone, n); skin = Arrays.copyOf(skin, n); glow = Arrays.copyOf(glow, n); side = Arrays.copyOf(side, n); }

    /**
     * A piece of a face. The face of the unit cell {@code x y z} is measured in 1/32, as seen from outside: {@code u} to the right, {@code v}
     * down, {@code deep} inwards. The picture lies where the piece lies, turned by quarters.
     */
    public void face(float x, float y, float z, int face, float u0, float v0, float u1, float v1, float deep, int skin, int turn, float tone, int glow, Matrix4f m) {
        if (u1 - u0 < 1e-4f || v1 - v0 < 1e-4f) return; x -= ox; y -= oy; z -= oz; room(); int q = count++; int[] o = Kind.OUT[face], r = Kind.RIGHT[face], d = Kind.DOWN[face];
        for (int i = 0; i < 4; i++) { float u = (i < 2 ? u0 : u1) / 32, w = (i == 0 || i == 3 ? v0 : v1) / 32; corner(q, i, x + 0.5f + o[0] * (0.5f - deep / 32) + r[0] * (u - 0.5f) + d[0] * (w - 0.5f), y + 0.5f + o[1] * (0.5f - deep / 32) + r[1] * (u - 0.5f) + d[1] * (w - 0.5f), z + 0.5f + o[2] * (0.5f - deep / 32) + r[2] * (u - 0.5f) + d[2] * (w - 0.5f), m); picture(q, i, u, w, turn); }
        finish(q, o[0], o[1], o[2], skin, tone, glow, m);
    }
    /** The side of a step between depth 0 and {@code deep} on a face: along {@code v} at {@code u} when {@code upright}, otherwise along {@code u} at {@code v}; it looks to the right or down when {@code plus}. */
    public void step(float x, float y, float z, int face, boolean upright, float at, float from, float to, float deep, boolean plus, int skin, float tone, Matrix4f m) {
        if (to - from < 1e-4f) return; x -= ox; y -= oy; z -= oz; room(); int q = count++; int[] o = Kind.OUT[face], r = Kind.RIGHT[face], d = Kind.DOWN[face], w = upright ? r : d; int s = plus ? 1 : -1;
        for (int i = 0; i < 4; i++) { boolean in = i == 1 || i == 2, far = upright == plus ? i < 2 : i >= 2; float a = (far ? to : from) / 32, u = upright ? at / 32 : a, v = upright ? a : at / 32, e = in ? deep / 32 : 0;
            corner(q, i, x + 0.5f + o[0] * (0.5f - e) + r[0] * (u - 0.5f) + d[0] * (v - 0.5f), y + 0.5f + o[1] * (0.5f - e) + r[1] * (u - 0.5f) + d[1] * (v - 0.5f), z + 0.5f + o[2] * (0.5f - e) + r[2] * (u - 0.5f) + d[2] * (v - 0.5f), m); picture(q, i, a, in ? e : 0, 0); }
        finish(q, w[0] * s, w[1] * s, w[2] * s, skin, tone, 0, m); side[q] = (byte) (face + 1);
    }
    private void corner(int q, int i, float x, float y, float z, Matrix4f m) { v.set(x, y, z); if (m != null) m.transformPosition(v); at[12 * q + 3 * i] = v.x; at[12 * q + 3 * i + 1] = v.y; at[12 * q + 3 * i + 2] = v.z; }
    private void picture(int q, int i, float u, float w, int turn) { for (int k = 0; k < turn; k++) { float t = u; u = w; w = 1 - t; } uv[8 * q + 2 * i] = u; uv[8 * q + 2 * i + 1] = w; }
    private void finish(int q, float nx, float ny, float nz, int skin, float tone, int glow, Matrix4f m) { v.set(nx, ny, nz); if (m != null) m.transformDirection(v).normalize(); way[3 * q] = v.x; way[3 * q + 1] = v.y; way[3 * q + 2] = v.z; this.skin[q] = (short) skin; this.tone[q] = tone; this.glow[q] = (byte) glow; side[q] = 0; }
    /** Keeps only what lies inside a box. For faces along the axes that have not been moved yet. */
    public void clip(float[] lo, float[] hi) {
        int n = 0; for (int q = 0; q < count; q++) { int p = 12 * q; float u0 = 0, u1 = 1, v0 = 0, v1 = 1; boolean in = true;
            for (int k = 0; k < 3; k++) { float a = at[p + k], e = at[p + 9 + k] - a, f = at[p + 3 + k] - a; if (Math.abs(e) > 1e-6f) { float s = (lo[k] - a) / e, t = (hi[k] - a) / e; u0 = Math.max(u0, Math.min(s, t)); u1 = Math.min(u1, Math.max(s, t)); } else if (Math.abs(f) > 1e-6f) { float s = (lo[k] - a) / f, t = (hi[k] - a) / f; v0 = Math.max(v0, Math.min(s, t)); v1 = Math.min(v1, Math.max(s, t)); } else if (a < lo[k] - 0.003f || a > hi[k] + 0.003f) in = false; }
            if (!in || u1 - u0 < 1e-5f || v1 - v0 < 1e-5f) continue; float[] c = new float[12], t = new float[8]; for (int i = 0; i < 4; i++) { float u = i < 2 ? u0 : u1, w = i == 0 || i == 3 ? v0 : v1; for (int k = 0; k < 3; k++) c[3 * i + k] = at[p + k] + (at[p + 9 + k] - at[p + k]) * u + (at[p + 3 + k] - at[p + k]) * w; for (int k = 0; k < 2; k++) t[2 * i + k] = uv[8 * q + k] + (uv[8 * q + 6 + k] - uv[8 * q + k]) * u + (uv[8 * q + 2 + k] - uv[8 * q + k]) * w; }
            System.arraycopy(c, 0, at, 12 * n, 12); System.arraycopy(t, 0, uv, 8 * n, 8); System.arraycopy(way, 3 * q, way, 3 * n, 3); skin[n] = skin[q]; tone[n] = tone[q]; glow[n] = glow[q]; side[n] = side[q]; n++; } count = n;
    }
    public void move(Matrix4f m) { for (int q = 0; q < count; q++) { for (int i = 0; i < 4; i++) corner(q, i, at[12 * q + 3 * i], at[12 * q + 3 * i + 1], at[12 * q + 3 * i + 2], m); v.set(way[3 * q], way[3 * q + 1], way[3 * q + 2]); m.transformDirection(v).normalize(); way[3 * q] = v.x; way[3 * q + 1] = v.y; way[3 * q + 2] = v.z; } }
    public void add(Quads o) { for (int i = 0; i < o.count; i++) { room(); int q = count++; System.arraycopy(o.at, 12 * i, at, 12 * q, 12); System.arraycopy(o.uv, 8 * i, uv, 8 * q, 8); System.arraycopy(o.way, 3 * i, way, 3 * q, 3); skin[q] = o.skin[i]; tone[q] = o.tone[i]; glow[q] = o.glow[i]; side[q] = o.side[i]; } }
    public void clear() { count = 0; }
}
