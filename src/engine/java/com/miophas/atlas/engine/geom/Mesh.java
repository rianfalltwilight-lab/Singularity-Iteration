// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.Arrays;

/** Triangles with position, normal, surface coordinates in blocks, material and ambient light. Grows; not thread safe. */
public final class Mesh {
    public float[] pos = new float[3 * 256], nor = new float[3 * 256], uv = new float[2 * 256];
    public byte[] mat = new byte[256], light = new byte[256];
    /** How much of a light in the middle of the building (the star) arrives, after what stands in between. */
    public byte[] lamp = new byte[256];
    /** How much light the lamps of the building throw here. */
    public byte[] warm = new byte[256];
    public int[] index = new int[3 * 256];
    public int vertices, indices;

    public int vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v, int material) {
        if (vertices == mat.length) {
            int n = vertices * 2;
            pos = Arrays.copyOf(pos, 3 * n); nor = Arrays.copyOf(nor, 3 * n); uv = Arrays.copyOf(uv, 2 * n); mat = Arrays.copyOf(mat, n); light = Arrays.copyOf(light, n); lamp = Arrays.copyOf(lamp, n); warm = Arrays.copyOf(warm, n);
        }
        int i = vertices++;
        pos[3 * i] = x; pos[3 * i + 1] = y; pos[3 * i + 2] = z;
        nor[3 * i] = nx; nor[3 * i + 1] = ny; nor[3 * i + 2] = nz;
        uv[2 * i] = u; uv[2 * i + 1] = v; mat[i] = (byte) material; light[i] = lamp[i] = (byte) 255;
        return i;
    }

    public void triangle(int a, int b, int c) {
        if (indices + 3 > index.length) index = Arrays.copyOf(index, index.length * 2);
        index[indices++] = a; index[indices++] = b; index[indices++] = c;
    }

    /** Adds {@code count} indices of {@code from} beginning at {@code first}, with the vertices they use. The vertices of a piece lie together. */
    void append(Mesh from, int first, int count) {
        if (count == 0) return;
        int low = Integer.MAX_VALUE, high = -1;
        for (int i = first; i < first + count; i++) { low = Math.min(low, from.index[i]); high = Math.max(high, from.index[i]); }
        int base = vertices - low;
        for (int i = low; i <= high; i++) {
            int k = vertex(from.pos[3 * i], from.pos[3 * i + 1], from.pos[3 * i + 2], from.nor[3 * i], from.nor[3 * i + 1], from.nor[3 * i + 2], from.uv[2 * i], from.uv[2 * i + 1], from.mat[i]);
            light[k] = from.light[i]; lamp[k] = from.lamp[i]; warm[k] = from.warm[i];
        }
        for (int i = first; i < first + count; i += 3) triangle(from.index[i] + base, from.index[i + 1] + base, from.index[i + 2] + base);
    }

    /** The box around it: x0 y0 z0 x1 y1 z1. */
    public float[] bounds() {
        float[] b = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
        for (int i = 0; i < vertices; i++) for (int k = 0; k < 3; k++) { b[k] = Math.min(b[k], pos[3 * i + k]); b[k + 3] = Math.max(b[k + 3], pos[3 * i + k]); }
        return b;
    }

    public int triangles() { return indices / 3; }
}
