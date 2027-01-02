// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.geom.Grid;
import com.miophas.atlas.engine.geom.Kind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A module: one whole cube. Its look is not stored anywhere, it follows from its neighbours ({@code engine.geom.Skin}).
 * {@link #OPEN}: the machine in this place has unfolded and its parts are drawn instead. The block is still there, it only makes way:
 * light, feet and sight go through. An open block that no building claims closes again by itself.
 */
public class ModuleBlock extends Block {
    /** The face a module looks to, numbered as {@link Direction}; the way of a row: 0 by itself, 1 x, 2 y, 3 z. */
    public static final IntegerProperty SIDE = IntegerProperty.create("side", 0, 5), RUN = IntegerProperty.create("run", 0, 3);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public final Kind kind;

    protected ModuleBlock(Kind kind, Properties p) {
        super(p); this.kind = kind; var s = defaultBlockState().setValue(OPEN, false); if (form() == SIDE) s = s.setValue(SIDE, Direction.NORTH.ordinal()); registerDefaultState(s);
    }
    protected static Properties properties(Kind k) {
        var p = BlockBehaviour.Properties.of().mapColor(switch (k) { case FRAME, RADIATOR, MASS, DRIVE -> MapColor.COLOR_GRAY; case WINDOW -> MapColor.COLOR_BLACK; case LAMP -> MapColor.QUARTZ; case COIL, CAPTURE -> MapColor.COLOR_ORANGE; default -> MapColor.METAL; })
            .strength(2.5f, 30).sound(k == Kind.WINDOW || k == Kind.LAMP || k == Kind.MIRROR ? SoundType.GLASS : k == Kind.BASE ? SoundType.STONE : SoundType.METAL).isSuffocating((s, l, a) -> false);
        if (k.clear()) p.noOcclusion().isViewBlocking((s, l, a) -> false); if (k.light() > 0) p.lightLevel(s -> s.getValue(OPEN) ? 0 : k.light()); return p;
    }
    /** The property that holds the form of this kind, or null. It is asked while the block is still being made. */
    protected IntegerProperty form() { return null; }
    public static ModuleBlock of(Kind k) { return switch (k.turn) { case NONE -> new ModuleBlock(k, properties(k)); case RUN -> new Running(k); case SIDE -> new Sided(k, properties(k)); }; }
    private static final class Running extends ModuleBlock { Running(Kind k) { super(k, properties(k)); } @Override protected IntegerProperty form() { return RUN; } }
    public static class Sided extends ModuleBlock { protected Sided(Kind k, Properties p) { super(k, p); } @Override protected IntegerProperty form() { return SIDE; } }

    public int form(BlockState s) { return form() == null ? 0 : s.getValue(form()); }
    public BlockState with(BlockState s, int form) { return form() == null ? s : s.setValue(form(), form); }
    /** What a picture has to know of this block. */
    public static int seen(BlockState s, BlockGetter level, BlockPos at) {
        if (s.getBlock() instanceof ModuleBlock m) return s.getValue(OPEN) ? Grid.THIN : Grid.of(m.kind, m.form(s)); if (s.getBlock() instanceof CoreBlock c) return c.seen(s);
        return s.isAir() ? Grid.AIR : s.isSolidRender(level, at) ? Grid.OTHER : Grid.THIN;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(OPEN); if (form() != null) b.add(form()); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return form() == SIDE ? defaultBlockState().setValue(SIDE, c.getNearestLookingDirection().getOpposite().ordinal()) : defaultBlockState(); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return s.getValue(OPEN) ? Shapes.empty() : Shapes.block(); }
    @Override protected float getShadeBrightness(BlockState s, BlockGetter l, BlockPos p) { return kind.clear() || s.getValue(OPEN) ? 1 : 0.2f; }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return kind.clear() || s.getValue(OPEN); }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return with(s, kind.turnedForm(form(s), r.ordinal())); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return form() != SIDE ? s : s.setValue(SIDE, m.mirror(Direction.values()[s.getValue(SIDE)]).ordinal()); }
    @Override protected boolean isRandomlyTicking(BlockState s) { return s.getValue(OPEN); }
    @Override protected void randomTick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) { var core = Cores.at(l, p); if (core == null || !core.armed()) l.setBlock(p, s.setValue(OPEN, false), 18); }
    @Override public void onBlockStateChange(LevelReader level, BlockPos pos, BlockState before, BlockState after) { if (level.isClientSide()) Far.changed(pos); }

    /** A console anywhere in a building opens the building. */
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player who, BlockHitResult hit) {
        if (kind != Kind.CONTROL) return InteractionResult.PASS; if (l.isClientSide) return InteractionResult.SUCCESS; var core = Cores.at((ServerLevel) l, p);
        if (core == null) who.displayClientMessage(Component.translatable("si_atlas.console.alone"), true); else core.show(who); return InteractionResult.CONSUME;
    }
    @Override public void appendHoverText(ItemStack i, net.minecraft.world.item.Item.TooltipContext c, List<Component> out, TooltipFlag f) { out.add(Component.translatable("si_atlas.module." + kind.id()).withStyle(net.minecraft.ChatFormatting.GRAY)); }
}
