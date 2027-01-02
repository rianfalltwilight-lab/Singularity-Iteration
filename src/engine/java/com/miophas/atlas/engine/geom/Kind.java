// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import com.miophas.atlas.engine.build.Good;

/**
 * The blocks that the buildings of ATLAS are made of. Each is a real block that a player can hold, place by hand and see. This table is
 * the one source for the block states, the models, the pictures of the laboratory and the bill of materials.
 */
public enum Kind {
    /** Silver plate, two by two blocks: what closes a building. */ HULL(Good.PANEL, Form.TILE),
    /** Graphite plate. */ GRAPHITE(Good.BEAM, Form.TILE),
    CONCRETE(Good.CONCRETE, Form.TILE),
    /** Chequer plate: where people walk. */ DECK(Good.PANEL, Form.TILE),
    /** Girder: what carries. */ BEAM(Good.BEAM, Form.AXIS),
    /** Copper winding. */ COIL(Good.WIRE, Form.AXIS),
    /** Square pipe with flanges. */ PIPE(Good.PANEL, Form.AXIS),
    /** Plates that give heat to the air. */ FIN(Good.BEAM, Form.AXIS),
    /** Louvres. */ VENT(Good.PANEL, Form.SIDE),
    GLASS(Good.PANE, Form.PLAIN), LAMP(Good.PANEL, Form.PLAIN),
    /** Black and amber: the edge of something that moves, and nothing else. */ STRIPE(Good.PANEL, Form.PLAIN),
    /** Photovoltaic cells. */ CELL(Good.WIRE, Form.TILE),
    /** Gold on tungsten: what looks at the star. */ GOLD(Good.WIRE, Form.TILE),
    /** A wall of tubes that takes up heat. */ TUBES(Good.BEAM, Form.AXIS),
    /** The mouth of an emitter. */ LENS(Good.BEAM, Form.ANY),
    /** Half a block of silver plate, low or high. */ SLAB(Good.PANEL, Form.HALF),
    /** A step of silver plate. */ STEP(Good.PANEL, Form.STEP),
    /** Grating, low or high. */ GRATE(Good.BEAM, Form.HALF),
    RAIL(Good.BEAM, Form.SIDE), INSULATOR(Good.CONCRETE, Form.PLAIN), CRATE(Good.PANEL, Form.PLAIN),
    // blocks that do something
    CORE(Good.PANEL, Form.SIDE), CONSOLE(Good.PANEL, Form.SIDE), OUTPUT(Good.WIRE, Form.ANY), INPUT(Good.WIRE, Form.ANY), FLUID(Good.PANEL, Form.ANY), HATCH(Good.PANEL, Form.ANY);

    public enum Form { /** One form. */ PLAIN, /** Eight forms: large plates run over two blocks. */ TILE, /** 0 up, 1 east, 2 south. */ AXIS, /** Looks north 2, south 3, west 4, east 5. */ SIDE, /** Looks down 0, up 1, and the four sides. */ ANY, /** 0 low, 1 high. */ HALF, /** As SIDE, and 8 more when it hangs from above. */ STEP }
    public static final Kind[] ALL = values();
    /** Faces in the order of the game: down, up, north, south, west, east. */
    public static final int[][] WAY = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
    public final Good good; public final Form form;
    Kind(Good good, Form form) { this.good = good; this.form = form; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    private static final int[][] FULL = {{0, 0, 0, 16, 16, 16}};
    /** A full cube that hides what is behind it. */
    public boolean opaque() { return switch (this) { case GLASS, PIPE, FIN, SLAB, STEP, GRATE, RAIL, INSULATOR -> false; default -> true; }; }
    public int light() { return this == LAMP ? 15 : 0; }
    public int[] forms() { return switch (form) { case PLAIN -> new int[]{0}; case TILE -> new int[]{0, 1, 2, 3, 4, 5, 6, 7}; case AXIS -> new int[]{0, 1, 2}; case SIDE -> new int[]{2, 3, 4, 5}; case ANY -> new int[]{0, 1, 2, 3, 4, 5}; case HALF -> new int[]{0, 1}; case STEP -> new int[]{2, 3, 4, 5, 10, 11, 12, 13}; }; }

    /** The cuboids of the block in sixteenths: x0 y0 z0 x1 y1 z1. */
    public int[][] boxes(int f) {
        return switch (this) {
            case PIPE -> axis(f, new int[][]{{3, 0, 3, 13, 16, 13}, {2, 0, 2, 14, 2, 14}, {2, 14, 2, 14, 16, 14}});
            case FIN -> axis(f, new int[][]{{1, 0, 0, 3, 16, 16}, {5, 0, 0, 7, 16, 16}, {9, 0, 0, 11, 16, 16}, {13, 0, 0, 15, 16, 16}, {0, 5, 6, 16, 11, 10}});
            case SLAB -> new int[][]{f == 0 ? new int[]{0, 0, 0, 16, 8, 16} : new int[]{0, 8, 0, 16, 16, 16}};
            case GRATE -> new int[][]{f == 0 ? new int[]{0, 0, 0, 16, 3, 16} : new int[]{0, 13, 0, 16, 16, 16}};
            case STEP -> { boolean high = f >= 8; yield new int[][]{high ? new int[]{0, 8, 0, 16, 16, 16} : new int[]{0, 0, 0, 16, 8, 16}, side(f & 7, high ? new int[]{0, 0, 0, 16, 8, 8} : new int[]{0, 8, 0, 16, 16, 8})}; }
            case RAIL -> { var a = new int[][]{{1, 0, 0, 3, 16, 2}, {13, 0, 0, 15, 16, 2}, {0, 14, 0, 16, 16, 2}, {0, 7, 0, 16, 8, 1}}; var o = new int[a.length][]; for (int i = 0; i < a.length; i++) o[i] = side(f, a[i]); yield o; }
            case INSULATOR -> new int[][]{{6, 0, 6, 10, 16, 10}, {4, 2, 4, 12, 4, 12}, {4, 7, 4, 12, 9, 12}, {4, 12, 4, 12, 14, 12}};
            default -> FULL;
        };
    }
    /** From the upright form to the one that lies along x or z. */
    private static int[][] axis(int f, int[][] up) { if (f == 0) return up; var o = new int[up.length][]; for (int i = 0; i < o.length; i++) { int[] b = up[i]; o[i] = f == 1 ? new int[]{b[1], b[0], b[2], b[4], b[3], b[5]} : new int[]{b[0], b[2], b[1], b[3], b[5], b[4]}; } return o; }
    /** From the form that stands at the north side to the others. */
    private static int[] side(int f, int[] b) { return switch (f) { case 3 -> new int[]{16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]}; case 4 -> new int[]{b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]}; case 5 -> new int[]{16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]}; default -> b; }; }

    /** How much of a block it is, in eighths; the bill counts these. */
    public int amount() { return switch (this) { case SLAB, PIPE -> 4; case GRATE, RAIL, INSULATOR -> 1; case FIN -> 5; case STEP -> 6; default -> 8; }; }

    /** The form of a cell whose plates run over two blocks. */
    public static int tile(int x, int y, int z) { return x & 1 | (y & 1) << 1 | (z & 1) << 2; }
    /** The picture on a face, and whether it lies on its side ({@code '/'} at the end). */
    public String skin(int f, int face) {
        String n = id();
        return switch (form) {
            case TILE -> n + "_" + quarter(f, face);
            case AXIS -> { int along = f == 0 ? 0 : f == 1 ? 4 : 2; yield (face & 6) == along ? n + "_end" : n + "_side" + (f == 1 || f == 2 && face >= 4 ? "/" : ""); }
            case SIDE -> this == RAIL ? "beam_end" : face == f ? n : "hull_case";
            case ANY -> face == f ? n : "hull_case";
            case HALF, STEP -> this == GRATE ? "grate" : "hull_case";
            case PLAIN -> this == INSULATOR ? "insulator" : n;
        };
    }
    /** Which quarter of the large plate: 0 and 1 above, 2 and 3 below, as the face is seen from outside. */
    public static int quarter(int f, int face) { int x = f & 1, y = f >> 1 & 1, z = f >> 2 & 1; return switch (face) { case 0 -> x + 2 * (1 - z); case 1 -> x + 2 * z; case 2 -> 1 - x + 2 * (1 - y); case 3 -> x + 2 * (1 - y); case 4 -> z + 2 * (1 - y); default -> 1 - z + 2 * (1 - y); }; }
}
