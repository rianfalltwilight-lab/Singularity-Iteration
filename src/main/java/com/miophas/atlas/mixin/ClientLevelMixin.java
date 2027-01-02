// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.mixin;

import com.miophas.atlas.world.CoreBlock;
import com.miophas.atlas.world.Far;
import com.miophas.atlas.world.ModuleBlock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player's own world tells nobody when a block has gone, only the one that came. The modules around a gap must be drawn anew as well, and some of them lie further off than the next block. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"), require = 0)
    private void si_atlas$changed(BlockPos at, BlockState was, BlockState now, int flags, CallbackInfo c) { if (si_atlas$module(was) || si_atlas$module(now)) Far.changed(at); }
    @Unique private static boolean si_atlas$module(BlockState s) { return s.getBlock() instanceof ModuleBlock || s.getBlock() instanceof CoreBlock; }
}
