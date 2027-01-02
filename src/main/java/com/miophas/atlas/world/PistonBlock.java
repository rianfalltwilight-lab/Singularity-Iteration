// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.geom.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** The free-piston generator: one block, fuel in, energy out of every side. Use it with fuel in the hand to fill it, with an empty hand to ask it, and sneaking to stop or start it. */
public final class PistonBlock extends ModuleBlock.Sided implements EntityBlock {
    public PistonBlock() { super(Kind.PISTON, properties(Kind.PISTON)); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new PistonEntity(p, s); }
    @Override public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { return l.isClientSide || t != Atlas.PISTON_ENTITY.get() ? null : (a, b, c, e) -> ((PistonEntity) e).tick(); }
    @Override protected ItemInteractionResult useItemOn(ItemStack i, BlockState s, Level l, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
        if (Fuels.of(i) <= 0 || !(l.getBlockEntity(p) instanceof PistonEntity e)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; if (l.isClientSide) return ItemInteractionResult.SUCCESS;
        var left = e.slot.insertItem(0, i, false); who.setItemInHand(hand, left); e.say(who); return ItemInteractionResult.CONSUME;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player who, BlockHitResult hit) { if (!l.isClientSide && l.getBlockEntity(p) instanceof PistonEntity e) { if (who.isSecondaryUseActive()) e.toggle(); e.say(who); } return InteractionResult.sidedSuccess(l.isClientSide); }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState now, boolean moved) { if (!s.is(now.getBlock()) && !l.isClientSide && l.getBlockEntity(p) instanceof PistonEntity e) Block.popResource(l, p, e.slot.extractItem(0, 64, false)); super.onRemove(s, l, p, now, moved); }
    static Component status(String key, Object... with) { return Component.translatable("si_atlas.piston." + key, with); }
}
