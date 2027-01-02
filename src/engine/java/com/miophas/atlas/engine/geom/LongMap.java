// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.Arrays;

/** A small table from places to numbers, without boxing. */
public final class LongMap {
    public static final int NONE = Integer.MIN_VALUE;
    private long[] key = new long[256]; private int[] value = new int[256]; private int size;
    public LongMap() { Arrays.fill(value, NONE); }
    public static long key(int x, int y, int z) { return (x & 0x3FFFFFL) << 42 | (z & 0x3FFFFFL) << 20 | y + 0x80000 & 0xFFFFFL; }
    public static int x(long k) { return (int) (k >> 42); }
    public static int z(long k) { return (int) (k << 22 >> 42); }
    public static int y(long k) { return (int) (k & 0xFFFFF) - 0x80000; }
    private int slot(long k) { long h = k * 0x9E3779B97F4A7C15L; int m = key.length - 1, i = (int) (h >>> 40) & m; while (value[i] != NONE && key[i] != k) i = i + 1 & m; return i; }
    public int get(long k) { return value[slot(k)]; }
    public void put(long k, int v) { int i = slot(k); if (value[i] == NONE) size++; key[i] = k; value[i] = v; if (size * 2 > key.length) grow(); }
    private void grow() { long[] k = key; int[] v = value; key = new long[k.length * 2]; value = new int[k.length * 2]; Arrays.fill(value, NONE); for (int i = 0; i < k.length; i++) if (v[i] != NONE) { int s = slot(k[i]); key[s] = k[i]; value[s] = v[i]; } }
    public void clear() { if (size > 0) { Arrays.fill(value, NONE); size = 0; } }
    public int size() { return size; }
}
