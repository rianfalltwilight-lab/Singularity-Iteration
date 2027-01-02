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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** The one model of all modules. It asks {@link Skin} what a block looks like where it stands. */
final class ModuleModel implements IDynamicBakedModel {
    private record Faces(List<BakedQuad> solid, List<BakedQuad> glass) { }
    private static final ModelProperty<Faces> FACES = new ModelProperty<>(); private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid()), GLASS = ChunkRenderTypeSet.of(RenderType.translucent()), BOTH = ChunkRenderTypeSet.of(RenderType.solid(), RenderType.translucent()), NONE = ChunkRenderTypeSet.none();
    private static final int PARTICLE = Skins.of("hull_0");
    private final BlockState state; private final ItemTransforms transforms; private volatile Faces alone;
    ModuleModel(BlockState state, ItemTransforms transforms) { this.state = state; this.transforms = transforms; }

    /** One piece of the world that does not change while it is drawn, and all that has been measured in it. One for each thread. */
    private static final class Look { WeakReference<Object> of = new WeakReference<>(null); Skin skin; final Quads quads = new Quads(); final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(); int cx, cz;
        Skin skin(BlockAndTintGetter l, BlockPos p) { if (!(l instanceof Level) && of.get() == l && cx == p.getX() >> 4 && cz == p.getZ() >> 4) return skin; of = new WeakReference<>(l); cx = p.getX() >> 4; cz = p.getZ() >> 4; var far = Minecraft.getInstance().level; int mx = cx, mz = cz;
            // what is drawn is a copy of a few chunks around one section; some renderers copy less than a module looks at, then the world itself answers
            return skin = new Skin((x, y, z) -> { at.set(x, y, z); if (Math.abs((x >> 4) - mx) > 1 || Math.abs((z >> 4) - mz) > 1) return Grid.AIR; var s = l.getBlockState(at); if (s.is(Blocks.VOID_AIR) && far != null) s = far.getBlockState(at); return ModuleBlock.seen(s, l, at); }); }
    }
    private static final ThreadLocal<Look> LOOK = ThreadLocal.withInitial(Look::new);

    @Override public ModelData getModelData(BlockAndTintGetter l, BlockPos p, BlockState s, ModelData d) { var look = LOOK.get(); var q = look.quads; q.clear(); look.skin(l, p).cell(p.getX(), p.getY(), p.getZ(), q); shift(q, p); return d.derive().with(FACES, faces(q)).build(); }
    private static void shift(Quads q, BlockPos p) { for (int i = 0; i < q.count * 4; i++) { q.at[3 * i] -= p.getX(); q.at[3 * i + 1] -= p.getY(); q.at[3 * i + 2] -= p.getZ(); } }
    private static Faces faces(Quads q) { return new Faces(Bake.quads(q, false), Bake.quads(q, true)); }
    /** In a hand, and wherever nothing is known of the neighbours. */
    private Faces alone() { var a = alone; if (a == null) { int v = ModuleBlock.seen(state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO); var q = new Quads(); new Skin((x, y, z) -> x == 0 && y == 0 && z == 0 ? v : Grid.AIR).cell(0, 0, 0, q); alone = a = faces(q); } return a; }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState s, @Nullable Direction side, RandomSource r, ModelData d, @Nullable RenderType t) {
        if (side != null) return List.of(); var f = d.get(FACES); if (f == null) f = alone(); if (t == null || s == null) { if (f.glass.isEmpty()) return f.solid; if (f.solid.isEmpty()) return f.glass; var all = new java.util.ArrayList<>(f.solid); all.addAll(f.glass); return all; } return t == RenderType.translucent() ? f.glass : f.solid;
    }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState s, RandomSource r, ModelData d) { var f = d.get(FACES); if (f == null) f = alone(); return f.glass.isEmpty() ? f.solid.isEmpty() ? NONE : SOLID : f.solid.isEmpty() ? GLASS : BOTH; }
    @Override public boolean useAmbientOcclusion() { return true; } @Override public boolean isGui3d() { return true; } @Override public boolean usesBlockLight() { return true; } @Override public boolean isCustomRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleIcon() { return Bake.sprite(PARTICLE); } @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; } @Override public ItemTransforms getTransforms() { return transforms; }
}
