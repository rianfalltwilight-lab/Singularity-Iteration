// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.client;

import com.miophas.atlas.engine.geom.Grid;
import com.miophas.atlas.engine.geom.Quads;
import com.miophas.atlas.engine.geom.Skin;
import com.miophas.atlas.engine.geom.Skins;
import com.miophas.atlas.world.ModuleBlock;
import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** The one model of all modules. It asks {@link Skin} what a block looks like where it stands. */
final class ModuleModel implements IDynamicBakedModel {
    private record Faces(List<BakedQuad> solid, List<BakedQuad> glass) { }
    private static final Faces EMPTY = new Faces(List.of(), List.of()); private static final Direction[] WAYS = Direction.values();
    private static final ModelProperty<Faces> FACES = new ModelProperty<>(); private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid()), GLASS = ChunkRenderTypeSet.of(RenderType.translucent()), BOTH = ChunkRenderTypeSet.of(RenderType.solid(), RenderType.translucent()), NONE = ChunkRenderTypeSet.none();
    private static final int PARTICLE = Skins.of("hull_0");
    private final BlockState state; private final ItemTransforms transforms; private volatile Faces alone;
    ModuleModel(BlockState state, ItemTransforms transforms) { this.state = state; this.transforms = transforms; }

    /**
     * One piece of the world that does not change while it is drawn, and all that has been measured in it. One for each thread. The game makes a new copy of the
     * world for each section and each time. Other renderers use one copy again and again and know only two blocks around the section: there what was measured
     * counts until a block is asked for a second time or a moment has passed, and for what lies further off the world itself answers.
     */
    private static final class Look { WeakReference<BlockAndTintGetter> of = new WeakReference<>(null); Skin skin; final Quads quads = new Quads(); final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(); final int[] lights = new int[6]; final java.util.BitSet asked = new java.util.BitSet(4096); int cx, cy, cz; long last;
        private boolean known(BlockAndTintGetter l, BlockPos p) { if (l instanceof Level || of.get() != l || cx != p.getX() >> 4 || cz != p.getZ() >> 4) return false; if (l instanceof RenderChunkRegion) return true; long now = System.nanoTime(), since = now - last; last = now; return since < 2_000_000 && cy == p.getY() >> 4 && !asked.get(place(p)); }
        private static int place(BlockPos p) { return p.getX() & 15 | (p.getY() & 15) << 4 | (p.getZ() & 15) << 8; }
        Skin skin(BlockAndTintGetter l, BlockPos p) {
            if (known(l, p)) { asked.set(place(p)); return skin; } var ref = of = new WeakReference<>(l); cx = p.getX() >> 4; cy = p.getY() >> 4; cz = p.getZ() >> 4; last = System.nanoTime(); asked.clear(); asked.set(place(p)); int mx = cx, my = cy, mz = cz; boolean wide = l instanceof Level || l instanceof RenderChunkRegion;
            return skin = new Skin((x, y, z) -> { at.set(x, y, z); if (Math.abs((x >> 4) - mx) > 1 || Math.abs((z >> 4) - mz) > 1) return Grid.AIR; BlockAndTintGetter w = wide || x >> 4 == mx && y >> 4 == my && z >> 4 == mz ? ref.get() : Minecraft.getInstance().level; if (w == null) return Grid.AIR; return ModuleBlock.seen(w.getBlockState(at), w, at); });
        }
        /** The light before each face. */
        int[] lights(BlockAndTintGetter l, BlockPos p) { for (int f = 0; f < 6; f++) { at.setWithOffset(p, WAYS[f]); lights[f] = LevelRenderer.getLightColor(l, at); } return lights; }
    }
    private static final ThreadLocal<Look> LOOK = ThreadLocal.withInitial(Look::new);

    @Override public ModelData getModelData(BlockAndTintGetter l, BlockPos p, BlockState s, ModelData d) { var look = LOOK.get(); var q = look.quads; q.clear(); q.origin(p.getX(), p.getY(), p.getZ()); look.skin(l, p).cell(p.getX(), p.getY(), p.getZ(), q); return q.count == 0 ? d.derive().with(FACES, EMPTY).build() : d.derive().with(FACES, faces(q, look.lights(l, p))).build(); }
    private static Faces faces(Quads q, int[] lights) { return new Faces(Bake.quads(q, false, lights), Bake.quads(q, true, lights)); }
    /** In a hand, and wherever nothing is known of the neighbours. */
    private Faces alone() { var a = alone; if (a == null) { int v = ModuleBlock.seen(state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO); var q = new Quads(); new Skin((x, y, z) -> x == 0 && y == 0 && z == 0 ? v : Grid.AIR).cell(0, 0, 0, q); alone = a = faces(q, null); } return a; }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState s, @Nullable Direction side, RandomSource r, ModelData d, @Nullable RenderType t) {
        if (side != null) return List.of(); var f = d.get(FACES); if (f == null) f = alone(); if (t == null || s == null) { if (f.glass.isEmpty()) return f.solid; if (f.solid.isEmpty()) return f.glass; var all = new java.util.ArrayList<>(f.solid); all.addAll(f.glass); return all; } return t == RenderType.translucent() ? f.glass : f.solid;
    }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState s, RandomSource r, ModelData d) { var f = d.get(FACES); if (f == null) f = alone(); return f.glass.isEmpty() ? f.solid.isEmpty() ? NONE : SOLID : f.solid.isEmpty() ? GLASS : BOTH; }
    @Override public boolean useAmbientOcclusion() { return true; } @Override public boolean isGui3d() { return true; } @Override public boolean usesBlockLight() { return true; } @Override public boolean isCustomRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleIcon() { return Bake.sprite(PARTICLE); } @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; } @Override public ItemTransforms getTransforms() { return transforms; }
}
