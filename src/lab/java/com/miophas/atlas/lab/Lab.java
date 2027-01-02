// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lab;

import com.miophas.atlas.engine.geom.Mesh;
import com.miophas.atlas.engine.plant.Plant;
import com.miophas.atlas.engine.works.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;

/**
 * The laboratory: writes what the game would draw (the same drawings, the same plants) into files that lab/web shows without the game.
 *   export WORK LAYOUT DETAIL OUT     the building: OUT.json OUT.mesh OUT.index OUT.cells
 *   run WORK LAYOUT SCRIPT SECONDS OUT    what the plant did, tick by tick, with the place of every joint: OUT.run
 */
public final class Lab {
    public static void main(String[] a) throws Exception {
        switch (a.length == 0 ? "" : a[0]) {
            case "export" -> export(Works.of(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]), Path.of(a[4]));
            case "run" -> run(Works.of(a[1]), Integer.parseInt(a[2]), a[3], Double.parseDouble(a[4]), Path.of(a[5]));
            default -> { System.err.println("export WORK LAYOUT DETAIL OUT | run WORK LAYOUT SCRIPT SECONDS OUT"); System.exit(2); }
        }
    }

    private static void export(Work w, int layout, int detail, Path out) throws IOException {
        var d = w.draw(layout, detail, true); Files.createDirectories(out.getParent());
        int nv = 0, ni = 0; var all = new ArrayList<Mesh>(); for (var z : d.zones) all.add(z.mesh()); for (var j : d.joints) all.add(j.mesh()); for (var q : d.swarms) all.add(q.mesh()); for (var m : all) { nv += m.vertices; ni += m.indices; }
        var v = ByteBuffer.allocate(nv * 24).order(ByteOrder.LITTLE_ENDIAN); var x = ByteBuffer.allocate(ni * 4).order(ByteOrder.LITTLE_ENDIAN); var at = new int[all.size() + 1]; int base = 0;
        for (int k = 0; k < all.size(); k++) { var m = all.get(k); at[k] = x.position() / 4; Pack.vertices(m, v); for (int i = 0; i < m.indices; i++) x.putInt(m.index[i] + base); base += m.vertices; } at[all.size()] = ni;
        Files.write(Path.of(out + ".mesh"), v.array()); Files.write(Path.of(out + ".index"), x.array());
        int cells = d.cells(); var c = ByteBuffer.allocate(cells * 12).order(ByteOrder.LITTLE_ENDIAN);
        for (var z : d.zones) for (int i = 0; i < z.cells().size(); i++) { var s = z.cells(); c.putShort((short) s.x[i]).putShort((short) s.y[i]).putShort((short) s.z[i]).put(s.mask[i]).put(s.mat[i]).putInt(s.shows[i]); } Files.write(Path.of(out + ".cells"), c.array());
        var j = new StringBuilder("{\"id\":\"" + w.id() + "\",\"vertices\":" + nv + ",\"zones\":["); int n = 0, first = 0;
        for (var z : d.zones) { j.append(n == 0 ? "" : ",").append("{\"id\":\"" + z.id() + "\",\"first\":" + at[n] + ",\"count\":" + z.mesh().indices + ",\"cell\":" + first + ",\"cells\":" + z.cells().size() + "}"); first += z.cells().size(); n++; }
        j.append("],\"joints\":["); for (var q : d.joints) { j.append(q.index() == 0 ? "" : ",").append("{\"id\":\"" + q.id() + "\",\"zone\":" + q.zone() + ",\"first\":" + at[n] + ",\"count\":" + q.mesh().indices + "}"); n++; }
        int n0 = n; j.append("],\"spots\":["); n = 0; for (var s : d.spots) j.append(n++ == 0 ? "" : ",").append("{\"kind\":\"" + s.kind() + "\",\"at\":[" + s.x() + "," + s.y() + "," + s.z() + "]}");
        j.append("],\"swarms\":["); int ns = 0; for (var q : d.swarms) { j.append(ns++ == 0 ? "" : ",").append("{\"zone\":" + q.zone() + ",\"first\":" + at[n0] + ",\"count\":" + q.mesh().indices + ",\"to\":[" + q.tx() + "," + q.ty() + "," + q.tz() + "],\"at\":" + Arrays.toString(q.places()) + "}"); n0++; }
        j.append("],\"channels\":["); n = 0; for (var s : w.plant(layout).channels()) j.append(n++ == 0 ? "" : ",").append("\"" + s.id() + "\""); j.append("]}"); Files.writeString(Path.of(out + ".json"), j);
        System.out.printf("%s: %d blocks, %d triangles, %.1f MiB of vertices%n", out.getFileName(), cells, ni / 3, nv * 24 / 1048576.0);
    }

    private static void run(Work w, int layout, String script, double seconds, Path out) throws IOException {
        var plant = w.plant(layout); var yard = new Bench(); var d = w.draw(layout, 0, true); var pose = new Pose(d); int ticks = (int) (seconds * 20), nc = plant.channels().size(), nj = d.joints.size();
        var view = new Work.View(nc); var b = ByteBuffer.allocate(16 + ticks * 4 * (2 * nc + 12 * nj)).order(ByteOrder.LITTLE_ENDIAN); b.putInt(ticks).putInt(nc).putInt(nj).putInt(0); BiConsumer<Integer, Runnable> dummy = null; float[] m = new float[16];
        if (plant instanceof com.miophas.atlas.engine.plant.FactoryPlant f) { var g = new Goods(); for (var i : new String[]{"iron_ore", "copper_ore", "redstone", "log"}) g.all.put(i, 100_000L); f.store = g; f.shop.add(new com.miophas.atlas.engine.plan.Planner(Goods::making, 10_000).plan("machine", 400, g.all())); }
        var acts = Script.of(script, plant, yard); String last = "";
        for (int t = 0; t < ticks; t++) {
            acts.accept(t / 20.0); yard.outside(); plant.step(yard); plant.read(view.value); for (int i = 0; i < nc; i++) view.angle[i] += view.value[i] * 0.05; view.clock = t / 20.0; yard.turn(t); view.sun = yard.sun(); view.daylight = (float) yard.light;
            if (!plant.phase().equals(last)) { last = plant.phase(); System.out.printf("%.1f %s  ", t / 20.0, last); }
            w.pose(layout, view, pose); pose.solve(); for (float f : view.value) b.putFloat(f); for (double f : view.angle) b.putFloat((float) f);
            for (int i = 0; i < nj; i++) { pose.place(i).get(m); for (int k = 0; k < 4; k++) b.putFloat(m[4 * k]).putFloat(m[4 * k + 1]).putFloat(m[4 * k + 2]); }
        }
        Files.write(out, b.array()); System.out.printf("%n%s: %d ticks%n", out.getFileName(), ticks);
    }
}
