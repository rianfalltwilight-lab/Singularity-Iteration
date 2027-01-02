// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lab;

import com.miophas.atlas.engine.geom.*;
import com.miophas.atlas.engine.works.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

/**
 * The laboratory: writes what the game would draw (the same drawings, looks, pictures and plants) into files that lab/web shows without the game.
 *   export WORK LAYOUT OUT [PART]         the building: OUT.json OUT.mesh; PART 0..1: only so much of it is built
 *   run WORK LAYOUT SCRIPT SECONDS OUT    what the plant did, tick by tick, with the place of every part: OUT.run
 */
public final class Lab {
    public static void main(String[] a) throws Exception {
        switch (a.length == 0 ? "" : a[0]) {
            case "export" -> export(work(a[1]), Integer.parseInt(a[2]), Path.of(a[3]), a.length > 4 ? Double.parseDouble(a[4]) : 1);
            case "steps" -> { int n = Integer.parseInt(a[4]); for (int i = 1; i <= n; i++) export(work(a[1]), Integer.parseInt(a[2]), Path.of(a[3] + "_" + i), (double) i / n); }
            case "run" -> run(work(a[1]), Integer.parseInt(a[2]), a[3], Double.parseDouble(a[4]), Path.of(a[5]), a.length > 6 ? a[6] : null);
            default -> { System.err.println("export WORK LAYOUT OUT [PART] | steps WORK LAYOUT OUT N | run WORK LAYOUT SCRIPT SECONDS OUT"); System.exit(2); }
        }
    }
    static Work work(String id) { var w = Works.of(id); return w != null ? w : Samples.of(id); }

    private static final int SIZE = 28; private static ByteBuffer out = ByteBuffer.allocate(1 << 22).order(ByteOrder.LITTLE_ENDIAN); private static final float[] l = new float[3];
    private static void vertices(Quads q, int i, Light light, Drawing.Spot star, org.joml.Matrix4f rest) {
        if (out.remaining() < SIZE * 4) { var b = ByteBuffer.allocate(out.capacity() * 2).order(ByteOrder.LITTLE_ENDIAN); out.flip(); b.put(out); out = b; } float nx = q.way[3 * i], ny = q.way[3 * i + 1], nz = q.way[3 * i + 2];
        for (int k = 0; k < 4; k++) { float x = q.at[12 * i + 3 * k], y = q.at[12 * i + 3 * k + 1], z = q.at[12 * i + 3 * k + 2]; var p = new org.joml.Vector3f(x, y, z); var n = new org.joml.Vector3f(nx, ny, nz); if (rest != null) { rest.transformPosition(p); rest.transformDirection(n); } light.sample(p.x, p.y, p.z, n.x, n.y, n.z, l); float s = star == null ? 0 : light.sees(p.x + n.x * 0.05f, p.y + n.y * 0.05f, p.z + n.z * 0.05f, star.x(), star.y(), star.z(), star.dx());
            out.putFloat(x).putFloat(y).putFloat(z).putShort((short) Math.round(q.uv[8 * i + 2 * k] * 4096)).putShort((short) Math.round(q.uv[8 * i + 2 * k + 1] * 4096)).putShort(q.skin[i]).putShort(q.glow[i]).put((byte) Math.round(nx * 127)).put((byte) Math.round(ny * 127)).put((byte) Math.round(nz * 127)).put((byte) Math.round(q.tone[i] * 100)).put(u(l[0])).put(u(l[1])).put(u(rest == null ? l[2] : 1)).put(u(s)); }
    }
    private static byte u(float f) { return (byte) Math.round(Math.clamp(f, 0, 1) * 255); }

    /** For a look inside: {@code CUT="x 3"} takes away all that lies beyond x = 3, {@code CUT="-z 0"} all that lies before z = 0. */
    private static final String[] CUT = System.getenv("CUT") == null ? null : System.getenv("CUT").split(" ");
    private static boolean cut(int x, int y, int z) { if (CUT == null) return false; int v = CUT[0].endsWith("x") ? x : CUT[0].endsWith("y") ? y : z, n = Integer.parseInt(CUT[1]); return CUT[0].startsWith("-") ? v < n : v > n; }
    private static void export(Work w, int layout, Path file, double part) throws IOException {
        var d = w.draw(layout); Files.createDirectories(file.toAbsolutePath().getParent()); out.clear(); Drawing.Spot star = d.spots.stream().filter(s -> s.kind().equals("star")).findFirst().orElse(null); int total = d.cells(), left = (int) Math.round(total * part); var take = new int[d.zones.size()]; for (int i = 0; i < take.length; i++) { take[i] = Math.min(left, d.zones.get(i).cells().size()); left -= take[i]; }
        var cells = new ArrayList<Cells>(); for (var z : d.zones) cells.add(z.cells()); var whole = Cells.grid(cells, i -> take[i]); Grid closed = (x, y, z) -> cut(x, y, z) ? Grid.AIR : whole.at(x, y, z); Grid open = (x, y, z) -> cut(x, y, z) ? Grid.AIR : d.opens.contains(LongMap.key(x, y, z)) ? Grid.THIN : closed.at(x, y, z); int window = Skins.of("window"); var j = new StringBuilder("{\"id\":\"" + w.id() + "\",\"blocks\":" + total + ",\"still\":["); int quads = 0;
        // the building closed, and with the blocks gone that make way
        for (int s = 0; s < (d.opens.isEmpty() || part < 1 ? 1 : 2); s++) { var grid = s == 0 ? closed : open; var light = new Light(d, grid); var air = light.outside(); var skin = new Skin(grid); var q = new Quads(); for (int z = 0; z < take.length; z++) { var c = cells.get(z); for (int i = 0; i < take[z]; i++) { int v = grid.at(c.x[i], c.y[i], c.z[i]); if (v >= 0) for (int f = 0; f < 6; f++) { int[] o = Kind.OUT[f]; if (light.reached(air, c.x[i] + o[0], c.y[i] + o[1], c.z[i] + o[2])) skin.face(c.x[i], c.y[i], c.z[i], f, v, q, null); } } }
            int first = out.position() / (SIZE * 4), solid = 0; for (int k = 0; k < 2; k++) { for (int i = 0; i < q.count; i++) if (q.skin[i] == window == (k == 1)) vertices(q, i, light, star, null); if (k == 0) solid = out.position() / (SIZE * 4) - first; } j.append(s == 0 ? "" : ",").append("[" + first + "," + solid + "," + (q.count - solid) + "]"); quads = Math.max(quads, q.count); }
        var light = new Light(d, open); j.append("],\"joints\":["); int parts = 0; var rest = new ArrayList<org.joml.Matrix4f>();
        for (var q : d.joints) { rest.add(q.parent() < 0 ? q.rest() : new org.joml.Matrix4f(rest.get(q.parent())).mul(q.rest())); int first = out.position() / (SIZE * 4); var at = rest.getLast(); boolean gone = cut((int) Math.floor(at.m30()), (int) Math.floor(at.m31()), (int) Math.floor(at.m32())); for (int i = 0; i < q.quads().count; i++) vertices(q.quads(), i, light, star, at); j.append(q.index() == 0 ? "" : ",").append("{\"id\":\"" + q.id() + "\",\"zone\":" + q.zone() + ",\"first\":" + first + ",\"count\":" + (gone ? 0 : q.quads().count) + "}"); parts += q.quads().count; }
        j.append("],\"swarms\":["); int n = 0; for (var q : d.swarms) { int first = out.position() / (SIZE * 4); for (int i = 0; i < q.quads().count; i++) vertices(q.quads(), i, light, null, new org.joml.Matrix4f().translation(0, 300, 0)); j.append(n++ == 0 ? "" : ",").append("{\"first\":" + first + ",\"count\":" + q.quads().count + ",\"to\":[" + q.tx() + "," + q.ty() + "," + q.tz() + "],\"joint\":" + q.joint() + ",\"pivot\":" + q.pivot() + ",\"aimed\":" + q.aimed() + ",\"at\":" + Arrays.toString(q.places()) + "}"); }
        j.append("],\"spots\":["); n = 0; for (var s : d.spots) j.append(n++ == 0 ? "" : ",").append("{\"kind\":\"" + s.kind() + "\",\"at\":[" + s.x() + "," + s.y() + "," + s.z() + "],\"to\":[" + s.dx() + "," + s.dy() + "," + s.dz() + "]}"); j.append("],\"dug\":["); n = 0; for (var c : cells) for (int i = 0; i < c.size(); i++) if (c.y[i] == -1 && !cut(c.x[i], -1, c.z[i])) j.append(n++ == 0 ? "" : ",").append(c.x[i]).append(",").append(c.z[i]); for (var r : d.rooms) if (r.y0() < 0) for (int x = r.x0(); x <= r.x1(); x++) for (int y = r.z0(); y <= r.z1(); y++) if (!cut(x, -1, y)) j.append(n++ == 0 ? "" : ",").append(x).append(",").append(y);
        j.append("],\"channels\":["); n = 0; if (w.plant(layout) != null) for (var s : w.plant(layout).channels()) j.append(n++ == 0 ? "" : ",").append("\"" + s.id() + "\""); j.append("],\"skins\":["); n = 0; for (var s : Skins.all()) j.append(n++ == 0 ? "" : ",").append("\"" + s + "\""); j.append("]}");
        Files.writeString(Path.of(file + ".json"), j); out.flip(); try (var c = Files.newByteChannel(Path.of(file + ".mesh"), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) { c.write(out); } System.out.printf("%s: %d blocks, %d faces standing, %d moving in %d parts, %d make way, unfolds in %.1f s%n", file.getFileName(), total, quads, parts, d.joints.size(), d.opens.size(), w.unfold(layout));
    }

    /** The star for stretches of the run, {@code FROM:TO:HZ,...}: the list of moments, and a file for each. A block: middle in 1/256, edge in 1/4096, colour. */
    private static void star(Work w, ByteBuffer b, int ticks, int nc, int nj, Path file, String spans) throws IOException {
        var at = new ArrayList<Double>(); for (var e : spans.split(",")) { var q = e.split(":"); double from = Double.parseDouble(q[0]), to = Double.parseDouble(q[1]), hz = Double.parseDouble(q[2]); for (int i = 0; i <= (to - from) * hz; i++) at.add(from + i / hz); }
        int n = at.size(), row = 12 + 2 * nc + 12 * nj; var s = new com.miophas.atlas.engine.star.Star(); var head = ByteBuffer.allocate(4 * n).order(ByteOrder.LITTLE_ENDIAN); int most = 0; long nanos = 0; var dir = Path.of(file + ".stars"); Files.createDirectories(dir);
        for (int i = 0; i < n; i++) { double t = at.get(i), x = Math.clamp(t * 20, 0, ticks - 1.001); int k = (int) x; float u = (float) (x - k); java.util.function.IntUnaryOperator o = q -> 16 + 4 * (k * row + 12 + q); float[] v = new float[13]; for (int q = 0; q < 13; q++) v[q] = b.getFloat(o.applyAsInt(q)) * (1 - u) + b.getFloat(o.applyAsInt(q) + 4 * row) * u;
            long from = System.nanoTime(); s.build(new com.miophas.atlas.engine.star.Star.State(v[3] * Helios.RADIUS, v[4], v[5], v[10], t, v[11]), 0.5f); nanos += System.nanoTime() - from; var d = ByteBuffer.allocate(s.count * 12).order(ByteOrder.LITTLE_ENDIAN); for (int q = 0; q < s.count; q++) d.putShort((short) (s.x[q] * 256)).putShort((short) (s.y[q] * 256)).putShort((short) (s.z[q] * 256)).putShort((short) Math.min(32767, s.size[q] * 4096)).put((byte) (s.colour[q] >> 16)).put((byte) (s.colour[q] >> 8)).put((byte) s.colour[q]).put((byte) 255); Files.write(dir.resolve("" + i), d.array()); head.putFloat((float) t); most = Math.max(most, s.count); }
        Files.write(Path.of(file + ".star"), head.array()); System.out.printf("%s: %d stars, at most %d blocks, %.1f ms each%n", file.getFileName(), n, most, nanos / 1e6 / n);
    }

    /** Each tick: how far it is open, the lamp groups, the channels and their angles, twelve numbers for each part. */
    private static void run(Work w, int layout, String script, double seconds, Path file, String star) throws IOException {
        var plant = w.plant(layout); var yard = new Bench(); var d = w.draw(layout); var pose = new Pose(d); int ticks = (int) (seconds * 20), nc = plant == null ? 0 : plant.channels().size(), nj = d.joints.size(); var view = new Work.View(nc); var b = ByteBuffer.allocate(16 + ticks * 4 * (12 + 2 * nc + 12 * nj)).order(ByteOrder.LITTLE_ENDIAN); b.putInt(ticks).putInt(nc).putInt(nj).putInt(0); float[] m = new float[16];
        if (plant instanceof com.miophas.atlas.engine.plant.FactoryPlant f) { var g = new Goods(); for (var i : new String[]{"iron_ore", "copper_ore", "redstone", "log"}) g.all.put(i, 100_000L); f.store = g; f.shop.add(new com.miophas.atlas.engine.plan.Planner(Goods::making, 10_000).plan("machine", 400, g.all())); }
        if (plant instanceof com.miophas.atlas.engine.plant.SwitchPlant s) yard.yard = s; var acts = Script.of(script, plant, yard); String last = ""; double full = w.unfold(layout);
        for (int t = 0; t < ticks; t++) {
            acts.accept(t / 20.0); view.open = Math.clamp(view.open + ((yard.open != null ? yard.open : plant != null && plant.opens()) ? 0.05 : -0.05), 0, full); yard.ready = view.open >= full; yard.outside(); yard.water(); if (plant instanceof com.miophas.atlas.engine.plant.DamPlant p) p.draw(yard.drawn * 0.05); if (plant != null) { plant.step(yard); plant.read(view.value); } for (int i = 0; i < nc; i++) view.angle[i] += view.value[i] * 0.05; view.clock = t / 20.0; yard.turn(t); view.sun = yard.sun(); view.daylight = (float) yard.light;
            if (plant != null && !plant.phase().equals(last)) { last = plant.phase(); System.out.printf("%.1f %s  ", t / 20.0, last); }
            for (int i = 0; i < 8; i++) pose.glow(i, 0); w.pose(layout, view, pose); pose.solve(); b.putFloat((float) view.open).putFloat(view.sun[0]).putFloat(view.sun[1]).putFloat(view.sun[2]); for (int i = 0; i < 8; i++) b.putFloat(pose.glow(i)); for (float f : view.value) b.putFloat(f); for (double f : view.angle) b.putFloat((float) f);
            for (int i = 0; i < nj; i++) { pose.place(i).get(m); for (int k = 0; k < 4; k++) b.putFloat(m[4 * k]).putFloat(m[4 * k + 1]).putFloat(m[4 * k + 2]); }
        }
        Files.write(Path.of(file + ".run"), b.array()); if (star != null) star(w, b, ticks, nc, nj, file, star); System.out.printf("%n%s: %d ticks%n", file.getFileName(), ticks);
    }
}
