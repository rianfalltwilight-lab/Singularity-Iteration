// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.List;
import java.util.stream.IntStream;

/** How much of the sky each corner sees, found in the small cubes of the building. Baked once; it gives depth without shadows that cost time in every picture. */
final class Shade {
    private static final float[][] WAYS = new float[24][];
    static { for (int i = 0; i < WAYS.length; i++) { double y = 1 - (i + 0.5) * 2 / WAYS.length, r = Math.sqrt(1 - y * y), a = i * 2.399963229728653; WAYS[i] = new float[]{(float) (Math.cos(a) * r), (float) y, (float) (Math.sin(a) * r)}; } }
    private static final float[] STEPS = {0.7f, 1.3f, 2.1f, 3.2f, 4.8f, 7, 10, 14};
    private int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE, w, d;
    private final byte[] grid;

    Shade(List<Drawing.Zone> zones) {
        for (var z : zones) for (int i = 0; i < z.cells().size(); i++) { var c = z.cells(); x0 = Math.min(x0, c.x[i]); y0 = Math.min(y0, c.y[i]); z0 = Math.min(z0, c.z[i]); x1 = Math.max(x1, c.x[i]); y1 = Math.max(y1, c.y[i]); z1 = Math.max(z1, c.z[i]); }
        w = x1 - x0 + 1; d = z1 - z0 + 1;
        grid = x1 < x0 ? new byte[0] : new byte[w * d * (y1 - y0 + 1)];
        if (grid.length > 0) for (var z : zones) { var c = z.cells(); for (int i = 0; i < c.size(); i++) grid[((c.y[i] - y0) * d + c.z[i] - z0) * w + c.x[i] - x0] |= c.mask[i]; }
    }

    private final java.util.Map<Long, java.util.List<float[]>> lamps = new java.util.HashMap<>();
    private static final int ROOM = 7;
    private static long room(int x, int y, int z) { return ((long) (x + 4096) << 32) | ((long) (y + 4096) << 16) | (z + 4096); }
    /** Finds every lamp: points on its faces, a little in front, with the area each one stands for. */
    void lamps(Mesh m) {
        for (int i = 0; i < m.indices; i += 3) { int a = m.index[i], b = m.index[i + 1], c = m.index[i + 2]; if (m.mat[a] != Mat.LAMP.ordinal()) continue;
            float ux = m.pos[3 * b] - m.pos[3 * a], uy = m.pos[3 * b + 1] - m.pos[3 * a + 1], uz = m.pos[3 * b + 2] - m.pos[3 * a + 2], vx = m.pos[3 * c] - m.pos[3 * a], vy = m.pos[3 * c + 1] - m.pos[3 * a + 1], vz = m.pos[3 * c + 2] - m.pos[3 * a + 2];
            double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, area = Math.sqrt(nx * nx + ny * ny + nz * nz) / 2; if (area < 0.02) continue;
            int n = Math.clamp((int) Math.round(Math.sqrt(Math.max(ux * ux + uy * uy + uz * uz, vx * vx + vy * vy + vz * vz)) / 1.6), 1, 8);
            for (int k = 0; k < n; k++) { float u = (k + 0.5f) / n * 0.66f, v = 0.33f * (1 - u) ; float x = m.pos[3 * a] + ux * u + vx * v + m.nor[3 * a] * 0.35f, y = m.pos[3 * a + 1] + uy * u + vy * v + m.nor[3 * a + 1] * 0.35f, z = m.pos[3 * a + 2] + uz * u + vz * v + m.nor[3 * a + 2] * 0.35f;
                lamps.computeIfAbsent(room(Math.floorDiv((int) Math.floor(x), ROOM), Math.floorDiv((int) Math.floor(y), ROOM), Math.floorDiv((int) Math.floor(z), ROOM)), q -> new java.util.ArrayList<>()).add(new float[]{x, y, z, m.nor[3 * a], m.nor[3 * a + 1], m.nor[3 * a + 2], (float) area / n}); } }
    }
    private float warm(float px, float py, float pz, float nx, float ny, float nz) {
        float sum = 0; int X = Math.floorDiv((int) Math.floor(px), ROOM), Y = Math.floorDiv((int) Math.floor(py), ROOM), Z = Math.floorDiv((int) Math.floor(pz), ROOM);
        for (int i = -2; i < 3; i++) for (int j = -2; j < 3; j++) for (int k = -2; k < 3; k++) { var list = lamps.get(room(X + i, Y + j, Z + k)); if (list == null) continue;
            for (var l : list) { float dx = l[0] - px, dy = l[1] - py, dz = l[2] - pz, d2 = dx * dx + dy * dy + dz * dz, d = (float) Math.sqrt(d2), c = (dx * nx + dy * ny + dz * nz) / (d + 1e-3f) * 0.8f + 0.2f, e = -(dx * l[3] + dy * l[4] + dz * l[5]) / (d + 1e-3f) * 0.6f + 0.4f; float gain = l[6] * c * e / (d2 + 0.6f); if (c <= 0 || e <= 0 || gain < 0.002f) continue;
                boolean free = true; for (float s = 0.6f; s < d - 0.5f && free; s += 0.8f) free = !full(px + dx * s / d, py + dy * s / d, pz + dz * s / d); if (free) sum += gain; } }
        return sum;
    }

    private boolean full(float x, float y, float z) {
        int X = (int) Math.floor(x), Y = (int) Math.floor(y), Z = (int) Math.floor(z);
        if (X < x0 || X > x1 || Y < y0 || Y > y1 || Z < z0 || Z > z1) return false;
        int bit = (x - X >= 0.5f ? 1 : 0) | (y - Y >= 0.5f ? 2 : 0) | (z - Z >= 0.5f ? 4 : 0);
        return (grid[((Y - y0) * d + Z - z0) * w + X - x0] >> bit & 1) != 0;
    }

    /** A part that moves gets the lamp light of the place where it rests. */
    void warm(Mesh m, org.joml.Matrix4f rest) {
        if (grid.length == 0) return; IntStream.range(0, m.vertices).parallel().forEach(i -> { var p = rest.transformPosition(new org.joml.Vector3f(m.pos[3 * i], m.pos[3 * i + 1], m.pos[3 * i + 2])); var n = rest.transformDirection(new org.joml.Vector3f(m.nor[3 * i], m.nor[3 * i + 1], m.nor[3 * i + 2])); m.warm[i] = (byte) Math.round(255 * Math.min(1, Math.sqrt(3.2f * warm(p.x + n.x * 0.35f, p.y + n.y * 0.35f, p.z + n.z * 0.35f, n.x, n.y, n.z)))); });
    }

    /** {@code star}: a light in the middle, or null. */
    void bake(Mesh m, Drawing.Spot star) {
        if (grid.length == 0) return;
        IntStream.range(0, m.vertices).parallel().forEach(i -> {
            float px = m.pos[3 * i] + m.nor[3 * i] * 0.35f, py = m.pos[3 * i + 1] + m.nor[3 * i + 1] * 0.35f, pz = m.pos[3 * i + 2] + m.nor[3 * i + 2] * 0.35f, open = 0, all = 0;
            for (var way : WAYS) {
                float c = way[0] * m.nor[3 * i] + way[1] * m.nor[3 * i + 1] + way[2] * m.nor[3 * i + 2];
                if (c <= 0.05f) continue;
                float free = 1;
                for (float s : STEPS) if (full(px + way[0] * s, py + way[1] * s, pz + way[2] * s)) { free = Math.min(1, s / 16); break; }
                open += free * c; all += c;
            }
            m.light[i] = (byte) Math.round(255 * (all <= 0 ? 1 : open / all));
            m.warm[i] = (byte) Math.round(255 * Math.min(1, Math.sqrt(3.2f * warm(px, py, pz, m.nor[3 * i], m.nor[3 * i + 1], m.nor[3 * i + 2]))));
            if (star == null) return;
            // five points of the star: a soft edge of the shadow
            int seen = 0;
            for (int k = 0; k < 5; k++) { float tx = star.x() + (k == 1 ? 9 : k == 2 ? -9 : 0), ty = star.y() + (k == 3 ? 9 : 0), tz = star.z() + (k == 4 ? 9 : 0), dx = tx - px, dy = ty - py, dz = tz - pz, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                boolean free = true; for (float s = 1.1f; s < l - 14 && free; s += 0.9f) free = !full(px + dx * s / l, py + dy * s / l, pz + dz * s / l); if (free) seen++; }
            m.lamp[i] = (byte) (seen * 51);
        });
    }
}
