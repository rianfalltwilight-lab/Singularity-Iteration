// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.engine.geom.Quads;
import com.miophas.atlas.engine.geom.Skins;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;

/** From the faces of the engine to those of the game. The corners already run as the game wants them, so its soft shading fits. */
final class Bake {
    private static final Direction[] WAYS = Direction.values(); private static volatile TextureAtlasSprite[] sprites = new TextureAtlasSprite[0]; private static volatile Function<Material, TextureAtlasSprite> source; static final int WINDOW = Skins.of("window");
    private Bake() { }
    /** After the pictures were loaded (again). */
    static void reload(Function<Material, TextureAtlasSprite> from) { source = from; sprites = new TextureAtlasSprite[0]; }
    static TextureAtlasSprite sprite(int skin) { var s = sprites; if (skin < s.length) return s[skin]; synchronized (Bake.class) { var names = Skins.all(); var n = new TextureAtlasSprite[names.size()]; for (int i = 0; i < n.length; i++) n[i] = source.apply(new Material(TextureAtlas.LOCATION_BLOCKS, Atlas.id("block/" + names.get(i)))); sprites = n; return n[skin]; } }

    /** {@code glass}: only the panes, or only the rest. {@code lights}: the light before each face of the block, or null; the sides of a recess are lit by it, since the block that they look at may be dark inside. */
    static List<BakedQuad> quads(Quads q, boolean glass, int[] lights) {
        var out = new ArrayList<BakedQuad>(q.count);
        for (int i = 0; i < q.count; i++) { if (q.skin[i] == WINDOW != glass) continue; var s = sprite(q.skin[i]); int[] v = new int[32]; int t = Math.clamp(Math.round(q.tone[i] * 255), 0, 255), c = 0xFF000000 | t << 16 | t << 8 | t; float mu = 0, mv = 0, near = s.uvShrinkRatio(); for (int k = 0; k < 8; k += 2) { mu += q.uv[8 * i + k] / 4; mv += q.uv[8 * i + k + 1] / 4; } int lit = q.glow[i] > 0 ? LightTexture.FULL_BRIGHT : lights != null && q.side[i] > 0 ? lights[q.side[i] - 1] : 0; float nx = q.way[3 * i], ny = q.way[3 * i + 1], nz = q.way[3 * i + 2]; int n = (byte) (nx * 127) & 255 | ((byte) (ny * 127) & 255) << 8 | ((byte) (nz * 127) & 255) << 16;
            for (int k = 0; k < 4; k++) { int a = 8 * k; for (int j = 0; j < 3; j++) v[a + j] = Float.floatToRawIntBits(q.at[12 * i + 3 * k + j]); v[a + 3] = c; v[a + 4] = Float.floatToRawIntBits(s.getU(q.uv[8 * i + 2 * k] + (mu - q.uv[8 * i + 2 * k]) * near)); v[a + 5] = Float.floatToRawIntBits(s.getV(q.uv[8 * i + 2 * k + 1] + (mv - q.uv[8 * i + 2 * k + 1]) * near)); v[a + 6] = lit; v[a + 7] = n; }
            out.add(new BakedQuad(v, -1, WAYS[face(nx, ny, nz)], s, q.glow[i] == 0, q.glow[i] == 0)); }
        return out;
    }
    static int face(float x, float y, float z) { for (int f = 0; f < 6; f++) { int[] o = Kind.OUT[f]; if (o[0] * x + o[1] * y + o[2] * z > 0.7f) return f; } return 1; }
}
