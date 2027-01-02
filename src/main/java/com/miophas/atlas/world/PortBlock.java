// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.geom.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** Goods and fluids in and out: pipes and hoppers reach the store of the building through it. What a building makes, it pushes out through its front by itself. */
public final class PortBlock extends ModuleBlock.Sided implements EntityBlock {
    public PortBlock() { super(Kind.PORT, properties(Kind.PORT)); }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Entity(p, s); }
    @SuppressWarnings("unchecked") @Override public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { return l.isClientSide || t != Atlas.PORT_ENTITY.get() ? null : (a, b, c, e) -> ((Entity) e).push(); }

    public static final class Entity extends BlockEntity {
        private @Nullable CoreEntity core; private int wait;
        public Entity(BlockPos p, BlockState s) { super(Atlas.PORT_ENTITY.get(), p, s); }
        private @Nullable CoreEntity core() { if (!(level instanceof ServerLevel l)) return null; if (core == null || core.isRemoved()) core = Cores.at(l, worldPosition); return core; }
        public @Nullable IItemHandler items() { var c = core(); return c == null ? null : c.goods(); }
        public @Nullable IFluidHandler fluids() { var c = core(); return c == null ? null : c.fluids(); }
        private void push() {
            if (wait-- > 0) return; wait = 10; var c = core(); if (c == null || !c.pushes()) return; var side = Direction.values()[getBlockState().getValue(SIDE)]; var to = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(side), side.getOpposite()); if (to == null || level.getBlockState(worldPosition.relative(side)).getBlock() instanceof ModuleBlock) { wait = 40; return; }
            for (int i = 0, moved = 0; i < c.store.getSlots() - 1 && moved < 8; i++) { var s = c.store.extractItem(i, 64, true); if (s.isEmpty() || !c.product(c.store.key(i))) continue; int left = ItemHandlerHelper.insertItem(to, s, false).getCount(), n = s.getCount() - left; if (n > 0) { c.store.extractItem(i, n, false); moved++; } }
        }
    }
}
