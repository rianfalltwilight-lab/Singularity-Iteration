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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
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
        // pipes keep what they are given here for as long as the port stands, so it is always the same thing, and it asks for the building anew each time
        private IItemHandler goods() { var c = core(); return c == null ? net.neoforged.neoforge.items.wrapper.EmptyItemHandler.INSTANCE : c.goods(); }
        private IFluidHandler tank() { var c = core(); return c == null ? net.neoforged.neoforge.fluids.capability.templates.EmptyFluidHandler.INSTANCE : c.fluids(); }
        public final IItemHandler items = new IItemHandler() {
            @Override public int getSlots() { return goods().getSlots(); } @Override public ItemStack getStackInSlot(int i) { var g = goods(); return i < g.getSlots() ? g.getStackInSlot(i) : ItemStack.EMPTY; }
            @Override public ItemStack insertItem(int i, ItemStack s, boolean simulate) { var g = goods(); return i < g.getSlots() ? g.insertItem(i, s, simulate) : s; } @Override public ItemStack extractItem(int i, int n, boolean simulate) { var g = goods(); return i < g.getSlots() ? g.extractItem(i, n, simulate) : ItemStack.EMPTY; }
            @Override public int getSlotLimit(int i) { var g = goods(); return i < g.getSlots() ? g.getSlotLimit(i) : 0; } @Override public boolean isItemValid(int i, ItemStack s) { var g = goods(); return i < g.getSlots() && g.isItemValid(i, s); }
        };
        public final IFluidHandler fluids = new IFluidHandler() {
            @Override public int getTanks() { return tank().getTanks(); } @Override public FluidStack getFluidInTank(int i) { return tank().getFluidInTank(i); } @Override public int getTankCapacity(int i) { return tank().getTankCapacity(i); } @Override public boolean isFluidValid(int i, FluidStack s) { return tank().isFluidValid(i, s); }
            @Override public int fill(FluidStack s, FluidAction a) { return tank().fill(s, a); } @Override public FluidStack drain(FluidStack s, FluidAction a) { return tank().drain(s, a); } @Override public FluidStack drain(int n, FluidAction a) { return tank().drain(n, a); }
        };
        private void push() {
            if (wait-- > 0) return; wait = 10; var c = core(); if (c == null || !c.pushes()) return; var side = Direction.values()[getBlockState().getValue(SIDE)]; var full = c.spills(); var pipe = full == null ? null : level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(side), side.getOpposite()); if (pipe != null) net.neoforged.neoforge.fluids.FluidUtil.tryFluidTransfer(pipe, full, 1_000, true); var to = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(side), side.getOpposite()); if (to == null || level.getBlockState(worldPosition.relative(side)).getBlock() instanceof ModuleBlock) { if (pipe == null) wait = 40; return; }
            for (int i = 0, moved = 0; i < c.store.getSlots() - 1 && moved < 8; i++) { var s = c.store.extractItem(i, 64, true); if (s.isEmpty() || !c.product(c.store.key(i))) continue; int left = ItemHandlerHelper.insertItem(to, s, false).getCount(), n = s.getCount() - left; if (n > 0) { c.store.extractItem(i, n, false); moved++; } }
        }
    }
}
