// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The pencil of ATLAS. One drawing gives everything: what is seen (triangles), what is there (blocks), what it costs and in
 * which order it is built. {@code detail} 0 is the silhouette, 1 the building, 2 every bolt. Blocks never depend on it.
 */
public final class Draw {
    public final int detail;
    /** False on a server: only the blocks are worked out. */
    public final boolean seen;
    private final Matrix4f m = new Matrix4f();
    private final ArrayDeque<Matrix4f> stack = new ArrayDeque<>();
    private final Vector3f a = new Vector3f(), b = new Vector3f();
    private final List<Piece> pieces;
    Mesh mesh = new Mesh();
    private Mat mat = Mat.SHELL;
    private Stage stage = Stage.FRAME;
    private boolean solid = true;
    private Piece open;

    /** One thing that is lifted into place as a whole. */
    static final class Piece {
        final Stage stage; final int first; int count; final List<Volume> volumes = new ArrayList<>(1); final List<Mat> stuff = new ArrayList<>(1);
        float low = 1e9f, x, z; int order;
        Piece(Stage stage, int first) { this.stage = stage; this.first = first; }
    }

    Draw(int detail, boolean seen, List<Piece> pieces) { this.detail = detail; this.seen = seen; this.pieces = pieces; }

    // ------------------------------------------------------------------ state

    public Draw mat(Mat mat) { this.mat = mat; return this; }
    public Draw stage(Stage stage) { this.stage = stage; return this; }
    /** Whether what follows is there for feet and hands as well. Thin and high things are not. */
    public Draw solid(boolean solid) { this.solid = solid; return this; }
    public Draw at(float x, float y, float z, Runnable what) { return in(() -> m.translate(x, y, z), what); }
    /** Turned around the vertical axis, in radians. */
    public Draw turn(float angle, Runnable what) { return in(() -> m.rotateY(angle), what); }
    public Draw tilt(float aroundX, float aroundZ, Runnable what) { return in(() -> m.rotateX(aroundX).rotateZ(aroundZ), what); }
    public Draw with(Matrix4f local, Runnable what) { return in(() -> m.mul(local), what); }
    private Draw in(Runnable move, Runnable what) { stack.push(new Matrix4f(m)); move.run(); what.run(); m.set(stack.pop()); return this; }
    /** {@code n} copies around the vertical axis. */
    public Draw around(int n, float first, java.util.function.IntConsumer what) { for (int i = 0; i < n; i++) { int k = i; turn(first + (float) (2 * Math.PI * i / n), () -> what.accept(k)); } return this; }

    /** Everything drawn inside is one piece of work. */
    public Draw piece(Stage stage, Runnable what) {
        if (open != null) { what.run(); return this; }
        var before = this.stage; this.stage = stage;
        open = new Piece(stage, mesh.indices); what.run(); close(open); open = null;
        this.stage = before;
        return this;
    }

    private void begin() { if (open == null) { open = new Piece(stage, mesh.indices); single = true; } }
    private boolean single;
    private void end() { if (single) { close(open); open = null; single = false; } }
    private void close(Piece p) {
        p.count = mesh.indices - p.first;
        for (var v : p.volumes) { p.low = Math.min(p.low, v.box[1]); p.x = v.box[0] + v.box[3]; p.z = v.box[2] + v.box[5]; }
        for (int i = p.first; i < mesh.indices && p.volumes.isEmpty(); i++) { int k = mesh.index[i]; p.low = Math.min(p.low, mesh.pos[3 * k + 1]); p.x = mesh.pos[3 * k] * 2; p.z = mesh.pos[3 * k + 2] * 2; }
        if (p.count > 0 || !p.volumes.isEmpty()) pieces.add(p);
    }
    private void fills(float x0, float y0, float z0, float x1, float y1, float z1, Volume.Inside inside) {
        if (solid) { open.volumes.add(new Volume(m, x0, y0, z0, x1, y1, z1, inside)); open.stuff.add(mat); }
    }

    // ------------------------------------------------------------------ faces

    /** A flat face; the corners run against the clock when seen from outside. {@code u}, {@code v}: surface coordinates in blocks. */
    private void quad(float[] p, float[] uv) {
        if (!seen) return;
        float ux = p[3] - p[0], uy = p[4] - p[1], uz = p[5] - p[2], vx = p[9] - p[0], vy = p[10] - p[1], vz = p[11] - p[2];
        if (ux * ux + uy * uy + uz * uz < 1e-10f) { ux = p[6] - p[3]; uy = p[7] - p[4]; uz = p[8] - p[5]; }
        if (vx * vx + vy * vy + vz * vz < 1e-10f) { vx = p[6] - p[3]; vy = p[7] - p[4]; vz = p[8] - p[5]; }
        b.set(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
        if (b.lengthSquared() < 1e-14f) return;
        m.transformDirection(b).normalize();
        int first = -1;
        for (int i = 0; i < 4; i++) {
            m.transformPosition(a.set(p[3 * i], p[3 * i + 1], p[3 * i + 2]));
            int k = mesh.vertex(a.x, a.y, a.z, b.x, b.y, b.z, uv[2 * i], uv[2 * i + 1], mat.ordinal());
            if (i == 0) first = k;
        }
        mesh.triangle(first, first + 1, first + 2); mesh.triangle(first, first + 2, first + 3);
    }

    /** A box from corner to corner. */
    public Draw box(float x0, float y0, float z0, float x1, float y1, float z1) { return bevel(x0, y0, z0, x1, y1, z1, 0); }

    /** A box whose vertical and horizontal edges are cut by {@code c}: plates catch the light at the edge as real ones do. */
    public Draw bevel(float x0, float y0, float z0, float x1, float y1, float z1, float c) {
        begin();
        fills(x0, y0, z0, x1, y1, z1, (x, y, z) -> x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1);
        if (seen) {
            float k = detail == 0 ? 0 : Math.min(c, Math.min(x1 - x0, Math.min(y1 - y0, z1 - z0)) * 0.45f);
            float[][] f = {{x0 + k, y0 + k, z0 + k}, {x1 - k, y1 - k, z1 - k}};
            // the six faces
            quad(new float[]{f[0][0], f[0][1], z0, f[0][0], f[1][1], z0, f[1][0], f[1][1], z0, f[1][0], f[0][1], z0}, new float[]{x0, y0, x0, y1, x1, y1, x1, y0});
            quad(new float[]{f[0][0], f[0][1], z1, f[1][0], f[0][1], z1, f[1][0], f[1][1], z1, f[0][0], f[1][1], z1}, new float[]{x0, y0, x1, y0, x1, y1, x0, y1});
            quad(new float[]{x0, f[0][1], f[0][2], x0, f[0][1], f[1][2], x0, f[1][1], f[1][2], x0, f[1][1], f[0][2]}, new float[]{z0, y0, z1, y0, z1, y1, z0, y1});
            quad(new float[]{x1, f[0][1], f[0][2], x1, f[1][1], f[0][2], x1, f[1][1], f[1][2], x1, f[0][1], f[1][2]}, new float[]{z0, y0, z0, y1, z1, y1, z1, y0});
            quad(new float[]{f[0][0], y0, f[0][2], f[1][0], y0, f[0][2], f[1][0], y0, f[1][2], f[0][0], y0, f[1][2]}, new float[]{x0, z0, x1, z0, x1, z1, x0, z1});
            quad(new float[]{f[0][0], y1, f[0][2], f[0][0], y1, f[1][2], f[1][0], y1, f[1][2], f[1][0], y1, f[0][2]}, new float[]{x0, z0, x0, z1, x1, z1, x1, z0});
            if (k > 0) edges(x0, y0, z0, x1, y1, z1, k);
        }
        end();
        return this;
    }

    private void edges(float x0, float y0, float z0, float x1, float y1, float z1, float k) {
        float[] lo = {x0, y0, z0}, hi = {x1, y1, z1};
        for (int axis = 0; axis < 3; axis++) {
            int p = (axis + 1) % 3, q = (axis + 2) % 3;
            for (int s = 0; s < 4; s++) {
                boolean ps = (s & 1) != 0, qs = (s & 2) != 0;
                float[] e = new float[12];
                float pe = ps ? hi[p] : lo[p], qe = qs ? hi[q] : lo[q], pi = ps ? pe - k : pe + k, qi = qs ? qe - k : qe + k;
                boolean flip = ps == qs;
                for (int i = 0; i < 4; i++) {
                    boolean end = i == 1 || i == 2, second = i >= 2;
                    if (flip) second = !second;
                    e[3 * i + axis] = end ? hi[axis] - k : lo[axis] + k;
                    e[3 * i + p] = second ? pi : pe; e[3 * i + q] = second ? qe : qi;
                }
                quad(e, new float[]{0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f});
            }
            if (axis == 0) for (int s = 0; s < 8; s++) { // the eight corners
                float X = (s & 1) != 0 ? x1 : x0, Y = (s & 2) != 0 ? y1 : y0, Z = (s & 4) != 0 ? z1 : z0;
                float dx = (s & 1) != 0 ? -k : k, dy = (s & 2) != 0 ? -k : k, dz = (s & 4) != 0 ? -k : k;
                boolean flip = Integer.bitCount(s) % 2 == 0;
                float[] A = {X, Y + dy, Z + dz}, B = {X + dx, Y, Z + dz}, C = {X + dx, Y + dy, Z};
                float[] B2 = flip ? C : B, C2 = flip ? B : C;
                quad(new float[]{A[0], A[1], A[2], B2[0], B2[1], B2[2], C2[0], C2[1], C2[2], C2[0], C2[1], C2[2]}, new float[]{0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f});
            }
        }
    }

    /** An upright prism over a polygon {@code x, z, x, z ...} that runs against the clock when seen from above (x to the right, z down). */
    public Draw prism(float y0, float y1, float... xz) {
        if (area(xz) > 0) xz = back(xz, 2);
        return prism0(y0, y1, xz);
    }
    private static float area(float[] p) { float a = 0; for (int i = 0, n = p.length / 2; i < n; i++) { int j = (i + 1) % n; a += p[2 * i] * p[2 * j + 1] - p[2 * j] * p[2 * i + 1]; } return a; }
    /** The same corners the other way round. */
    private static float[] back(float[] p, int size) { float[] o = new float[p.length]; for (int i = 0, n = p.length / size; i < n; i++) System.arraycopy(p, size * i, o, size * (n - 1 - i), size); return o; }

    private Draw prism0(float y0, float y1, float[] xz) {
        begin();
        int n = xz.length / 2;
        float bx0 = 1e9f, bz0 = 1e9f, bx1 = -1e9f, bz1 = -1e9f;
        for (int i = 0; i < n; i++) { bx0 = Math.min(bx0, xz[2 * i]); bx1 = Math.max(bx1, xz[2 * i]); bz0 = Math.min(bz0, xz[2 * i + 1]); bz1 = Math.max(bz1, xz[2 * i + 1]); }
        fills(bx0, y0, bz0, bx1, y1, bz1, (x, y, z) -> y >= y0 && y <= y1 && inside(xz, x, z));
        if (seen) {
            float run = 0;
            for (int i = 0; i < n; i++) {
                float ax = xz[2 * i], az = xz[2 * i + 1], cx = xz[2 * ((i + 1) % n)], cz = xz[2 * ((i + 1) % n) + 1], l = (float) Math.hypot(cx - ax, cz - az);
                quad(new float[]{ax, y0, az, cx, y0, cz, cx, y1, cz, ax, y1, az}, new float[]{run, y0, run + l, y0, run + l, y1, run, y1});
                run += l;
            }
            for (int i = 1; i + 1 < n; i++) { // convex polygons only
                quad(new float[]{xz[0], y1, xz[1], xz[2 * i], y1, xz[2 * i + 1], xz[2 * i + 2], y1, xz[2 * i + 3], xz[2 * i + 2], y1, xz[2 * i + 3]}, new float[]{xz[0], xz[1], xz[2 * i], xz[2 * i + 1], xz[2 * i + 2], xz[2 * i + 3], xz[2 * i + 2], xz[2 * i + 3]});
                quad(new float[]{xz[0], y0, xz[1], xz[2 * i + 2], y0, xz[2 * i + 3], xz[2 * i], y0, xz[2 * i + 1], xz[2 * i], y0, xz[2 * i + 1]}, new float[]{xz[0], xz[1], xz[2 * i + 2], xz[2 * i + 3], xz[2 * i], xz[2 * i + 1], xz[2 * i], xz[2 * i + 1]});
            }
        }
        end();
        return this;
    }

    private static boolean inside(float[] p, float x, float y) {
        boolean in = false;
        for (int i = 0, n = p.length / 2, j = n - 1; i < n; j = i++)
            if (p[2 * i + 1] > y != p[2 * j + 1] > y && x < (p[2 * j] - p[2 * i]) * (y - p[2 * i + 1]) / (p[2 * j + 1] - p[2 * i + 1]) + p[2 * i]) in = !in;
        return in;
    }

    /**
     * A closed outline {@code r, y, r, y ...} turned around the vertical axis from {@code from} to {@code to} (radians). The outline
     * runs against the clock with r to the right and y up. {@code steps}: facets of a full circle at detail 1. Flat facets: these are plates, not clay.
     */
    public Draw turned(float from, float to, int steps, float... ry) { return turned0(from, to, steps, area(ry) < 0 ? back(ry, 2) : ry); }
    private Draw turned0(float from, float to, int steps, float[] ry) {
        begin();
        int n = ry.length / 2;
        float r1 = 0, y0 = 1e9f, y1 = -1e9f;
        for (int i = 0; i < n; i++) { r1 = Math.max(r1, ry[2 * i]); y0 = Math.min(y0, ry[2 * i + 1]); y1 = Math.max(y1, ry[2 * i + 1]); }
        float span = to - from;
        boolean full = span > 6.2831f;
        // the box that really holds this part of the circle: a slice of a wide ring is small
        float in = 1e9f, bx0 = full ? -r1 : 1e9f, bz0 = bx0, bx1 = full ? r1 : -1e9f, bz1 = bx1; for (int i = 0; i < n; i++) in = Math.min(in, ry[2 * i]);
        if (!full) for (int i = 0; i <= 16; i++) { double p = from + span * i / 16; float c = (float) Math.cos(p), q = (float) -Math.sin(p), w = r1 * 1.005f;
            bx0 = Math.min(bx0, Math.min(c * in, c * w)); bx1 = Math.max(bx1, Math.max(c * in, c * w)); bz0 = Math.min(bz0, Math.min(q * in, q * w)); bz1 = Math.max(bz1, Math.max(q * in, q * w)); }
        fills(bx0, y0, bz0, bx1, y1, bz1, (x, y, z) -> {
            if (!full) { double at = Math.atan2(-z, x) - from; at -= Math.floor(at / (2 * Math.PI)) * 2 * Math.PI; if (at > span) return false; }
            return inside(ry, (float) Math.sqrt(x * x + z * z), y);
        });
        if (seen) {
            int k = Math.max(full ? 6 : 1, Math.round((detail == 0 ? 0.5f : 1) * steps * span / 6.2831853f));
            float along = 0;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float ra = ry[2 * i], ya = ry[2 * i + 1], rb = ry[2 * j], yb = ry[2 * j + 1], l = (float) Math.hypot(rb - ra, yb - ya), mid = Math.max(ra, rb);
                for (int s = 0; s < k; s++) {
                    float p = from + span * s / k, q = from + span * (s + 1) / k, pc = (float) Math.cos(p), ps = (float) -Math.sin(p), qc = (float) Math.cos(q), qs = (float) -Math.sin(q);
                    quad(new float[]{ra * pc, ya, ra * ps, ra * qc, ya, ra * qs, rb * qc, yb, rb * qs, rb * pc, yb, rb * ps}, new float[]{p * mid, along, q * mid, along, q * mid, along + l, p * mid, along + l});
                }
                along += l;
            }
            if (!full) for (int e = 0; e < 2; e++) {
                float p = e == 0 ? from : to, c = (float) Math.cos(p), s = (float) -Math.sin(p);
                for (int i = 1; i + 1 < n; i++) {
                    int u = e == 0 ? i + 1 : i, v = e == 0 ? i : i + 1;
                    quad(new float[]{ry[0] * c, ry[1], ry[0] * s, ry[2 * v] * c, ry[2 * v + 1], ry[2 * v] * s, ry[2 * u] * c, ry[2 * u + 1], ry[2 * u] * s, ry[2 * u] * c, ry[2 * u + 1], ry[2 * u] * s},
                        new float[]{ry[0], ry[1], ry[2 * v], ry[2 * v + 1], ry[2 * u], ry[2 * u + 1], ry[2 * u], ry[2 * u + 1]});
                }
            }
        }
        end();
        return this;
    }
    public Draw lathe(int steps, float... ry) { return turned(0, (float) (2 * Math.PI), steps, ry); }

    /** A ring with a rectangular section. */
    public Draw ring(float inner, float outer, float y0, float y1, int steps) { return lathe(steps, inner, y0, outer, y0, outer, y1, inner, y1); }
    public Draw sector(float from, float to, float inner, float outer, float y0, float y1, int steps) { return turned(from, to, steps, inner, y0, outer, y0, outer, y1, inner, y1); }

    /** A round bar or a cone from one point to another, as facets; {@code smooth} gives it the normals of a round one. */
    public Draw bar(float x0, float y0, float z0, float x1, float y1, float z1, float r0, float r1, int sides) {
        begin();
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l > 1e-6f) {
            float most = Math.max(r0, r1);
            fills(Math.min(x0, x1) - most, Math.min(y0, y1) - most, Math.min(z0, z1) - most, Math.max(x0, x1) + most, Math.max(y0, y1) + most, Math.max(z0, z1) + most, (x, y, z) -> {
                float t = ((x - x0) * dx + (y - y0) * dy + (z - z0) * dz) / (l * l);
                if (t < 0 || t > 1) return false;
                float px = x - x0 - t * dx, py = y - y0 - t * dy, pz = z - z0 - t * dz, r = r0 + (r1 - r0) * t;
                return px * px + py * py + pz * pz <= r * r;
            });
            if (seen) {
                int k = detail == 0 ? Math.max(4, sides / 2) : sides;
                // two directions across the bar
                float ax = Math.abs(dy) < 0.9f * l ? 0 : 1, ay = Math.abs(dy) < 0.9f * l ? 1 : 0;
                float ux = ay * dz, uy = -ax * dz, uz = ax * dy - ay * dx, ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
                ux /= ul; uy /= ul; uz /= ul;
                float vx = (dy * uz - dz * uy) / l, vy = (dz * ux - dx * uz) / l, vz = (dx * uy - dy * ux) / l;
                for (int i = 0; i < k; i++) {
                    double p = 2 * Math.PI * i / k, q = 2 * Math.PI * (i + 1) / k;
                    float pc = (float) Math.cos(p), ps = (float) Math.sin(p), qc = (float) Math.cos(q), qs = (float) Math.sin(q);
                    float[] P = {ux * pc + vx * ps, uy * pc + vy * ps, uz * pc + vz * ps}, Q = {ux * qc + vx * qs, uy * qc + vy * qs, uz * qc + vz * qs};
                    float u0 = (float) p * most, u1 = (float) q * most;
                    quad(new float[]{x0 + P[0] * r0, y0 + P[1] * r0, z0 + P[2] * r0, x0 + Q[0] * r0, y0 + Q[1] * r0, z0 + Q[2] * r0, x1 + Q[0] * r1, y1 + Q[1] * r1, z1 + Q[2] * r1, x1 + P[0] * r1, y1 + P[1] * r1, z1 + P[2] * r1}, new float[]{u0, 0, u1, 0, u1, l, u0, l});
                    if (r1 > 0.02f) quad(new float[]{x1, y1, z1, x1 + P[0] * r1, y1 + P[1] * r1, z1 + P[2] * r1, x1 + Q[0] * r1, y1 + Q[1] * r1, z1 + Q[2] * r1, x1 + Q[0] * r1, y1 + Q[1] * r1, z1 + Q[2] * r1}, new float[]{0, 0, pc * r1, ps * r1, qc * r1, qs * r1, qc * r1, qs * r1});
                    if (r0 > 0.02f) quad(new float[]{x0, y0, z0, x0 + Q[0] * r0, y0 + Q[1] * r0, z0 + Q[2] * r0, x0 + P[0] * r0, y0 + P[1] * r0, z0 + P[2] * r0, x0 + P[0] * r0, y0 + P[1] * r0, z0 + P[2] * r0}, new float[]{0, 0, qc * r0, qs * r0, pc * r0, ps * r0, pc * r0, ps * r0});
                }
            }
        }
        end();
        return this;
    }
    public Draw bar(float x0, float y0, float z0, float x1, float y1, float z1, float r, int sides) { return bar(x0, y0, z0, x1, y1, z1, r, r, sides); }

    /** A pipe along points, with a joint ball at each bend. */
    public Draw pipe(float r, int sides, float... xyz) {
        piece(stage == Stage.FRAME ? Stage.LINES : stage, () -> {
            for (int i = 0; i + 5 < xyz.length; i += 3) bar(xyz[i], xyz[i + 1], xyz[i + 2], xyz[i + 3], xyz[i + 4], xyz[i + 5], r, sides);
            boolean was = solid; solid = false;
            for (int i = 3; i + 5 < xyz.length; i += 3) ball(xyz[i], xyz[i + 1], xyz[i + 2], r * 1.04f, sides);
            if (detail > 1) for (int i = 0; i + 5 < xyz.length; i += 3) { // flanges where a pipe of this size would have them
                float dx = xyz[i + 3] - xyz[i], dy = xyz[i + 4] - xyz[i + 1], dz = xyz[i + 5] - xyz[i + 2], l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz), w = 0.12f / l;
                for (float s = 4; s < l - 2; s += 6) bar(xyz[i] + dx * (s / l - w), xyz[i + 1] + dy * (s / l - w), xyz[i + 2] + dz * (s / l - w), xyz[i] + dx * (s / l + w), xyz[i + 1] + dy * (s / l + w), xyz[i + 2] + dz * (s / l + w), r * 1.28f, sides);
            }
            solid = was;
        });
        return this;
    }

    public Draw ball(float x, float y, float z, float r, int sides) {
        begin();
        fills(x - r, y - r, z - r, x + r, y + r, z + r, (px, py, pz) -> (px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z) <= r * r);
        if (seen) {
            int k = detail == 0 ? Math.max(4, sides / 2) : sides, h = Math.max(2, k / 2);
            for (int j = 0; j < h; j++) for (int i = 0; i < k; i++) {
                double t0 = Math.PI * j / h - Math.PI / 2, t1 = Math.PI * (j + 1) / h - Math.PI / 2, p = 2 * Math.PI * i / k, q = 2 * Math.PI * (i + 1) / k;
                float c0 = (float) Math.cos(t0) * r, c1 = (float) Math.cos(t1) * r, s0 = (float) Math.sin(t0) * r, s1 = (float) Math.sin(t1) * r, pc = (float) Math.cos(p), ps = (float) -Math.sin(p), qc = (float) Math.cos(q), qs = (float) -Math.sin(q);
                quad(new float[]{x + c0 * pc, y + s0, z + c0 * ps, x + c0 * qc, y + s0, z + c0 * qs, x + c1 * qc, y + s1, z + c1 * qs, x + c1 * pc, y + s1, z + c1 * ps}, new float[]{(float) p * r, s0, (float) q * r, s0, (float) q * r, s1, (float) p * r, s1});
            }
        }
        end();
        return this;
    }

    /**
     * A skin over cross-sections: {@code rings[i]} holds the corners {@code x, y, z ...} of the i-th one, all with the same number. Each side
     * may have its own material ({@code sides}, null: the current one). Ends are closed. Never solid: curved arms move.
     */
    public Draw loft(Mat[] sides, float[]... rings) {
        if (seen && sides == null && volume(rings) < 0) { var other = new float[rings.length][]; for (int i = 0; i < rings.length; i++) other[i] = back(rings[i], 3); rings = other; }
        begin();
        if (seen) {
            int n = rings[0].length / 3; float along = 0; var was = mat;
            for (int i = 0; i + 1 < rings.length; i++) {
                float[] p = rings[i], q = rings[i + 1]; float l = (float) Math.sqrt(sq(q[0] - p[0]) + sq(q[1] - p[1]) + sq(q[2] - p[2])), across = 0;
                for (int k = 0; k < n; k++) {
                    int j = (k + 1) % n; float w = (float) Math.sqrt(sq(p[3 * j] - p[3 * k]) + sq(p[3 * j + 1] - p[3 * k + 1]) + sq(p[3 * j + 2] - p[3 * k + 2]));
                    if (sides != null && sides[k] != null) mat = sides[k]; else mat = was;
                    quad(new float[]{p[3 * k], p[3 * k + 1], p[3 * k + 2], p[3 * j], p[3 * j + 1], p[3 * j + 2], q[3 * j], q[3 * j + 1], q[3 * j + 2], q[3 * k], q[3 * k + 1], q[3 * k + 2]}, new float[]{across, along, across + w, along, across + w, along + l, across, along + l});
                    across += w;
                }
                along += l;
            }
            mat = was;
            for (int e = 0; e < 2; e++) { float[] p = rings[e == 0 ? 0 : rings.length - 1];
                for (int k = 1; k + 1 < n; k++) { int u = e == 0 ? k + 1 : k, v = e == 0 ? k : k + 1;
                    quad(new float[]{p[0], p[1], p[2], p[3 * u], p[3 * u + 1], p[3 * u + 2], p[3 * v], p[3 * v + 1], p[3 * v + 2], p[3 * v], p[3 * v + 1], p[3 * v + 2]}, new float[]{0, 0, k, 0, k, 1, k, 1}); } }
        }
        end();
        return this;
    }
    /** Six times the volume inside a skin, negative when it is inside out. */
    private static double volume(float[][] r) {
        double v = 0; int n = r[0].length / 3; float[] o = r[0];
        for (int i = 0; i + 1 < r.length; i++) for (int k = 0; k < n; k++) { int j = (k + 1) % n; v += det(o, r[i], k, r[i], j, r[i + 1], j) + det(o, r[i], k, r[i + 1], j, r[i + 1], k); }
        for (int k = 1; k + 1 < n; k++) v += det(o, r[r.length - 1], 0, r[r.length - 1], k, r[r.length - 1], k + 1);
        return v;
    }
    private static double det(float[] o, float[] a, int i, float[] b, int j, float[] c, int k) {
        double ax = a[3 * i] - o[0], ay = a[3 * i + 1] - o[1], az = a[3 * i + 2] - o[2], bx = b[3 * j] - o[0], by = b[3 * j + 1] - o[1], bz = b[3 * j + 2] - o[2], cx = c[3 * k] - o[0], cy = c[3 * k + 1] - o[1], cz = c[3 * k + 2] - o[2];
        return ax * (by * cz - bz * cy) + ay * (bz * cx - bx * cz) + az * (bx * cy - by * cx);
    }
    private static float sq(float x) { return x * x; }

    // ------------------------------------------------------------------ parts that every building needs

    /** A lattice girder: four chords with diagonals. It carries far and weighs little, and is open to the eye. */
    public Draw girder(float x0, float y0, float z0, float x1, float y1, float z1, float width, float chord, int bays) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        var place = new Matrix4f().translation(x0, y0, z0).rotateTowards(dx / l, dy / l, dz / l, Math.abs(dy / l) > 0.99f ? 1 : 0, Math.abs(dy / l) > 0.99f ? 0 : 1, 0);
        float h = width / 2;
        return with(place, () -> piece(stage, () -> {
            for (int i = 0; i < 4; i++) { float x = (i & 1) == 0 ? -h : h, y = (i & 2) == 0 ? -h : h; bevel(x - chord, y - chord, 0, x + chord, y + chord, l, chord * 0.3f); }
            boolean was = solid; solid = false;
            if (detail > 0) for (int b = 0; b < bays; b++) {
                float s = l * b / bays, e = l * (b + 1) / bays, t = chord * 0.62f; boolean odd = (b & 1) == 1;
                for (int i = 0; i < 2; i++) { float o = i == 0 ? -h : h; bar(odd ? h : -h, o, s, odd ? -h : h, o, e, t, 4); bar(o, odd ? h : -h, s, o, odd ? -h : h, e, t, 4); }
                if (detail > 1) { bar(-h, -h, e, h, -h, e, t, 4); bar(-h, h, e, h, h, e, t, 4); bar(-h, -h, e, -h, h, e, t, 4); bar(h, -h, e, h, h, e, t, 4); }
            }
            solid = was;
        }));
    }

    /** A railing of 1.1 blocks along points x, y, z ... It stops people: a thin wall is filled in the blocks. */
    public Draw rail(float... xyz) {
        var was = mat;
        piece(Stage.FITTINGS, () -> {
            for (int i = 0; i + 5 < xyz.length; i += 3) {
                float x0 = xyz[i], y0 = xyz[i + 1], z0 = xyz[i + 2], x1 = xyz[i + 3], y1 = xyz[i + 4], z1 = xyz[i + 5], l = (float) Math.sqrt(sq(x1 - x0) + sq(z1 - z0));
                int posts = Math.max(1, Math.round(l / 2));
                boolean s = solid; solid = false; mat = Mat.STEEL;
                if (detail > 0) { bar(x0, y0 + 1.05f, z0, x1, y1 + 1.05f, z1, 0.06f, detail > 1 ? 6 : 4); bar(x0, y0 + 0.55f, z0, x1, y1 + 0.55f, z1, 0.035f, 4); }
                mat = Mat.FRAME;
                if (detail > 1) for (int k = 0; k <= posts; k++) { float t = (float) k / posts, x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t, z = z0 + (z1 - z0) * t; box(x - 0.05f, y, z - 0.05f, x + 0.05f, y + 1.05f, z + 0.05f); }
                solid = s;
            }
        });
        mat = was;
        return this;
    }

    /** Stairs from a lower to an upper point, half a block for each step so that one walks up without jumping. Width across. */
    public Draw stairs(float x0, float y0, float z0, float x1, float y1, float z1, float width) {
        float dx = x1 - x0, dz = z1 - z0, l = (float) Math.hypot(dx, dz), ux = dx / l, uz = dz / l; int n = Math.max(1, Math.round((y1 - y0) * 2));
        return piece(Stage.FITTINGS, () -> {
            var place = new Matrix4f().translation(x0, y0, z0).rotateY((float) Math.atan2(ux, uz)); var was = mat;
            with(place, () -> {
                mat = Mat.DECK;
                for (int i = 0; i < n; i++) box(-width / 2, (i + 1) * 0.5f - 0.5f, l * i / n, width / 2, (i + 1) * 0.5f, l * (i + 1) / n);
                mat = Mat.FRAME; boolean s = solid; solid = false;
                for (int i = -1; i < 2; i += 2) { float x = i * (width / 2 + 0.08f), h = y1 - y0; loft(null, new float[]{x - 0.08f, -0.3f, 0, x + 0.08f, -0.3f, 0, x + 0.08f, 0.5f, 0, x - 0.08f, 0.5f, 0}, new float[]{x - 0.08f, h - 0.6f, l, x + 0.08f, h - 0.6f, l, x + 0.08f, h + 0.2f, l, x - 0.08f, h + 0.2f, l}); }
                solid = s;
            });
            mat = was;
        });
    }

    /** A row of bolts, only at the highest detail. */
    public Draw bolts(float x0, float y0, float z0, float x1, float y1, float z1, int n, float nx, float ny, float nz, float r) {
        if (detail < 2 || !seen) return this;
        boolean s = solid; var was = mat; solid = false; mat = Mat.STEEL;
        for (int i = 0; i < n; i++) { float t = n == 1 ? 0.5f : (float) i / (n - 1), x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t, z = z0 + (z1 - z0) * t; bar(x, y, z, x + nx * r * 0.8f, y + ny * r * 0.8f, z + nz * r * 0.8f, r, 6); }
        solid = s; mat = was;
        return this;
    }
}
