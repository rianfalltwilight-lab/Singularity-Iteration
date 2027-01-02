package com.miophas.atlas.engine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.atlas.engine.geom.*;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class DrawTest {
    /** The signed volume of closed triangles is positive only when every face looks outward. */
    private static double volume(Mesh m) {
        double v = 0;
        for (int i = 0; i < m.indices; i += 3) {
            int a = 3 * m.index[i], b = 3 * m.index[i + 1], c = 3 * m.index[i + 2]; var p = m.pos;
            v += p[a] * (p[b + 1] * (double) p[c + 2] - p[b + 2] * p[c + 1]) - p[a + 1] * (p[b] * (double) p[c + 2] - p[b + 2] * p[c]) + p[a + 2] * (p[b] * (double) p[c + 1] - p[b + 1] * p[c]);
            double nx = (p[b + 1] - p[a + 1]) * (double) (p[c + 2] - p[a + 2]) - (p[b + 2] - p[a + 2]) * (double) (p[c + 1] - p[a + 1]), ny = (p[b + 2] - p[a + 2]) * (double) (p[c] - p[a]) - (p[b] - p[a]) * (double) (p[c + 2] - p[a + 2]), nz = (p[b] - p[a]) * (double) (p[c + 1] - p[a + 1]) - (p[b + 1] - p[a + 1]) * (double) (p[c] - p[a]);
            if (nx * nx + ny * ny + nz * nz > 1e-9) assertTrue(nx * m.nor[a] + ny * m.nor[a + 1] + nz * m.nor[a + 2] > 0, "normal against the face");
        }
        return v / 6;
    }
    private static Drawing.Zone zone(Consumer<Draw> what) { return Drawing.builder(2, true).zone("z", what).build().zones.getFirst(); }

    @Test void everyShapeIsClosedAndLooksOutward() {
        record Shape(String name, double volume, Consumer<Draw> draw) { }
        for (var s : List.of(
            new Shape("box", 24, d -> d.box(1, 2, 3, 3, 5, 7)), new Shape("bevel", 23.5, d -> d.bevel(1, 2, 3, 3, 5, 7, 0.1f)),
            new Shape("prism", 2, d -> d.prism(0, 1, 0, 0, 0, 2, 2, 0)), new Shape("ring", Math.PI * 3 * 2, d -> d.ring(1, 2, 0, 2, 64)),
            new Shape("sector", Math.PI * 3 / 4, d -> d.sector(0.3f, 0.3f + (float) Math.PI / 2, 1, 2, 0, 1, 64)), new Shape("bar", Math.PI * 5, d -> d.bar(1, 1, 1, 4, 5, 1, 1, 48)),
            new Shape("upright bar", Math.PI * 5, d -> d.bar(1, 1, 1, 1, 6, 1, 1, 48)), new Shape("ball", 4.18879, d -> d.ball(3, 3, 3, 1, 48)),
            new Shape("loft", 8, d -> d.loft(null, new float[]{0, 0, 0, 2, 0, 0, 2, 2, 0, 0, 2, 0}, new float[]{0, 0, 2, 2, 0, 2, 2, 2, 2, 0, 2, 2})),
            new Shape("turned box", 24, d -> d.turn(1, () -> d.at(4, 0, 0, () -> d.box(0, 0, 0, 2, 3, 4)))))) {
            double v = volume(zone(s.draw).mesh());
            assertEquals(s.volume, v, s.volume * 0.03, s.name);
        }
    }

    @Test void blocksFollowTheShape() {
        var z = zone(d -> d.box(0, 0, 0, 3, 0.5f, 2));
        assertEquals(6, z.cells().size()); for (byte m : z.cells().mask) assertEquals(0b00110011, m & 255); assertEquals(24, z.cells().octants());
        var ball = zone(d -> d.ball(0, 0, 0, 8, 24)); assertEquals(Math.PI * 4 / 3 * 512, ball.cells().octants() / 8.0, 20);
        var stairs = zone(d -> d.stairs(0, 0, 0, 0, 4, 8, 2)); assertEquals(16, stairs.cells().size(), "eight steps, two wide");
    }

    @Test void whatIsSeenFollowsWhatIsPlaced() {
        var z = zone(d -> { d.stage(Stage.SHELL).box(0, 5, 0, 4, 6, 4); d.stage(Stage.GROUND).box(0, 0, 0, 4, 1, 4); d.stage(Stage.FRAME).box(0, 1, 0, 1, 5, 1); });
        var c = z.cells(); assertEquals(16 + 4 + 16, c.size());
        for (int i = 1; i < c.size(); i++) assertTrue(c.shows[i] >= c.shows[i - 1]);
        assertEquals(0, c.y[0]); assertEquals(5, c.y[c.size() - 1]); assertEquals(z.mesh().indices, c.shows[c.size() - 1]);
    }

    /** The blocks that a server finds without drawing are those that a client finds. */
    @Test void aServerSeesTheSameBlocks() {
        Consumer<Draw> what = d -> { d.ring(4, 6, 0, 3, 24); d.girder(0, 3, 0, 9, 7, 2, 1, 0.3f, 6); d.stairs(8, 0, 0, 12, 3, 0, 2); d.rail(0, 3, 0, 5, 3, 0); };
        var a = Drawing.builder(0, false).zone("z", what).build().zones.getFirst().cells(); var b = Drawing.builder(2, true).zone("z", what).build().zones.getFirst().cells();
        assertArrayEquals(a.x, b.x); assertArrayEquals(a.y, b.y); assertArrayEquals(a.z, b.z); assertArrayEquals(a.mask, b.mask);
    }
}
