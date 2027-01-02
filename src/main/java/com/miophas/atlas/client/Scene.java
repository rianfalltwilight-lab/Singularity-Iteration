// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.engine.draw.Drone;
import com.miophas.atlas.engine.draw.Glare;
import com.miophas.atlas.engine.draw.Mesh;
import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.geom.LongMap;
import com.miophas.atlas.engine.geom.Quads;
import com.miophas.atlas.engine.geom.Skins;
import com.miophas.atlas.engine.plant.Channel;
import com.miophas.atlas.engine.star.Star;
import com.miophas.atlas.engine.works.Helios;
import com.miophas.atlas.engine.works.Pose;
import com.miophas.atlas.engine.works.Work;
import com.miophas.atlas.world.CoreEntity;
import com.miophas.atlas.world.Plans;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The picture of one building: everything that is not a block any more. A part that stands still lies in one mesh on the graphics card together with all others
 * that do; a part that moves is written anew for each picture. Which is which is seen from the parts themselves, so a part that stops is taken over within a
 * quarter of a second and nothing has to know in advance what moves when.
 */
final class Scene {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> { var t = new Thread(r, "Atlas pictures"); t.setDaemon(true); t.setPriority(3); return t; });
    /** How far off, seen from the eye, a part may be drawn from where it is: about three dots on a screen. */
    private static final float SLACK = 0.004f;
    /** Ticks for which the parts stay after the blocks are back: the blocks come into the picture a moment later. */
    private static final int LINGER = 12;

    final CoreEntity core; final Plans.Entry entry; final int quarters; private final Pose pose; final Work.View view; private final List<Channel> channels; final Matrix4f turn; final AABB box, inner; final Voices voices; private boolean closed;
    private final int parts, joints; private final Quads[] quads; private final Matrix4f[] now, before, baked; private final int[][] light; private final int[] first; private final int[] zone; private final float[] reach; private final boolean[] exact, shines;
    private final Gpu still = new Gpu(true, false), moving = new Gpu(true, true), body = new Gpu(false, true), glare = new Gpu(false, false); private int[] pieces = new int[64]; private CompletableFuture<Baked> bake; private double baking, seen, lastWay = -99, count; private int frame, bakes, drawn; private boolean any, fresh = true, dark; private ByteBuffer spare;
    private final Star star; private final Drawing.Spot sun; private CompletableFuture<ByteBuffer> shining, walls; private ByteBuffer starRoom; private double shone; final Ghost ghost;
    private float[] drone; private final Matrix4f m = new Matrix4f(); private final float[] glow = new float[8];

    private record Baked(ByteBuffer out, Matrix4f[] at, int[] first, int[][] light) { }

    Scene(CoreEntity core) {
        this.core = core; entry = core.entry(); quarters = core.quarters(); var d = entry.drawing(); pose = new Pose(d); channels = core.plant().channels(); view = new Work.View(channels.size()); var h = entry.home(); turn = new Matrix4f().translate(0.5f, 0, 0.5f).rotateY((float) (-Math.PI / 2 * quarters)).translate(-0.5f - h.getX(), -h.getY(), -0.5f - h.getZ());
        joints = d.joints.size(); int n = joints; for (var s : d.swarms) n += s.size(); parts = n; quads = new Quads[n]; now = new Matrix4f[n]; before = new Matrix4f[n]; baked = new Matrix4f[n]; light = new int[n][]; first = new int[n]; zone = new int[n]; reach = new float[n]; exact = new boolean[n]; shines = new boolean[n]; for (int i = 0; i < n; i++) { now[i] = new Matrix4f(); before[i] = new Matrix4f(); first[i] = -1; }
        for (int i = 0; i < joints; i++) { quads[i] = d.joints.get(i).quads(); zone[i] = d.joints.get(i).zone(); } int k = joints; for (var s : d.swarms) for (int i = 0; i < s.size(); i++, k++) { quads[k] = s.quads(); zone[k] = s.zone(); } for (int i = 0; i < n; i++) { float r = 0; var q = quads[i]; for (int c = 0; c < q.count * 12; c += 3) r = Math.max(r, q.at[c] * q.at[c] + q.at[c + 1] * q.at[c + 1] + q.at[c + 2] * q.at[c + 2]); reach[i] = (float) Math.sqrt(r); for (int c = 0; c < q.count; c++) shines[i] |= q.glow[c] > 0; }
        var lo = core.place(entry.lo().getX() + h.getX(), entry.lo().getY() + h.getY(), entry.lo().getZ() + h.getZ()); var hi = core.place(entry.hi().getX() + h.getX(), entry.hi().getY() + h.getY(), entry.hi().getZ() + h.getZ()); inner = AABB.encapsulatingFullBlocks(lo, hi); double more = d.swarms.isEmpty() ? 4 : 8; sun = d.spots.stream().filter(s -> s.kind().equals("star")).findFirst().orElse(null); box = AABB.encapsulatingFullBlocks(lo, hi).inflate(more).expandTowards(0, core.work.id().equals("hermes") ? 180 : sun == null ? 24 : 40, 0); star = sun == null ? null : new Star(); ghost = new Ghost(this); voices = new Voices(this);
    }
    void close() { closed = true; voices.stop(); still.close(); moving.close(); body.close(); glare.close(); ghost.close(); }
    /** Whether it still fits the building it was made for. */
    boolean fits() { return entry == core.entry() && quarters == core.quarters(); }
    boolean closed() { return closed; }
    /** A number of the plant as a part of its most. */
    double part(String id) { var p = core.pulse; if (p == null) return 0; for (int i = 0; i < channels.size(); i++) if (channels.get(i).id().equals(id)) return Math.clamp(Math.abs(i < p.value().length ? p.value()[i] : 0) / channels.get(i).most(), 0, 1); return 0; }
    /** A number as the server last sent it, or none. */
    float sent(String id) { var p = core.pulse; if (p != null && p.value().length == channels.size()) for (int i = 0; i < channels.size(); i++) if (channels.get(i).id().equals(id)) return p.value()[i]; return Float.NaN; }
    net.minecraft.world.phys.Vec3 drone() { var o = core.getBlockPos(); var d = drone; return d == null ? o.getCenter() : new net.minecraft.world.phys.Vec3(o.getX() + d[0], o.getY() + d[1], o.getZ() + d[2]); }
    float value(String id) { for (int i = 0; i < channels.size(); i++) if (channels.get(i).id().equals(id)) return view.value[i]; return 0; }

    // ---- time
    private void step(ClientLevel level, double dt, float part) {
        var p = core.pulse; if (p == null || p.value().length != channels.size()) return; double clock = level.getGameTime() + part; view.clock += dt; double full = core.work.unfold(core.layout());
        if (p.way() != 0) lastWay = clock; any = p.way() != 0 || clock - lastWay < LINGER && lastWay > 0;
        if (p.way() == 2) { double aim = Math.clamp(p.open() + (clock - core.pulsed) * 0.05 * p.to(), 0, full); view.open = Math.abs(aim - view.open) > 0.5 || p.to() == 0 ? aim : Math.clamp(view.open + dt * p.to() + (aim - view.open) * Math.min(1, dt * 2), 0, full); } else view.open = 0;
        double ease = 1 - Math.exp(-dt * 9); for (int i = 0; i < view.value.length; i++) { float to = p.value()[i], d = to - view.value[i]; var id = channels.get(i).id(); view.value[i] = channels.get(i).kind() == Channel.Kind.STATE || Math.abs(d) > 3 ? to : id.equals("time") || id.equals("flash") ? view.value[i] + (float) Math.clamp(d, 0, dt * 1.5) : view.value[i] + (float) (d * ease); view.angle[i] += view.value[i] * dt; }
        view.sun = CoreEntity.sun(level, quarters, part); view.daylight = 1 - level.getRainLevel(part) * 0.85f;
    }
    private void place() {
        pose.reset(); core.work.pose(core.layout(), view, pose); pose.solve(); for (int i = 0; i < joints; i++) turn.mul(pose.place(i), now[i]); int k = joints; float aim = value("aim"), sx = view.sun[0], sy = view.sun[1], sz = view.sun[2];
        for (var s : entry.drawing().swarms) { var j = pose.place(s.joint()); var v = pose.place(s.pivot()); float px = v.m30(), py = v.m31(), pz = v.m32(); for (int i = 0; i < s.size(); i++, k++) { float x = s.places()[3 * i], y = s.places()[3 * i + 1], z = s.places()[3 * i + 2]; var at = now[k].set(turn).translate(x, y, z);
            if (s.aimed()) { float nx = s.tx() - x - px, ny = s.ty() - y - py, nz = s.tz() - z - pz, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz); nx = nx / l + sx; ny = ny / l + sy; nz = nz / l + sz; l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz); float yaw = (float) Math.atan2(nx, nz) * smooth(0, 0.6f, aim), tip = (float) Math.acos(Math.clamp(ny / l, -1, 1)) * smooth(0.25f, 1, aim); at.translate(px, py, pz).rotateY(yaw).rotateX(tip).translate(-px, -py, -pz); } at.mul(j); } }
    }
    private static float smooth(float a, float b, float x) { x = Math.clamp((x - a) / (b - a), 0, 1); return x * x * (3 - 2 * x); }
    /** At most how far two places of a part lie apart. */
    private static float apart(Matrix4f a, Matrix4f b, float r) { float x = a.m30() - b.m30(), y = a.m31() - b.m31(), z = a.m32() - b.m32(), d = (float) Math.sqrt(x * x + y * y + z * z), t = 0; t += sq(a.m00() - b.m00()) + sq(a.m01() - b.m01()) + sq(a.m02() - b.m02()) + sq(a.m10() - b.m10()) + sq(a.m11() - b.m11()) + sq(a.m12() - b.m12()) + sq(a.m20() - b.m20()) + sq(a.m21() - b.m21()) + sq(a.m22() - b.m22()); return d + r * (float) Math.sqrt(t); }
    private static float sq(float f) { return f * f; }

    // ---- light
    private Mesh.Light light(ClientLevel level) {
        var at = new BlockPos.MutableBlockPos(); var o = core.getBlockPos(); var known = new LongMap(); var v = sun == null ? null : turn.transformPosition(sun.x(), sun.y(), sun.z(), new Vector3f()); float power = sun == null ? 0 : shine() * 15;
        return (x, y, z, nx, ny, nz) -> { int best = 0; for (int i = 0; i < 2; i++) { float r = i == 0 ? 0.3f : 1.1f; int bx = (int) Math.floor(x + nx * r), by = (int) Math.floor(y + ny * r), bz = (int) Math.floor(z + nz * r); long key = LongMap.key(bx, by, bz); int l = known.get(key); if (l == LongMap.NONE) { at.set(o.getX() + bx, o.getY() + by, o.getZ() + bz); known.put(key, l = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, at), level.getBrightness(LightLayer.SKY, at))); } if (i == 0 && l != 0) { best = l; break; } best = Math.max(best & 0xFFFF, l & 0xFFFF) | Math.max(best >>> 16, l >>> 16) << 16; }
            if (power > 0.5f) { float dx = v.x - x, dy = v.y - y, dz = v.z - z, d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz), f = (nx * dx + ny * dy + nz * dz) / d; int s = (int) (16 * Math.min(15, power * Math.max(0, 0.25f + 0.75f * f) * 900 / (900 + d * d))); if (s > (best & 0xFFFF)) best = best & 0xFFFF0000 | s; } return best; };
    }
    /** Inside a block no light is known; such faces take a part of what the brightest one of their part has. */
    private static int[] filled(int[] l) { int b = 0, s = 0; for (int i : l) { b = Math.max(b, i & 0xFFFF); s = Math.max(s, i >>> 16); } int dark = b * 5 / 8 | s * 5 / 8 << 16; for (int i = 0; i < l.length; i++) if (l[i] == 0) l[i] = dark; return l; }
    private Baked bake(ClientLevel level, Matrix4f[] at, boolean[] rests, float[] sprites, ByteBuffer room) {
        var see = light(level); var lit = new int[parts][]; var from = new int[parts]; int n = 0; for (int i = 0; i < parts; i++) { from[i] = -1; if (at[i] == null) continue; lit[i] = filled(Mesh.light(quads[i], at[i], see)); if (rests[i]) n += quads[i].count; }
        // the room of the last mesh is used again: a garden has some twenty megabytes of it
        int need = Math.max(1, n) * Mesh.BLOCK; var out = room != null && room.capacity() >= need ? room.clear() : ByteBuffer.allocateDirect(need + need / 8).order(ByteOrder.nativeOrder()); int k = 0; var none = new float[8]; for (int i = 0; i < parts; i++) if (at[i] != null && rests[i]) { from[i] = k; k += Mesh.part(out, quads[i], at[i], sprites, lit[i], none, null); } return new Baked(out, at, from, lit);
    }

    // ---- one picture
    void draw(ClientLevel level, double dt, float part, double ex, double ey, double ez, Matrix4f view, Matrix4f projection) {
        step(level, dt, part); var o = core.getBlockPos(); float x = (float) (o.getX() - ex), y = (float) (o.getY() - ey), z = (float) (o.getZ() - ez); var eye = new float[]{-x, -y, -z}; double off = Math.sqrt(box.distanceToSqr(new net.minecraft.world.phys.Vec3(ex, ey, ez))); ghost.draw(level, x, y, z, view, projection, eye); worker(level, dt, x, y, z, view, projection, eye);
        if (!any) { still.close(); java.util.Arrays.fill(first, -1); java.util.Arrays.fill(light, null); fresh = true; bakes = 0; return; } seen += dt; count += dt; frame++; int zones = core.pulse.zones();
        for (int i = 0; i < parts; i++) { var t = before[i]; before[i] = now[i]; now[i] = t; } place(); if (fresh) { for (int i = 0; i < parts; i++) before[i].set(now[i]); fresh = false; } if (bake != null && bake.isDone()) take();
        // from the one mesh: all that is where it was when the mesh was made, as far as an eye can tell
        int pn = 0, loose = 0, wanting = 0, all = 0, which = 1; var sprites = Scenes.sprites(); float slack = SLACK; for (int i = 0; i < 8; i++) glow[i] = pose.glow(i);
        for (int i = 0; i < parts; i++) { exact[i] = false; if ((zones >> zone[i] & 1) == 0) continue; var w = now[i]; float d = Math.max(0.5f, (float) Math.sqrt(sq(w.m30() + x) + sq(w.m31() + y) + sq(w.m32() + z)) - reach[i]), may = d * slack, gone = first[i] < 0 ? 1e9f : apart(w, baked[i], reach[i]); boolean shines = this.shines[i]; all += quads[i].count;
            if (gone <= may && !shines) { exact[i] = true; if (pn > 0 && pieces[pn - 2] + pieces[pn - 1] == first[i]) pieces[pn - 1] += quads[i].count; else { if (pn + 2 > pieces.length) pieces = java.util.Arrays.copyOf(pieces, pn * 2); pieces[pn++] = first[i]; pieces[pn++] = quads[i].count; } }
            else { which = which * 31 + i; loose += quads[i].count; if (!shines && dt > 0 && apart(w, before[i], reach[i]) / dt * 0.3 < may) wanting += quads[i].count; } }
        // a new mesh is worth its while when a good part of the picture could lie in it. Single parts that creep, as mirrors after the sun, go on being drawn by themselves. The first ones come soon: the blocks have only just made way, and light reaches the parts only now
        double since = count - baking; if (bake == null && seen > 0 && (bakes == 0 || bakes < 3 && since > 0.15 || wanting > Math.max(400, all / 12) && since > 0.25 || loose > 0 && since > 0.5 && this.view.open < core.work.unfold(core.layout()) || wanting > 0 && since > 4 || since > 10)) { var at = new Matrix4f[parts]; var rests = new boolean[parts]; for (int i = 0; i < parts; i++) if ((zones >> zone[i] & 1) != 0) { at[i] = new Matrix4f(now[i]); rests[i] = !shines[i] && apart(now[i], before[i], reach[i]) < 0.02f; } baking = count; bakes++; var room = spare; spare = null; bake = CompletableFuture.supplyAsync(() -> bake(level, at, rests, sprites, room), WORK); }
        // all that moves; from far away not in every picture
        int every = off > 160 ? 4 : off > 90 ? 2 : 1; if (frame % every == 0 || moving.faces() == 0 || which != drawn) { drawn = which; var b = Gpu.room(Math.max(1, loose) * Mesh.BLOCK); for (int i = 0; i < parts; i++) if (!exact[i] && (zones >> zone[i] & 1) != 0 && light[i] != null) Mesh.part(b, quads[i], now[i], sprites, light[i], glow, eye); moving.upload(b); }
        final int pieceCount = pn; Gpu.solid(() -> { var s = RenderSystem.getShader(); if (pieceCount > 0) still.draw(s, view, projection, x, y, z, pieces, pieceCount); moving.draw(s, view, projection, x, y, z, null, 0); });
        if (star != null) star(dt, off, x, y, z, view, projection, eye);
    }
    private void take() { try { var b = bake.join(); boolean same = true; for (int i = 0; i < parts && same; i++) same = b.first[i] == first[i] && (b.first[i] < 0 || java.util.Arrays.equals(b.light[i], light[i]) && apart(b.at[i], baked[i], reach[i]) < 1e-3f); if (!same) still.upload(b.out); for (int i = 0; i < parts; i++) { first[i] = b.first[i]; baked[i] = b.at[i]; if (b.light[i] != null) light[i] = b.light[i]; } spare = b.out; } catch (RuntimeException e) { Scenes.LOG.error("A picture of {} could not be made", core.work.id(), e); } bake = null; }

    // ---- the star
    /** Its light, 0 to about 1.5; for a moment after the ignition much more. */
    private float shine() { float r = value("radius"), t = value("temp"), f = value("flash"); return Math.min(1.3f, r * r * 1.05f) * (float) Math.pow(Math.min(1.2, t), 2) + (f < 3 && r > 0.02f ? 2.6f * (1 - f / 3) : 0); }
    private static final float[][] HUE = {{0.55f, 0.10f, 0.02f}, {1, 0.42f, 0.12f}, {1, 0.70f, 0.36f}, {1, 0.84f, 0.62f}, {1, 0.95f, 0.86f}};
    private static float[] hue(double t) { double x = Math.clamp(t * 3.1, 0, 3.99); int i = (int) x; float u = (float) (x - i); var o = new float[3]; for (int k = 0; k < 3; k++) o[k] = HUE[i][k] + (HUE[i + 1][k] - HUE[i][k]) * u; return o; }
    private void star(double dt, double off, float x, float y, float z, Matrix4f view, Matrix4f projection, float[] eye) {
        float r = value("radius") * Helios.RADIUS, temp = value("temp"), gas = value("gas"), flash = value("flash"), power = shine(); var mid = turn.transformPosition(sun.x(), sun.y(), sun.z(), new Vector3f()); float mx = x + mid.x, my = y + mid.y, mz = z + mid.z; shone += dt;
        if (walls == null && !dark && power > 0.01f) walls = CompletableFuture.supplyAsync(() -> { var b = Glare.of(entry.drawing(), sun, turn, 24, 72, 0.02f); return b.position(b.limit()); }, WORK); if (walls != null && walls.isDone()) { try { glare.upload(walls.join()); } catch (RuntimeException e) { Scenes.LOG.error("The light of a star could not be made", e); } walls = null; dark = true; }
        if (shining != null && shining.isDone()) { try { body.upload(shining.join()); } catch (RuntimeException e) { Scenes.LOG.error("A star could not be made", e); } shining = null; }
        if (shining == null && shone > (off > 120 ? 0.1 : 0.05) && gas > 0.005f) { shone = 0; var s = new Star.State(r, temp, gas, flash, this.view.clock, value("field")); float h = off > 200 ? 2 : off > 90 ? 1 : 0.5f; var e = new float[]{-mx, -my, -mz}; shining = CompletableFuture.supplyAsync(() -> { star.build(s, h); int need = star.count * 3 * Mesh.PLAIN + 64; if (starRoom == null || starRoom.capacity() < need) starRoom = ByteBuffer.allocateDirect(need * 5 / 4).order(ByteOrder.nativeOrder()); starRoom.clear(); for (int i = 0; i < star.count; i++) Mesh.cube(starRoom, star.x[i], star.y[i], star.z[i], star.size[i], star.colour[i], e); return starRoom; }, WORK); }
        if (gas <= 0.005f && power < 0.01f) return; var s = GameRenderer.getPositionColorShader(); if (s == null) return;
        RenderSystem.enableDepthTest(); RenderSystem.disableBlend(); if (gas > 0.005f) body.draw(s, view, projection, mx, my, mz, null, 0); if (power < 0.01f) return;
        var c = hue(temp + (flash < 3 ? 0.3 * (1 - flash / 3) : 0)); RenderSystem.enableBlend(); RenderSystem.blendFunc(770, 1); RenderSystem.depthMask(false); RenderSystem.enablePolygonOffset(); RenderSystem.polygonOffset(-1, -4); float g = Math.min(1.5f, power) * 0.62f; RenderSystem.setShaderColor(c[0] * g, c[1] * g, c[2] * g, 1); glare.draw(s, view, projection, x, y, z, null, 0); RenderSystem.polygonOffset(0, 0); RenderSystem.disablePolygonOffset(); RenderSystem.disableCull();
        // the glow around it: rings that fade, seen from wherever one stands
        float far = Math.max(8, r * 3.4f), core = r * 0.96f / far, amount = Math.min(1.6f, power) * 0.64f; var b = Gpu.room(16 * 48 * Mesh.PLAIN); var right = new Vector3f(view.m00(), view.m10(), view.m20()); var up = new Vector3f(view.m01(), view.m11(), view.m21()); int rings = 16;
        for (int i = 0; i < rings; i++) for (int k = 0; k < 48; k++) { double a0 = k * Math.PI / 24, a1 = (k + 1) * Math.PI / 24; float r0 = (float) i / rings, r1 = (float) (i + 1) / rings; halo(b, right, up, a0, r0, far, core, amount); halo(b, right, up, a0, r1, far, core, amount); halo(b, right, up, a1, r1, far, core, amount); halo(b, right, up, a1, r0, far, core, amount); }
        RenderSystem.setShaderColor(c[0], c[1], c[2], 1); Scenes.scratch.upload(b); Scenes.scratch.draw(s, view, projection, mx, my, mz, null, 0); RenderSystem.setShaderColor(1, 1, 1, 1); RenderSystem.enableCull(); RenderSystem.depthMask(true); RenderSystem.defaultBlendFunc(); RenderSystem.disableBlend();
    }
    private static void halo(ByteBuffer b, Vector3f right, Vector3f up, double a, float d, float far, float core, float amount) { float r = Math.max(0, d - core) / (1 - core), q = Math.max(0, 1 - r), g = Math.min(1, ((float) Math.pow(q, 3.2) * 0.55f + (float) Math.pow(q, 11) * 0.5f) * amount); int p = b.position(), v = (int) (g * 255); float x = (float) Math.cos(a) * d * far, y = (float) Math.sin(a) * d * far; Mesh.plain(b, p, right.x * x + up.x * y, right.y * x + up.y * y, right.z * x + up.z * y, 255 << 24 | v << 16 | v << 8 | v); b.position(p + 16); }

    // ---- the worker at the site
    private void worker(ClientLevel level, double dt, float x, float y, float z, Matrix4f view, Matrix4f projection, float[] eye) {
        var p = core.pulse; if (p == null || p.site() == Long.MIN_VALUE || level.getGameTime() - core.pulsed > 40) { drone = null; return; } var at = turn.transformPosition(LongMap.x(p.site()) + 0.5f, LongMap.y(p.site()) + 0.5f, LongMap.z(p.site()) + 0.5f, new Vector3f());
        if (drone == null) drone = new float[]{at.x, at.y + 6, at.z, 0, 0}; float ease = (float) (1 - Math.exp(-dt * 5)), dx = (at.x - drone[0]) * ease, dy = (at.y + 1.9f - drone[1]) * ease, dz = (at.z - drone[2]) * ease; drone[0] += dx; drone[1] += dy; drone[2] += dz; float s = dt <= 0 ? 0 : (float) (1 / dt); drone[3] += (Math.clamp(dz * s * 0.03f, -0.4f, 0.4f) - drone[3]) * ease; drone[4] += (Math.clamp(-dx * s * 0.03f, -0.4f, 0.4f) - drone[4]) * ease;
        var sprites = Scenes.sprites(); var here = core.getBlockPos().offset((int) Math.floor(drone[0]), (int) Math.floor(drone[1]), (int) Math.floor(drone[2])); int l = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, here), level.getBrightness(LightLayer.SKY, here)); var lit = new int[Drone.BODY.count]; java.util.Arrays.fill(lit, l); java.util.Arrays.fill(glow, 1); var b = Gpu.room(4096 * Mesh.BLOCK); double t = level.getGameTime() * 0.05 + this.view.clock;
        m.translation(drone[0], drone[1] + 0.05f * (float) Math.sin(t * 2.2), drone[2]).rotateX(drone[3]).rotateZ(drone[4]); Mesh.part(b, Drone.BODY, m, sprites, lit, glow, eye); var r = new Matrix4f(); for (int i = 0; i < 4; i++) { r.set(m).translate(Drone.AT[3 * i], Drone.AT[3 * i + 1], Drone.AT[3 * i + 2]).rotateY((float) (t * 31 * ((i ^ i >> 1) % 2 == 0 ? 1 : -1))); Mesh.part(b, Drone.ROTOR, r, sprites, lit, glow, null); }
        Scenes.worker.upload(b); Gpu.solid(() -> Scenes.worker.draw(RenderSystem.getShader(), view, projection, x, y, z, null, 0));
        // the place it works on, and the light it works by
        b = Gpu.room(64 * Mesh.PLAIN); float e = 0.03f, h = 0.52f; for (int i = 0; i < 4; i++) { float u = (i & 1) * 2 - 1, v = (i >> 1) * 2 - 1; Mesh.box(b, at.x - h, at.y + u * h - e, at.z + v * h - e, at.x + h, at.y + u * h + e, at.z + v * h + e, 0xFFB040, 255, null); Mesh.box(b, at.x + u * h - e, at.y - h, at.z + v * h - e, at.x + u * h + e, at.y + h, at.z + v * h + e, 0xFFB040, 255, null); Mesh.box(b, at.x + u * h - e, at.y + v * h - e, at.z - h, at.x + u * h + e, at.y + v * h + e, at.z + h, 0xFFB040, 255, null); }
        var shader = GameRenderer.getPositionColorShader(); if (shader != null) { RenderSystem.enableDepthTest(); Scenes.scratch.upload(b); Scenes.scratch.draw(shader, view, projection, x, y, z, null, 0); }
    }
}
