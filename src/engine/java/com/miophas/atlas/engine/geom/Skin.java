// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

/**
 * What a module looks like among its neighbours. This is the heart of the block language: nothing is stored in the world, every look
 * follows from which blocks stand next to each other, so a building that loses a block heals its own picture.
 * <ul><li>An edge against the air gets a rim. An edge against the same module gets nothing: the two become one surface.</li>
 * <li>A large surface is divided into plates by its own size, evenly and the same from both ends. Where its outline changes, a seam runs.</li>
 * <li>Rows give windings, frames and fins their way. Squares of two or three drives or emitters become one machine.</li></ul>
 * One object serves one thread and one unchanging piece of the world; it remembers what it has measured.
 */
public final class Skin {
    /** How far a surface is measured, and the lengths of plates. */
    public static final int FAR = 16;
    private static final int OPEN = 0, SAME = 1, JOIN = 2; // an edge: against the air, against the same surface, against another thing
    private final Grid grid; private final LongMap[] rows = new LongMap[6]; private final int[] edge = new int[4], seam = new int[4];
    public Skin(Grid grid) { this.grid = grid; for (int i = 0; i < 6; i++) rows[i] = new LongMap(); }

    private static final int RIM_HULL = pair("rim_hull"), RIM_DARK = pair("rim_dark"), SEAM = s("seam"), SEAM_HI = s("seam_hi"), RIVET = s("rivet"), JOINT = s("joint");
    private static int s(String n) { return Skins.of(n); }
    /** A picture for the edges in the light; the next number is the one for the edges in the shade. */
    private static int pair(String n) { int a = s(n); s(n + "_lo"); return a; }
    private static int[] set(String n, int c) { int[] o = new int[c]; for (int i = 0; i < c; i++) o[i] = s(n + "_" + i); return o; }
    private static final int[] HULL = set("hull", 4), BASE = set("base", 4), CAPTURE = set("capture", 4), MASS = set("mass", 4), DRIVE2 = set("drive2", 4), DRIVE3 = set("drive3", 9), EMITTER3 = set("emitter3", 9);
    private static final int HATCH = s("hull_hatch"), GRILLE = s("hull_grille"), WEB = s("frame_web"), NODE = s("frame_node"), PLATE = s("frame_plate"), SIDE = s("base_side"), WINDOW = s("window"), LAMP = s("lamp"), DRIVE = s("drive"), DRIVE_SIDE = s("drive_side"), COIL = s("coil"), COIL_TURN = s("coil_turn"), COIL_NODE = s("coil_node"), COIL_CLAMP = s("coil_clamp"), FIN = s("radiator"), EMITTER = s("emitter"), EMITTER_SIDE = s("emitter_side"), MIRROR = s("mirror"), MIRROR_SIDE = s("mirror_side"), CONTROL = s("control"), POWER = s("power"), PORT = s("port"), PISTON = s("piston"), GRILL = s("piston_side");

    /** All faces of the block at a place that can be seen. */
    public void cell(int x, int y, int z, Quads out) { int v = grid.at(x, y, z); if (v >= 0) for (int f = 0; f < 6; f++) face(x, y, z, f, v, out, null); }

    /** Whether this face can be seen, and as what it counts: kinds that look different on this face never make one surface. */
    private int seen(int x, int y, int z, int f) {
        int v = grid.at(x, y, z); if (v < 0) return -1; int[] o = Kind.OUT[f]; int w = grid.at(x + o[0], y + o[1], z + o[2]); if (Grid.hides(w) || w >= 0 && (w & 255) == (v & 255)) return -1; return look(v, f);
    }
    /** A number for the surface: the kind, and whether it is a front. */
    private static int look(int v, int f) { var k = Grid.kind(v); boolean front = k.turn == Kind.Turn.SIDE && Grid.form(v) == f; return k.hull() && !front ? Kind.HULL.ordinal() : k == Kind.BASE ? f < 2 ? k.ordinal() + 64 : k.ordinal() : k.ordinal() + (front ? 32 : 0); }

    private int edge(int x, int y, int z, int f, int me, int dx, int dy, int dz) {
        int n = seen(x + dx, y + dy, z + dz, f); if (n == me && !(me >= 32 && me < 64 && lonely(me))) return SAME; if (n >= 0) return JOIN; int[] o = Kind.OUT[f];
        if (Grid.hides(grid.at(x + dx + o[0], y + dy + o[1], z + dz + o[2]))) return JOIN; int v = grid.at(x + dx, y + dy, z + dz); return Grid.hides(v) ? JOIN : OPEN;
    }
    /** Fronts that stay by themselves however many there are. */
    private static boolean lonely(int me) { int k = me - 32; return k == Kind.CONTROL.ordinal() || k == Kind.POWER.ordinal() || k == Kind.PORT.ordinal() || k == Kind.PISTON.ordinal() || k == Kind.MIRROR.ordinal(); }

    /** How far the same surface goes to the left and to the right: {@code left | right << 8}. */
    private int row(int x, int y, int z, int f, int me) {
        long key = LongMap.key(x, y, z); int known = rows[f].get(key); if (known != LongMap.NONE) return known; int[] r = Kind.RIGHT[f]; int a = 0, b = 0;
        while (a < FAR && seen(x - r[0] * (a + 1), y - r[1] * (a + 1), z - r[2] * (a + 1), f) == me) a++; while (b < FAR && seen(x + r[0] * (b + 1), y + r[1] * (b + 1), z + r[2] * (b + 1), f) == me) b++; int v = a | b << 8; rows[f].put(key, v); return v;
    }
    /** How many rows with the same ends follow on this side. */
    private int same(int x, int y, int z, int f, int me, int row, int way) { int[] d = Kind.DOWN[f]; int n = 0; while (n < FAR) { int i = (n + 1) * way, a = x + d[0] * i, b = y + d[1] * i, c = z + d[2] * i; if (seen(a, b, c, f) != me || row(a, b, c, f, me) != row) break; n++; } return n; }
    /** The plate in which the block {@code i} of {@code n} lies. Long surfaces that cannot be measured whole are divided by their place in the world. */
    static int plate(int before, int after, int place) {
        if (before + after >= FAR) return Math.floorDiv(place, 4) + 1000; int n = before + after + 1; if (n < 4) return 0; int parts = n < 6 ? 1 : Math.max(2, Math.round(n / (n < 12 ? 3.5f : 4.5f))); return ((2 * before + 1) * parts) / (2 * n);
    }
    private static float chance(int a, int b, int c, int f) { long h = a * 73856093L ^ b * 19349663L ^ c * 83492791L ^ f * 2654435761L; h ^= h >>> 13; h *= 0x5bd1e995L; h ^= h >>> 15; return (h & 0xFFFF) / 65536f; }

    /** One face. {@code turn} moves it, for a part that leaves its place. */
    public void face(int x, int y, int z, int f, int v, Quads out, org.joml.Matrix4f turn) {
        int me = seen(x, y, z, f); if (me < 0) return; var k = Grid.kind(v); int form = Grid.form(v); boolean front = k.turn == Kind.Turn.SIDE && form == f, hull = k.hull() && !front; int[] r = Kind.RIGHT[f], d = Kind.DOWN[f];
        // left, up, right, down
        for (int i = 0; i < 4; i++) { int s = i < 2 ? -1 : 1; int[] w = (i & 1) == 0 ? r : d; edge[i] = edge(x, y, z, f, me, w[0] * s, w[1] * s, w[2] * s); seam[i] = 0; }
        float tone = 1; int pic, quarter = 0, glow = 0, rim = hull ? 3 : k.rim, deep = hull ? 0 : k.deep, rimSkin = hull || k == Kind.LAMP || k == Kind.CAPTURE || k == Kind.MIRROR || front && k != Kind.DRIVE && k != Kind.EMITTER ? RIM_HULL : RIM_DARK;
        int across = (x * r[0] + y * r[1] + z * r[2]), downward = (x * d[0] + y * d[1] + z * d[2]), tile = across & 1 | (downward & 1) << 1; boolean plates = false, rivets = false;
        if (hull || k == Kind.BASE || k == Kind.WINDOW || k == Kind.CAPTURE || k == Kind.MASS) {
            int row = row(x, y, z, f, me), l = row & 255, rr = row >> 8, u = same(x, y, z, f, me, row, -1), dn = same(x, y, z, f, me, row, 1), px = plate(l, rr, across), py = plate(u, dn, downward); plates = true;
            if (edge[0] == SAME && plate(l - 1, rr + 1, across - 1) != px) seam[0] = 1; if (edge[2] == SAME && plate(l + 1, rr - 1, across + 1) != px) seam[2] = 1;
            if (edge[1] == SAME && (u == 0 || plate(u - 1, dn + 1, downward - 1) != py)) seam[1] = 1; if (edge[3] == SAME && (dn == 0 || plate(u + 1, dn - 1, downward + 1) != py)) seam[3] = 1;
            float c = chance(px * 31 + (l + rr >= FAR ? 0 : across - l), py * 17 + (u + dn >= FAR ? 0 : downward - u), x * Kind.OUT[f][0] + y * Kind.OUT[f][1] + z * Kind.OUT[f][2], f); if (l + rr + u + dn > 0) tone = (hull ? 0.945f : 0.95f) + 0.055f * c;
            pic = switch (k) { case BASE -> f < 2 ? BASE[tile] : SIDE; case WINDOW -> WINDOW; case CAPTURE -> CAPTURE[tile]; case MASS -> MASS[tile]; default -> HULL[tile]; }; rivets = hull;
            if (hull && l + rr + 1 >= 6 && u + dn + 1 >= 3 && edge[0] == SAME && edge[1] == SAME && edge[2] == SAME && edge[3] == SAME && seam[0] + seam[1] + seam[2] + seam[3] == 0 && c < 0.16f && plate(l - 1, rr + 1, across - 1) == px && Math.floorMod(across * 5 + downward * 3, 7) == 0) pic = c < 0.08f ? HATCH : GRILLE;
            if (k == Kind.BASE && f >= 2) { deep = 0; rim = 3; rimSkin = RIM_HULL; if (edge[1] != OPEN) rim = 0; edge[0] = edge[0] == OPEN ? JOIN : edge[0]; edge[2] = edge[2] == OPEN ? JOIN : edge[2]; edge[3] = JOIN; } else if (k == Kind.BASE) { rim = 3; rimSkin = RIM_HULL; }
        } else if (k.turn == Kind.Turn.RUN) {
            boolean h = edge[0] == SAME || edge[2] == SAME, w = edge[1] == SAME || edge[3] == SAME; int axis = form == 0 ? longest(x, y, z, v & 255) : form - 1, out3 = f >> 1 == 0 ? 1 : f >> 1 == 1 ? 2 : 0; boolean end = axis == out3, level = r[axis] != 0;
            quarter = level ? 1 : 0; boolean cross = h && w && form == 0 && thin(x, y, z, f, me);
            if (k == Kind.FRAME) pic = end && !h && !w ? PLATE : cross ? NODE : end ? PLATE : WEB;
            else if (k == Kind.RADIATOR) { pic = end ? PLATE : FIN; if (end) deep = 2; }
            else { boolean turnHere = cross && (edge[0] == SAME) != (edge[2] == SAME) && (edge[1] == SAME) != (edge[3] == SAME);
                if (turnHere) { pic = COIL_TURN; quarter = edge[2] == SAME ? edge[3] == SAME ? 0 : 3 : edge[1] == SAME ? 2 : 1; } else if (cross) pic = COIL_NODE; else if (end) pic = COIL_NODE; else { int i = axis == 0 ? x : axis == 1 ? y : z; pic = Math.floorMod(i, 4) == 1 ? COIL_CLAMP : COIL; } }
        } else if (k == Kind.DRIVE || k == Kind.EMITTER) {
            pic = front ? k == Kind.DRIVE ? DRIVE : EMITTER : k == Kind.DRIVE ? DRIVE_SIDE : EMITTER_SIDE;
            if (front) { int row = row(x, y, z, f, me), l = row & 255, rr = row >> 8, u = same(x, y, z, f, me, row, -1), dn = same(x, y, z, f, me, row, 1), n = l + rr + 1; boolean square = n == u + dn + 1; if (square && n == 3) pic = (k == Kind.DRIVE ? DRIVE3 : EMITTER3)[l + 3 * u]; else if (square && n == 2 && k == Kind.DRIVE) pic = DRIVE2[l + 2 * u]; else if (n + u + dn > 1) for (int i = 0; i < 4; i++) if (edge[i] == SAME) edge[i] = JOIN; }
            else deep = 2;
        } else pic = switch (k) { case LAMP -> LAMP; case MIRROR -> front ? MIRROR : MIRROR_SIDE; case CONTROL -> CONTROL; case POWER -> POWER; case PISTON -> PISTON; default -> PORT; };
        if (k == Kind.LAMP) glow = 1; if (k == Kind.MIRROR && !front) deep = 0;
        if (k == Kind.PISTON && front) out.face(x, y, z, f, rim, rim, 32 - rim, 32 - rim, 1, WINDOW, 0, 1, 0, turn); if (k == Kind.PISTON && !front && f > 1 && f != (form ^ 1)) pic = GRILL;
        draw(x, y, z, f, me, pic, quarter, tone, glow, rim, deep, rimSkin, rivets, k == Kind.WINDOW, out, turn);
    }
    /** The way of the longest row through a block: 0 x, 1 y, 2 z. Upright when it stands alone. */
    private int longest(int x, int y, int z, int kind) { int best = 1, most = run(x, y, z, kind, 0, 1, 0), a = run(x, y, z, kind, 1, 0, 0), b = run(x, y, z, kind, 0, 0, 1); if (a > most) { most = a; best = 0; } if (b > most) best = 2; return best; }
    private int run(int x, int y, int z, int kind, int dx, int dy, int dz) { int n = 1; for (int s = -1; s < 2; s += 2) for (int i = 1; i <= 6; i++) { int v = grid.at(x + dx * i * s, y + dy * i * s, z + dz * i * s); if (v < 0 || (v & 255) != kind) break; n++; } return n; }
    /** A crossing of two rows, not the inside of a surface: none of the corners is filled. */
    private boolean thin(int x, int y, int z, int f, int me) { int[] r = Kind.RIGHT[f], d = Kind.DOWN[f]; for (int a = -1; a < 2; a += 2) for (int b = -1; b < 2; b += 2) if (seen(x + a * r[0] + b * d[0], y + a * r[1] + b * d[1], z + a * r[2] + b * d[2], f) == me) return false; return true; }

    private void draw(int x, int y, int z, int f, int me, int pic, int quarter, float tone, int glow, int rim, int deep, int rimSkin, boolean rivets, boolean clear, Quads out, org.joml.Matrix4f m) {
        int a = edge[0] == OPEN ? rim : edge[0] == JOIN ? 1 : seam[0], b = edge[1] == OPEN ? rim : edge[1] == JOIN ? 1 : seam[1], c = 32 - (edge[2] == OPEN ? rim : edge[2] == JOIN ? 1 : seam[2]), e = 32 - (edge[3] == OPEN ? rim : edge[3] == JOIN ? 1 : seam[3]);
        out.face(x, y, z, f, a, b, c, e, deep, pic, quarter, tone, glow, m);
        // the edges: a rim against the air, a fine line against anything else, light above and dark below at a seam
        for (int i = 0; i < 4; i++) {
            boolean up = (i & 1) == 0, first = i < 2; int w = up ? first ? a : 32 - c : first ? b : 32 - e; if (w == 0) continue; boolean open = edge[i] == OPEN && rim > 0; float u0 = up ? first ? 0 : c : a, u1 = up ? first ? a : 32 : c, v0 = up ? 0 : first ? 0 : e, v1 = up ? 32 : first ? b : 32;
            if (open) { int q = up ? first ? 0 : 2 : first ? 1 : 3; out.face(x, y, z, f, u0, v0, u1, v1, 0, first ? rimSkin : rimSkin + 1, q, 1, 0, m); if (deep > 0) out.step(x, y, z, f, up, up ? first ? a : c : first ? b : e, up ? b : a, up ? e : c, deep, first, rimSkin, 0.8f, m); }
            else out.face(x, y, z, f, u0, v0, u1, v1, edge[i] == JOIN ? 0 : deep, edge[i] == JOIN ? JOINT : clear ? RIM_DARK : first ? SEAM_HI : SEAM, 0, tone, 0, m);
        }
        if (deep > 0) for (int i = 0; i < 4; i++) if (edge[i] == JOIN) { boolean up = (i & 1) == 0, first = i < 2; out.step(x, y, z, f, up, up ? first ? a : c : first ? b : e, up ? b : a, up ? e : c, deep, first, JOINT, 0.8f, m); }
        // inner corners: both sides go on, but the block between them is missing
        if (rim > 0) { int[] r = Kind.RIGHT[f], d = Kind.DOWN[f]; for (int s = -1; s < 2; s += 2) for (int t = -1; t < 2; t += 2) if (edge[s < 0 ? 0 : 2] == SAME && edge[t < 0 ? 1 : 3] == SAME && edge(x, y, z, f, me, s * r[0] + t * d[0], s * r[1] + t * d[1], s * r[2] + t * d[2]) == OPEN) { float u = s < 0 ? 0 : 32 - rim, v = t < 0 ? 0 : 32 - rim; out.face(x, y, z, f, u, v, u + rim, v + rim, -0.02f, rimSkin, 0, 1, 0, m); if (deep > 0) { out.step(x, y, z, f, true, s < 0 ? rim : 32 - rim, v, v + rim, deep, s < 0, rimSkin, 0.8f, m); out.step(x, y, z, f, false, t < 0 ? rim : 32 - rim, u, u + rim, deep, t < 0, rimSkin, 0.8f, m); } } }
        if (rivets) for (int s = 0; s < 2; s++) for (int t = 0; t < 2; t++) { int i = s == 0 ? 0 : 2, j = t == 0 ? 1 : 3; if ((edge[i] == OPEN || seam[i] > 0) && (edge[j] == OPEN || seam[j] > 0)) { float u = s == 0 ? a + 2 : c - 4, v = t == 0 ? b + 2 : e - 4; out.face(x, y, z, f, u, v, u + 2, v + 2, -0.04f, RIVET, 0, tone, 0, m); } }
    }
}
