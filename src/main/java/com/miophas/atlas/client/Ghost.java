// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.engine.build.Sheet;
import com.miophas.atlas.engine.draw.Mesh;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.engine.geom.LongMap;
import com.miophas.atlas.world.Plans;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What is still missing, drawn into the world: pale where a block has to come, red where a wrong one stands. It looks at a part of the plan in each picture, so a large building costs no more than a small one. */
final class Ghost {
    private static final int EACH = 1500; private static final byte FREE = 1, RIGHT = 2, WRONG = 3;
    private final Scene scene; private final Gpu mesh = new Gpu(false, false); private byte[] state; private int at, changes, drawn = -1; private CompletableFuture<ByteBuffer> work; boolean on;
    int missing, wrong; private int m, w, section;
    Ghost(Scene s) { scene = s; }
    void close() { mesh.close(); }
    void draw(ClientLevel level, float x, float y, float z, Matrix4f view, Matrix4f projection, float[] eye) {
        if (!on) { if (state != null) { state = null; mesh.close(); drawn = -1; at = m = w = missing = wrong = 0; } return; } var s = scene.entry.sheet(); if (state == null) { state = new byte[s.size()]; at = 0; } var core = scene.core;
        for (int n = 0; n < EACH; n++) { if (at >= s.size()) { missing = m; wrong = w; m = w = at = 0; if (changes != drawn && work == null) { drawn = changes; var now = state.clone(); work = CompletableFuture.supplyAsync(() -> build(s, now)); } break; }
            var p = core.place(s.x[at], s.y[at], s.z[at]); byte v; if (!level.isLoaded(p)) v = RIGHT; else { var b = level.getBlockState(p); v = !asked(s, at) || Plans.right(Kind.ALL[s.what[at] & 255], b, p.equals(core.getBlockPos())) ? RIGHT : b.canBeReplaced() ? FREE : WRONG; } if (v == FREE) m++; if (v == WRONG) w++; if (state[at] != v) { state[at] = v; changes++; } at++; }
        if (work != null && work.isDone()) { try { mesh.upload(work.join()); } catch (RuntimeException e) { Scenes.LOG.error("The outline of a building could not be made", e); } work = null; }
        var shader = GameRenderer.getPositionColorShader(); if (shader == null || mesh.faces() == 0) return; RenderSystem.enableDepthTest(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.depthMask(false); RenderSystem.disableCull(); mesh.draw(shader, view, projection, x, y, z, null, 0); RenderSystem.enableCull(); RenderSystem.depthMask(true); RenderSystem.disableBlend();
    }
    /** Whether the player wants the part of the building in which this block lies. */
    private boolean asked(Sheet s, int i) { if (scene.core.pulse == null) return true; while (i >= s.sections.get(section).to()) section++; while (i < s.sections.get(section).from()) section--; return (scene.core.pulse.asked() >> section & 1) != 0; }
    private ByteBuffer build(Sheet s, byte[] v) {
        var map = new LongMap(); for (int i = 0; i < v.length; i++) map.put(LongMap.key(s.x[i], s.y[i], s.z[i]), v[i]); var out = ByteBuffer.allocateDirect(1 << 16).order(ByteOrder.nativeOrder()); var p = new Vector3f(); float e = 0.03f;
        for (int i = 0; i < v.length; i++) { if (v[i] == RIGHT) continue; for (int f = 0; f < 6; f++) { int[] o = Kind.OUT[f]; if (map.get(LongMap.key(s.x[i] + o[0], s.y[i] + o[1], s.z[i] + o[2])) == v[i]) continue; if (out.remaining() < Mesh.PLAIN) { var b = ByteBuffer.allocateDirect(out.capacity() * 2).order(ByteOrder.nativeOrder()); out.flip(); b.put(out); out = b; }
            // a flat face, turned with the building; its corners are those of the block on this side
            int a = f >> 1; for (int k = 0; k < 4; k++) { float u = (k == 1 || k == 2) ? 1 - e : e, t = k >= 2 ? 1 - e : e; float in = v[i] == WRONG ? -e : e, side = (f & 1) == 1 ? 1 - in : in; p.set(s.x[i] + (a == 2 ? side : u), s.y[i] + (a == 0 ? side : a == 1 ? t : u), s.z[i] + (a == 1 ? side : t)); scene.turn.transformPosition(p); Mesh.plain(out, out.position(), p.x, p.y, p.z, Mesh.tint(v[i] == WRONG ? 0xE0503A : 0xC8D6E4, Mesh.shade(o[0], o[1], o[2]), v[i] == WRONG ? 150 : 74)); out.position(out.position() + 16); } } }
        return out;
    }
}
