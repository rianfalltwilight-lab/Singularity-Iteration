// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.engine.geom.Skins;
import com.miophas.atlas.world.CoreEntity;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/** All buildings that this player can see. */
final class Scenes {
    static final Logger LOG = LogUtils.getLogger(); static final Gpu scratch = new Gpu(false, true), worker = new Gpu(true, true);
    private static final Map<CoreEntity, Scene> ALL = new LinkedHashMap<>(); private static final Set<BlockPos> OUTLINED = new HashSet<>(); private static final Set<Long> DIRTY = new HashSet<>(); private static float[] sprites = new float[0]; private static Level level; private static long last; private static int clock;
    private Scenes() { }

    /** Where every picture lies on the sheet of the game. */
    static float[] sprites() { int n = Skins.all().size(); if (sprites.length != 4 * n) { var s = new float[4 * n]; for (int i = 0; i < n; i++) { var t = Bake.sprite(i); s[4 * i] = t.getU0(); s[4 * i + 1] = t.getV0(); s[4 * i + 2] = t.getU1(); s[4 * i + 3] = t.getV1(); } sprites = s; } return sprites; }
    /** Set when the pictures were loaded again; that happens beside the thread that draws. */
    static volatile boolean reload;
    private static void clear() { ALL.values().forEach(Scene::close); ALL.clear(); DIRTY.clear(); }
    /** Called for every core that ticks. */
    static void seen(CoreEntity c) { var s = ALL.get(c); if (s != null && !s.fits()) { s.close(); ALL.remove(c); s = null; } if (s == null) { s = new Scene(c); s.ghost.on = OUTLINED.contains(c.getBlockPos()); ALL.put(c, s); c.scene = s; } }
    static Scene of(CoreEntity c) { return ALL.get(c); }
    static Iterable<Scene> all() { return ALL.values(); }
    static boolean outlined(BlockPos p) { return OUTLINED.contains(p); }
    static void outline(CoreEntity c, boolean on) { if (on) OUTLINED.add(c.getBlockPos()); else OUTLINED.remove(c.getBlockPos()); var s = ALL.get(c); if (s != null) s.ghost.on = on; }

    static void tick() {
        var mc = Minecraft.getInstance(); if (mc.level != level) { clear(); OUTLINED.clear(); level = mc.level; } if (reload) { reload = false; sprites = new float[0]; clear(); } if (level == null) return; ALL.entrySet().removeIf(e -> { if (!e.getKey().isRemoved() && e.getKey().getLevel() == level) return false; e.getValue().close(); return true; });
        if (!mc.isPaused()) for (var s : ALL.values()) s.voices.tick();
        // a module looks at its neighbours up to sixteen blocks away; the sections around a change are drawn again, a few times a second and not for each block
        if (++clock % 8 == 0 && !DIRTY.isEmpty()) { for (long s : new ArrayList<>(DIRTY)) { int x = SectionPos.x(s), y = SectionPos.y(s), z = SectionPos.z(s); mc.levelRenderer.setSectionDirty(x, y, z); } DIRTY.clear(); }
    }
    /** A module came, went or turned. */
    static void changed(BlockPos p) { if (!Minecraft.getInstance().isSameThread()) return; for (int a = 0; a < 3; a++) for (int d = -16; d <= 16; d += 16) DIRTY.add(SectionPos.asLong(p.getX() + (a == 0 ? d : 0) >> 4, p.getY() + (a == 1 ? d : 0) >> 4, p.getZ() + (a == 2 ? d : 0) >> 4)); }

    static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return; long now = System.nanoTime(); double dt = Math.min(0.1, (now - last) / 1e9); last = now; if (ALL.isEmpty()) return; var mc = Minecraft.getInstance(); if (mc.level == null) return; if (mc.isPaused()) dt = 0;
        var c = e.getCamera().getPosition(); float part = e.getPartialTick().getGameTimeDeltaPartialTick(false); double far = Math.max(192, mc.options.getEffectiveRenderDistance() * 16); var view = new Matrix4f(e.getModelViewMatrix()); var projection = e.getProjectionMatrix();
        for (var s : ALL.values()) if (s.box.distanceToSqr(c) < far * far && e.getFrustum().isVisible(s.box)) s.draw(mc.level, dt, part, c.x, c.y, c.z, view, projection);
    }
}
