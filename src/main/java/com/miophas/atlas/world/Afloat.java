// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** The core of a platform at sea. A click on water puts it on top of the water, not on the ground below; a click on a block works as always. */
public final class Afloat extends BlockItem {
    public Afloat(Block b, Properties p) { super(b, p); }
    private static BlockHitResult water(Level l, Player who) { var hit = getPlayerPOVHitResult(l, who, ClipContext.Fluid.SOURCE_ONLY); return hit.getType() == HitResult.Type.BLOCK && !l.getFluidState(hit.getBlockPos()).isEmpty() && l.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit : null; }
    @Override public InteractionResult useOn(UseOnContext c) { return c.getPlayer() != null && water(c.getLevel(), c.getPlayer()) != null ? InteractionResult.PASS : super.useOn(c); }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player who, InteractionHand hand) {
        var hit = water(l, who); if (hit == null) return super.use(l, who, hand); var top = hit.withPosition(hit.getBlockPos().above()); var done = super.useOn(new UseOnContext(who, hand, top)); return new InteractionResultHolder<>(done, who.getItemInHand(hand));
    }
}
