// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.draw;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.atlas.engine.geom.Skins;
import com.miophas.atlas.engine.star.Star;
import com.miophas.atlas.engine.works.Helios;
import com.miophas.atlas.engine.works.Pose;
import com.miophas.atlas.engine.works.Work;
import com.miophas.atlas.engine.works.Works;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class MeshTest {
    private static ByteBuffer room(int faces) { return ByteBuffer.allocateDirect(faces * Mesh.BLOCK).order(ByteOrder.nativeOrder()); }
    private static float[] sheet() { var s = new float[4 * Skins.all().size()]; for (int i = 0; i < s.length / 4; i++) { s[4 * i + 2] = 1; s[4 * i + 3] = 1; } return s; }

    @Test void everyPartOfEveryBuildingIsWrittenOnceAndFacesOutwards() {
        for (var w : Works.ALL) { var d = w.draw(0); var p = new Pose(d); w.pose(0, new Work.View(w.plant(0).channels().size()), p); p.solve(); var b = room(d.moving()); int all = 0, n = 0; var s = sheet();
            for (var j : d.joints) { if (Math.abs(p.place(j.index()).determinant3x3()) > 1e-9f) all += j.quads().count; n += Mesh.part(b, j.quads(), p.place(j.index()), s, null, new float[8], null); } assertEquals(all, n, w.id()); assertEquals(n * Mesh.BLOCK, b.position(), w.id());
            // the corners run against the clock as seen from outside: the game leaves out the back of every face
            for (int q = 0; q < n; q++) { int o = q * 128; float ax = b.getFloat(o + 32) - b.getFloat(o), ay = b.getFloat(o + 36) - b.getFloat(o + 4), az = b.getFloat(o + 40) - b.getFloat(o + 8), bx = b.getFloat(o + 64) - b.getFloat(o), by = b.getFloat(o + 68) - b.getFloat(o + 4), bz = b.getFloat(o + 72) - b.getFloat(o + 8); double dot = (ay * bz - az * by) * b.get(o + 28) + (az * bx - ax * bz) * b.get(o + 29) + (ax * by - ay * bx) * b.get(o + 30); assertTrue(dot > -1e-3 * Math.sqrt(ax * ax + ay * ay + az * az), w.id() + " face " + q); } }
    }
    @Test void aShiningBlockShowsOnlyWhatCanBeSeen() {
        var b = room(8); assertEquals(6, Mesh.cube(b, 0, 0, 0, 1, 0xFFFFFF, null)); for (int f = 0; f < 6; f++) { int o = f * 64; float mx = 0, my = 0, mz = 0; for (int j = 0; j < 4; j++) { mx += b.getFloat(o + 16 * j); my += b.getFloat(o + 16 * j + 4); mz += b.getFloat(o + 16 * j + 8); } float ax = b.getFloat(o + 16) - b.getFloat(o), ay = b.getFloat(o + 20) - b.getFloat(o + 4), az = b.getFloat(o + 24) - b.getFloat(o + 8), bx = b.getFloat(o + 32) - b.getFloat(o), by = b.getFloat(o + 36) - b.getFloat(o + 4), bz = b.getFloat(o + 40) - b.getFloat(o + 8); assertTrue((ay * bz - az * by) * mx + (az * bx - ax * bz) * my + (ax * by - ay * bx) * mz > 0, "side " + f); }
        b.clear(); assertEquals(3, Mesh.cube(b, 0, 0, 0, 1, 0xFFFFFF, new float[]{9, 9, 9})); b.clear(); assertEquals(1, Mesh.cube(b, 0, 0, 0, 1, 0xFFFFFF, new float[]{0, 9, 0}));
    }
    @Test void glowAndShadeAreThoseOfTheGame() { assertEquals(1, Mesh.shade(0, 1, 0), 1e-6); assertEquals(0.5, Mesh.shade(0, -1, 0), 1e-6); assertEquals(0.8, Mesh.shade(0, 0, 1), 1e-6); assertEquals(0.6, Mesh.shade(-1, 0, 0), 1e-6); }

    @Test void howLongItTakes() {
        var w = Works.of("helios"); var d = w.draw(0); int nc = w.plant(0).channels().size(); var v = new Work.View(nc); var p = new Pose(d); var s = sheet(); var b = room(d.moving() + 40_000); var eye = new float[]{60, 30, 60}; var times = new long[200]; int n = 0;
        for (int i = 0; i < times.length; i++) { for (int k = 0; k < nc; k++) v.angle[k] = i * 0.1; v.open = w.unfold(0); long t = System.nanoTime(); p.reset(); w.pose(0, v, p); p.solve(); b.clear(); n = 0; for (var j : d.joints) n += Mesh.part(b, j.quads(), p.place(j.index()), s, null, new float[8], eye); times[i] = System.nanoTime() - t; }
        java.util.Arrays.sort(times, 60, 200); System.out.printf("mesh: %d faces of a star in all its parts, %d of them seen: P50 %.2f ms, P95 %.2f ms, P99 %.2f ms%n", d.moving(), n, times[130] / 1e6, times[193] / 1e6, times[198] / 1e6);
        var star = new Star(); var st = new Star.State(Helios.RADIUS, 1, 1, 99, 20, 1); long t = 0; int m = 0; for (int i = 0; i < 40; i++) { if (i == 10) t = System.nanoTime(); star.build(st, 0.5f); b.clear(); m = 0; for (int k = 0; k < star.count; k++) m += Mesh.cube(b, star.x[k], star.y[k], star.z[k], star.size[k], star.colour[k], eye); } System.out.printf("star: %d blocks, %d faces, %.2f ms%n", star.count, m, (System.nanoTime() - t) / 30e6);
        var spot = d.spots("star").get(0); t = System.nanoTime(); var g = Glare.of(d, spot, new Matrix4f(), 22, 64, 0.02f); System.out.printf("glare: %d faces, %.0f ms%n", g.remaining() / 64, (System.nanoTime() - t) / 1e6); assertTrue(g.remaining() / 64 > 1000);
    }
}
