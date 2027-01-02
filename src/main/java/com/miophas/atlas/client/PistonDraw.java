// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.engine.draw.Mesh;
import com.miophas.atlas.engine.geom.Drawing;
import com.miophas.atlas.engine.plant.Channel;
import com.miophas.atlas.engine.works.Pose;
import com.miophas.atlas.engine.works.Work;
import com.miophas.atlas.engine.works.Works;
import com.miophas.atlas.world.ModuleBlock;
import com.miophas.atlas.world.PistonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The two pistons behind the window. Small and many: they go with the other things of their kind in the game's own way. */
final class PistonDraw implements BlockEntityRenderer<PistonEntity> {
    private static final Work WORK = Works.of("piston"); private static final Drawing D = WORK.draw(0); private static final List<Channel> CHANNELS = WORK.plant(0).channels(); private static final Pose POSE = new Pose(D);
    private static final class Seen { final Work.View view = new Work.View(CHANNELS.size()); long last = System.nanoTime(); }
    @Override public void render(PistonEntity e, float part, PoseStack at, MultiBufferSource to, int light, int overlay) {
        var p = e.pulse; var s = e.scene instanceof Seen x ? x : null; if (s == null) e.scene = s = new Seen(); long now = System.nanoTime(); double dt = Minecraft.getInstance().isPaused() ? 0 : Math.min(0.1, (now - s.last) / 1e9); s.last = now; var v = s.view;
        if (p != null && p.value().length == v.value.length) for (int i = 0; i < v.value.length; i++) { v.value[i] += CHANNELS.get(i).kind() == Channel.Kind.STATE ? p.value()[i] - v.value[i] : (p.value()[i] - v.value[i]) * (float) (1 - Math.exp(-dt * 8)); v.angle[i] += v.value[i] * dt; }
        POSE.reset(); WORK.pose(0, v, POSE); POSE.solve(); int side = e.getBlockState().getValue(ModuleBlock.SIDE); var turn = new Matrix4f().translate(0.5f, 0.5f, 0.5f); switch (side) { case 0 -> turn.rotateX((float) -Math.PI / 2); case 1 -> turn.rotateX((float) Math.PI / 2); case 3 -> turn.rotateY((float) Math.PI); case 4 -> turn.rotateY((float) Math.PI / 2); case 5 -> turn.rotateY((float) -Math.PI / 2); default -> { } } turn.translate(-0.5f, -0.5f, -0.5f);
        // the window looks out of the front; the light that falls in is that of the place before it
        var level = e.getLevel(); if (level != null) light = net.minecraft.client.renderer.LevelRenderer.getLightColor(level, e.getBlockPos().relative(Direction.from3DDataValue(side))); var out = to.getBuffer(RenderType.solid()); var sprites = Scenes.sprites(); var q = new Vector3f(); var n = new Vector3f(); var m = new Matrix4f(); var place = at.last().pose();
        for (var j : D.joints) { turn.mul(POSE.place(j.index()), m); if (Math.abs(m.determinant3x3()) < 1e-9f) continue; var f = j.quads(); for (int i = 0; i < f.count; i++) { m.transformDirection(f.way[3 * i], f.way[3 * i + 1], f.way[3 * i + 2], n).normalize(); float g = f.glow[i] > 0 ? Math.min(1, POSE.glow(f.glow[i])) : 0, t = f.tone[i] * (g + (1 - g) * Mesh.shade(n.x, n.y, n.z)); int c = Math.clamp((int) (t * 255), 0, 255), l = (light & 0xFFFF) + (int) ((240 - (light & 0xFFFF)) * g) | (light >>> 16) + (int) ((240 - (light >>> 16)) * g) << 16, a = 4 * f.skin[i];
            for (int k = 0; k < 4; k++) { m.transformPosition(f.at[12 * i + 3 * k], f.at[12 * i + 3 * k + 1], f.at[12 * i + 3 * k + 2], q); out.addVertex(place, q.x, q.y, q.z).setColor(c, c, c, 255).setUv(sprites[a] + (sprites[a + 2] - sprites[a]) * f.uv[8 * i + 2 * k], sprites[a + 1] + (sprites[a + 3] - sprites[a + 1]) * f.uv[8 * i + 2 * k + 1]).setLight(l).setNormal(at.last(), n.x, n.y, n.z); } } }
    }
    @Override public int getViewDistance() { return 48; }
}
