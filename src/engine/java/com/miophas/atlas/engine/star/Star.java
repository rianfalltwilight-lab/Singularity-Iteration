// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.star;

import java.util.Arrays;

/**
 * The artificial star: a ball of small glowing blocks that boils. From far away it is round, from near by one sees every block rise
 * and sink. Hot cells come up bright and go down dark between them, spots lie deep and cold, and between two spots blocks fly along
 * the lines of the field. All of it follows from six numbers of the model, so every player sees the same star.
 */
public final class Star {
    /** What the model says: radius in blocks, temperature and gas (1: full load), seconds since the ignition, seconds on the clock, how well the field holds it. */
    public record State(float radius, float temp, float gas, float flash, double clock, float field) { }
    /** Blocks to draw: middle and edge in blocks, colour as 0xRRGGBB. */
    public float[] x = new float[16384], y = new float[16384], z = new float[16384], size = new float[16384]; public int[] colour = new int[16384]; public int count;

    private static final int M = 40; private final float[] high = new float[6 * M * M], warm = new float[6 * M * M];
    private static final int[] RAMP = {0x2a0703, 0x5c1206, 0x94240a, 0xc8420f, 0xe8681a, 0xfb9127, 0xffb23c, 0xffcc58, 0xffe27e, 0xfff0ac, 0xfff9d8, 0xffffff};
    public static int ramp(double t) { return RAMP[Math.clamp((int) (t * 9.2), 0, RAMP.length - 1)]; }

    private static float hash(int a, int b, int c) { int h = a * 374761393 + b * 668265263 + c * 1440662683; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFFFF) / 16777216f; }
    private static float noise(float x, float y, float z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z); float u = x - i, v = y - j, w = z - k; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v); w = w * w * (3 - 2 * w); float s = 0;
        for (int q = 0; q < 8; q++) { int a = q & 1, b = q >> 1 & 1, c = q >> 2; s += hash(i + a, j + b, k + c) * (a == 1 ? u : 1 - u) * (b == 1 ? v : 1 - v) * (c == 1 ? w : 1 - w); } return s * 2 - 1;
    }
    private void put(float px, float py, float pz, float s, int c) { if (count == size.length) { int n = count * 2; x = Arrays.copyOf(x, n); y = Arrays.copyOf(y, n); z = Arrays.copyOf(z, n); size = Arrays.copyOf(size, n); colour = Arrays.copyOf(colour, n); } x[count] = px; y[count] = py; z[count] = pz; size[count] = s; colour[count++] = c; }

    private static final int SPOTS = 6; private final float[] spot = new float[SPOTS * 3];
    private void spots(double t) { for (int i = 0; i < SPOTS; i++) { int pair = i / 2; double life = t / 46 + pair * 0.37, turn = 2.4 * pair + Math.floor(life) * 1.7 + t * 0.012, tall = (pair - 1) * 0.5 + 0.1 * Math.sin(life * 3), off = (i & 1) * 0.42; spot[3 * i] = (float) (Math.cos(turn + off) * Math.cos(tall)); spot[3 * i + 1] = (float) Math.sin(tall + off * 0.25); spot[3 * i + 2] = (float) (Math.sin(turn + off) * Math.cos(tall)); } }
    /** How strong a pair of spots is: it grows, stays and fades. */
    private static double strength(double t, int pair) { double life = t / 46 + pair * 0.37; life -= Math.floor(life); return Math.clamp(Math.min(life, 1 - life) * 6, 0, 1); }

    /** Height and warmth of the surface in every direction. */
    private void surface(State s) {
        double t = s.clock; spots(t); float calm = Math.clamp(s.gas, 0.3f, 1); float a = (float) (t * 0.16), b = (float) (t * 0.34), c = (float) (t * 0.6);
        for (int f = 0; f < 6; f++) for (int j = 0; j < M; j++) for (int i = 0; i < M; i++) {
            float u = (float) Math.tan((2 * (i + 0.5f) / M - 1) * Math.PI / 4), v = (float) Math.tan((2 * (j + 0.5f) / M - 1) * Math.PI / 4), l = (float) Math.sqrt(1 + u * u + v * v), p = (f & 1) == 0 ? 1 / l : -1 / l; u /= l; v /= l; float nx = f < 2 ? p : u, ny = f < 2 ? u : f < 4 ? p : v, nz = f < 4 ? v : p;
            float big = noise(nx * 1.9f + a, ny * 1.9f - a * 0.7f, nz * 1.9f + 11), cell = noise(nx * 5.2f + 3, ny * 5.2f + b, nz * 5.2f - b * 0.6f), fine = noise(nx * 11 - c, ny * 11 + 7, nz * 11 + c * 0.8f);
            float rise = Math.min(1, Math.abs(cell) * 2.6f); float cold = 0; for (int q = 0; q < SPOTS; q++) { float d = nx * spot[3 * q] + ny * spot[3 * q + 1] + nz * spot[3 * q + 2]; if (d > 0.93f) cold = Math.max(cold, Math.min(1, (d - 0.93f) * 26) * (float) strength(t, q / 2)); }
            high[(f * M + j) * M + i] = (0.055f * big + 0.05f * (rise - 0.55f) + 0.02f * fine) * (1.25f - 0.25f * calm) - 0.05f * cold; warm[(f * M + j) * M + i] = 0.60f + 0.34f * rise + 0.12f * big + 0.07f * fine - 0.62f * cold; }
    }
    private static int cell(float x, float y, float z) {
        float ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z), m, u, v; int f; if (ax >= ay && ax >= az) { f = x > 0 ? 0 : 1; m = ax; u = y; v = z; } else if (ay >= az) { f = y > 0 ? 2 : 3; m = ay; u = x; v = z; } else { f = z > 0 ? 4 : 5; m = az; u = x; v = y; }
        int i = (int) ((Math.atan(u / m) * 4 / Math.PI + 1) * 0.5 * M), j = (int) ((Math.atan(v / m) * 4 / Math.PI + 1) * 0.5 * M); return (f * M + Math.min(M - 1, j)) * M + Math.min(M - 1, i);
    }

    /** Builds the star for one moment out of blocks of {@code h} blocks. */
    public void build(State s, float h) {
        count = 0; float r = s.radius; if (r < 0.05f) { wind(s, h); return; } surface(s);
        float top = r * 1.16f, low = r * 0.84f - 2 * h; int n = (int) Math.ceil(top / h); double temp = s.temp; float whole = Math.clamp((s.temp - 0.12f) / 0.45f, 0, 1); if (whole < 1) cloud(s, h, 1 - whole); if (whole <= 0) return; float shock = s.flash < 2.5f ? r * (1 + 2.4f * s.flash) : -99;
        for (int k = -n; k < n; k++) for (int j = -n; j < n; j++) { float py = (j + 0.5f) * h, pz = (k + 0.5f) * h, d = py * py + pz * pz; if (d > top * top) continue; for (int i = -n; i < n; i++) { float px = (i + 0.5f) * h, e = d + px * px; if (e > top * top || e < low * low) continue; float l = (float) Math.sqrt(e); int q = cell(px, py, pz); float deep = (r * (1 + high[q]) - l) / h + 0.5f; if (deep < 0.06f || deep > 2.1f) continue;
            // the block at the very top is still growing, and it cools while it does
            float edge = Math.min(1, deep); if (whole < 1) { edge *= Math.clamp(whole * 2.4f - 1.4f * hash(i, j, k), 0, 1); if (edge < 0.05f) continue; }
            put(px, py, pz, h * (0.25f + 0.75f * edge), ramp(temp * (warm[q] * 0.98 + (edge < 1 ? -0.05 : 0.03)) + (s.flash < 2 ? 0.5 * (2 - s.flash) : 0))); } }
        loops(s, h); wind(s, h); if (shock > 0) shell(s, h, shock);
    }
    private static final int[] GAS = {0x3b2f8f, 0x5a48c8, 0x8a6cf0, 0xb592ff, 0xe0c4ff};
    /** Cold gas is no body yet: loose blocks that circle the middle on shells, glow faintly where the light of the emitters strikes them, and draw together while they are pressed. */
    private void cloud(State s, float h, float much) {
        int n = (int) (5200 * Math.min(1, s.gas * 3) * much); double t = s.clock; for (int k = 0; k < n; k++) { float b = 1 - 2 * hash(k, 3, 11), a = 6.2832f * hash(k, 5, 2), c = (float) Math.sqrt(1 - b * b), deep = (float) Math.cbrt(hash(k, 9, 4)); double turn = a + t * (0.5 + 0.9 * (1 - deep)) * (1 + 1.5 * s.temp), far = s.radius * (0.25 + 0.78 * deep) * (1 + 0.05 * Math.sin(t * 1.7 + k)), lift = 0.06 * Math.sin(t * 0.9 + k * 0.7);
            float x = (float) (Math.cos(turn) * c * far), y = (float) ((b + lift) * far), z = (float) (Math.sin(turn) * c * far), ray = Math.max(Math.abs(x) < Math.abs(z) ? 1 - Math.abs(x) / 2.5f : 1 - Math.abs(z) / 2.5f, 0); double lit = 0.25 + 0.35 * hash(k, (int) (t * 3), 6) + 0.5 * ray + 1.2 * s.temp; put(x, y, z, h * (0.35f + 0.75f * hash(k, 1, 8)), GAS[Math.clamp((int) (lit * 4), 0, 4)]); }
    }
    /** Blocks that fly along the field from one spot to the other. */
    private void loops(State s, float h) {
        double t = s.clock; float r = s.radius; for (int pair = 0; pair < SPOTS / 2; pair++) { double w = strength(t, pair) * Math.clamp(s.gas * 1.6, 0, 1) * Math.clamp((double) s.temp, 0, 1); if (w < 0.05) continue;
            for (int line = 0; line < 3; line++) { float side = (line - 1) * 0.07f; double tall = (0.20 + 0.10 * line + 0.05 * Math.sin(t * 0.31 + line * 2 + pair)) * w; int n = 34; for (int k = 0; k < n; k++) { double u = (k + t * (2.1 + 0.4 * line)) / n; u -= Math.floor(u); float[] p = new float[3]; double l = 0; for (int c = 0; c < 3; c++) { p[c] = (float) (spot[6 * pair + c] * (1 - u) + spot[6 * pair + 3 + c] * u); l += p[c] * p[c]; } l = Math.sqrt(l); double up = r * (0.97 + tall * Math.sin(Math.PI * u)) / l, j = (hash(k, line, pair) - 0.5) * 0.05; float sway = (float) (side * Math.sin(Math.PI * u) * 2.2 + j);
                put((float) (p[0] * up) - spot[6 * pair + 2] * sway * r, (float) (p[1] * up) + sway * r * 0.5f, (float) (p[2] * up) + spot[6 * pair] * sway * r, (float) (h * (0.55 + 0.5 * hash(k, pair, 5)) * (0.5 + 0.5 * w)), ramp(s.temp * (0.62 - 0.26 * Math.sin(Math.PI * u)))); } } }
    }
    /** What boils off and cools, and, before there is a star, the gas that gathers. */
    private void wind(State s, float h) {
        float r = s.radius; if (s.gas < 0.01f) return; int n = (int) (320 * Math.min(1, s.gas * 1.5)); double t = s.clock; boolean gather = s.flash > 90 && s.temp < 0.9f;
        for (int k = 0; k < n; k++) { double life = t * (0.10 + 0.08 * hash(k, 1, 1)) + hash(k, 2, 7); long turn = (long) Math.floor(life); double u = life - turn; float a = hash(k, (int) turn, 3) * 6.2832f, b = hash(k, (int) turn, 9) * 2 - 1, c = (float) Math.sqrt(1 - b * b); double far = gather ? r * (1 + 1.3 * (1 - u) * (1 - u)) : r * (1.02 + 0.55 * u), sz = h * (gather ? 0.7 * u : 0.62 * (1 - u) * (1 - u)); if (sz < 0.04) continue; double w = a + (gather ? 2.4 * u : 0.2 * u); put((float) (Math.cos(w) * c * far), (float) (b * far), (float) (Math.sin(w) * c * far), (float) sz, ramp(s.temp * (gather ? 0.6 : 0.55 - 0.3 * u) + 0.05)); }
    }
    /** The ring of blocks that the ignition throws outwards. */
    private void shell(State s, float h, float far) { float fade = 1 - s.flash / 2.5f; for (int k = 0; k < 900; k++) { float a = k * 2.39996f, b = 1 - 2 * (k + 0.5f) / 900, c = (float) Math.sqrt(1 - b * b), q = far * (0.9f + 0.2f * hash(k, 5, 5)); put((float) Math.cos(a) * c * q, b * q, (float) Math.sin(a) * c * q, h * 1.6f * fade * (0.4f + 0.6f * hash(k, 8, 1)), ramp(0.5 + 0.7 * fade)); } }
}
