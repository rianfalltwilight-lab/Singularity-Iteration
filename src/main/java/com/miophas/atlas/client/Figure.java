// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.world.CoreEntity;
import com.miophas.atlas.world.Plans;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** The building as a small figure of dots: a cut through its middle, each dot in the tone of its module. Made from the same drawing that is built. */
final class Figure {
    private record Made(ResourceLocation id, int w, int h) { }
    private static final Map<String, Made> ALL = new HashMap<>();
    private Figure() { }
    private static int tone(Kind k) { return switch (k) { case HULL -> 0xD9DDE0; case BASE -> 0x6C7278; case FRAME -> 0xA9AFB5; case WINDOW -> 0x86B4C8; case LAMP -> 0xF2DDA0; case COIL -> 0xC0763C; case POWER -> 0xE0A03A; case CONTROL -> 0x9ED0B0; default -> 0xB9BFC5; }; }
    private static Made of(Plans.Entry e) {
        return ALL.computeIfAbsent(e.work().id() + "/" + e.layout(), key -> {
            if (3 * (e.hi().getY() - e.lo().getY()) < e.hi().getX() - e.lo().getX()) return above(e, key);
            // the slice through the core: what is cut is bright, what stands behind it is dim
            int x0 = e.lo().getX(), y0 = e.lo().getY(), w = e.hi().getX() - x0 + 1, h = e.hi().getY() - y0 + 1, f = 1; while (w / f > 176 || h / f > 200) f++; w = (w + f - 1) / f; h = (h + f - 1) / f; var deep = new float[w * h]; var tone = new int[w * h]; java.util.Arrays.fill(deep, 1e9f); var s = e.sheet(); int hx = e.home().getX(), hy = e.home().getY(); int mid = 0;
            for (int i = 0; i < s.size(); i++) { int x = (s.x[i] - hx - x0) / f, y = (s.y[i] - hy - y0) / f, d = s.z[i] - mid; if (x < 0 || y < 0 || x >= w || y >= h || d > 0) continue; int a = y * w + x; if (-d < deep[a]) { deep[a] = -d; tone[a] = tone(Kind.ALL[s.what[i] & 255]); } }
            var img = new NativeImage(w, h, true); for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int a = y * w + x; if (deep[a] > 1e8f) continue; float b = deep[a] < 1 ? 1 : 0.62f * (float) Math.exp(-deep[a] / 40) + 0.12f; int c = tone[a]; img.setPixelRGBA(x, h - 1 - y, 0xFF000000 | (int) ((c & 255) * b) << 16 | (int) ((c >> 8 & 255) * b) << 8 | (int) ((c >> 16 & 255) * b)); }
            var id = Atlas.id("figure/" + key); Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img)); return new Made(id, w, h); });
    }
    /** A wide and low building is seen from above, its high parts brighter than its low ones. */
    private static Made above(Plans.Entry e, String key) {
        int x0 = e.lo().getX(), z0 = e.lo().getZ(), w = e.hi().getX() - x0 + 1, h = e.hi().getZ() - z0 + 1, f = 1; while (w / f > 200 || h / f > 200) f++; w = (w + f - 1) / f; h = (h + f - 1) / f; var top = new float[w * h]; var tone = new int[w * h]; java.util.Arrays.fill(top, -1e9f); var s = e.sheet(); int hx = e.home().getX(), hz = e.home().getZ(); float low = e.lo().getY() + e.home().getY(), high = e.hi().getY() + e.home().getY();
        for (int i = 0; i < s.size(); i++) { int x = (s.x[i] - hx - x0) / f, z = (s.z[i] - hz - z0) / f; if (x < 0 || z < 0 || x >= w || z >= h) continue; int a = z * w + x; if (s.y[i] > top[a]) { top[a] = s.y[i]; tone[a] = tone(Kind.ALL[s.what[i] & 255]); } }
        var img = new NativeImage(w, h, true); for (int a = 0; a < w * h; a++) { if (top[a] < -1e8f) continue; float b = 0.4f + 0.6f * (float) Math.sqrt(Math.clamp((top[a] - low) / Math.max(1, high - low), 0, 1)); int c = tone[a]; img.setPixelRGBA(a % w, a / w, 0xFF000000 | (int) ((c & 255) * b) << 16 | (int) ((c >> 8 & 255) * b) << 8 | (int) ((c >> 16 & 255) * b)); }
        var id = Atlas.id("figure/" + key); Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img)); return new Made(id, w, h);
    }
    static void draw(GuiGraphics g, CoreEntity c, int x, int y, int w, int h, Scene s) { var m = of(c.entry()); double f = Math.min((double) w / m.w, (double) h / m.h); int a = (int) (m.w * f), b = (int) (m.h * f); g.blit(m.id, x + (w - a) / 2, y + (h - b) / (b > h / 2 ? 2 : 1), a, b, 0, 0, m.w, m.h, m.w, m.h); }
}
