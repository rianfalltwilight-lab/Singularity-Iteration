// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.engine.draw.Mesh;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

/** One mesh on the graphics card, of corners that {@link Mesh} wrote. Only for the thread that draws. */
final class Gpu implements AutoCloseable {
    private static ByteBuffer room = ByteBuffer.allocateDirect(1 << 20).order(ByteOrder.nativeOrder());
    /** A place for one mesh to be written in by the thread that draws; what was in it is lost. */
    static ByteBuffer room(int bytes) { if (room.capacity() < bytes) room = ByteBuffer.allocateDirect(Math.max(bytes, room.capacity() * 2)).order(ByteOrder.nativeOrder()); return room.clear(); }

    private VertexBuffer buffer; private int faces; private final boolean block, often;
    Gpu(boolean block, boolean often) { this.block = block; this.often = often; }
    int faces() { return faces; }
    /** Takes what lies in {@code b} up to its place. */
    void upload(ByteBuffer b) {
        int size = b.position(), one = block ? Mesh.BLOCK : Mesh.PLAIN; faces = size / one; if (faces == 0) return; if (buffer == null) buffer = new VertexBuffer(often ? VertexBuffer.Usage.DYNAMIC : VertexBuffer.Usage.STATIC);
        try (var own = new ByteBufferBuilder(size)) { long p = own.reserve(size); if (b.isDirect()) MemoryUtil.memCopy(MemoryUtil.memAddress(b, 0), p, size); else MemoryUtil.memByteBuffer(p, size).order(ByteOrder.nativeOrder()).put(b.duplicate().flip()); var mode = VertexFormat.Mode.QUADS; int n = faces * 4;
            buffer.bind(); buffer.upload(new MeshData(own.build(), new MeshData.DrawState(block ? DefaultVertexFormat.BLOCK : DefaultVertexFormat.POSITION_COLOR, n, mode.indexCount(n), mode, VertexFormat.IndexType.least(n)))); VertexBuffer.unbind(); }
    }
    /** Draws all of it, or the pieces {@code {first, count, ...}} of it. {@code x y z}: from the viewer to the zero of the mesh. */
    void draw(ShaderInstance s, Matrix4f view, Matrix4f projection, float x, float y, float z, int[] pieces, int n) {
        if (faces == 0 || buffer == null) return; buffer.bind();
        if (s.CHUNK_OFFSET != null) s.CHUNK_OFFSET.set(x, y, z); else view = new Matrix4f(view).translate(x, y, z); s.setDefaultUniforms(VertexFormat.Mode.QUADS, view, projection, Minecraft.getInstance().getWindow()); s.apply();
        if (pieces == null) buffer.draw(); else { var type = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).type(); for (int i = 0; i < n; i += 2) GlStateManager._drawElements(4, pieces[i + 1] * 6, type.asGLType, (long) pieces[i] * 6 * type.bytes); }
        s.clear(); if (s.CHUNK_OFFSET != null) s.CHUNK_OFFSET.set(0f, 0f, 0f); VertexBuffer.unbind();
    }
    @Override public void close() { if (buffer != null) buffer.close(); buffer = null; faces = 0; }

    /** Draws something in the way of the solid blocks of the game, so that fog, light and other shaders treat it as such. */
    static void solid(Runnable what) { RenderType.solid().setupRenderState(); what.run(); RenderType.solid().clearRenderState(); }
}
