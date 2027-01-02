// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.geom.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Energy in and out. There are two blocks of it that look the same: a network sees one as a generator and the other as a battery. The building sets which one it is. */
public final class PowerBlock extends ModuleBlock.Sided implements EntityBlock {
    public final boolean battery;
    public PowerBlock(boolean battery) { super(Kind.POWER, properties(Kind.POWER)); this.battery = battery; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new PowerEntity(p, s); }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player who, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (l.getBlockEntity(p) instanceof PowerEntity e) { if (who.isSecondaryUseActive()) e.turn(); var mode = Component.translatable("si_atlas.power." + e.portMode().name().toLowerCase(java.util.Locale.ROOT), String.format("%,d", e.getEnergyPacketPolicy().packetSize())); who.displayClientMessage(e.line() > 0 ? Component.translatable("si_atlas.line.at", e.line(), mode) : mode, true); } return InteractionResult.CONSUME;
    }
    @Override public String getDescriptionId() { return "block.si_atlas.power"; }
}
