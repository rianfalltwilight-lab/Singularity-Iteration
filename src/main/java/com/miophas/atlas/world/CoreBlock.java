// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.geom.Grid;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.engine.works.Work;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** The core of a building: the first block of it, and all that a player has to place by hand. Once the building stands around it, it looks like the block of the drawing in its place. */
public final class CoreBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING; public static final BooleanProperty STANDS = BooleanProperty.create("stands");
    public final Work work;
    public CoreBlock(Work work) { super(BlockBehaviour.Properties.of().strength(4, 60).sound(SoundType.METAL).isSuffocating((s, l, p) -> false)); this.work = work; registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(STANDS, false)); }
    /** Alone it is a control block that looks up. */
    int seen(BlockState s) { if (!s.getValue(STANDS)) return Grid.of(Kind.CONTROL, 1); int v = Plans.of(work, 0).seen(); var k = Grid.kind(v); return Grid.of(k, k.turnedForm(Grid.form(v), quarters(s.getValue(FACING)))); }
    /** Quarter turns from north to east. */
    public static int quarters(Direction d) { return switch (d) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; }; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, STANDS); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return s.setValue(FACING, m.mirror(s.getValue(FACING))); }
    @Override public void onBlockStateChange(LevelReader level, BlockPos pos, BlockState before, BlockState after) { if (level.isClientSide()) Far.changed(pos); }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new CoreEntity(p, s); }
    @Override public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { if (t != Atlas.CORE_ENTITY.get()) return null; return l.isClientSide ? (a, b, c, e) -> ((CoreEntity) e).clientTick() : (a, b, c, e) -> ((CoreEntity) e).serverTick(); }
    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, @Nullable LivingEntity who, ItemStack i) { super.setPlacedBy(l, p, s, who, i); if (who instanceof Player q && l.getBlockEntity(p) instanceof CoreEntity c) c.owner(q.getGameProfile()); }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player who, BlockHitResult hit) { if (!l.isClientSide && l.getBlockEntity(p) instanceof CoreEntity c) c.show(who); return InteractionResult.sidedSuccess(l.isClientSide); }
    /** What the store holds stays with the core when it is broken: a store of a whole building would not fit on the ground. */
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState now, boolean moved) { if (!s.is(now.getBlock()) && l instanceof ServerLevel w && l.getBlockEntity(p) instanceof CoreEntity c) c.leave(w); super.onRemove(s, l, p, now, moved); }
    @Override public void appendHoverText(ItemStack i, net.minecraft.world.item.Item.TooltipContext c, List<Component> out, TooltipFlag f) { out.add(Component.translatable("si_atlas.work." + work.id()).withStyle(net.minecraft.ChatFormatting.GRAY)); if (i.has(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA)) out.add(Component.translatable("si_atlas.core.kept").withStyle(net.minecraft.ChatFormatting.GOLD)); }
}
