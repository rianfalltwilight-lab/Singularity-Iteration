// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.net.Net;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The window of a building. Its store holds too many of too few things for slots, so only the player's own slots are here; the rest goes as a report. */
public final class CoreMenu extends AbstractContainerMenu {
    public static final int WIDTH = 256, INVENTORY = 158, HEIGHT = 240;
    public final @Nullable CoreEntity core; private final Player who; private int clock, seen = -1;
    public CoreMenu(int id, Inventory inv, @Nullable CoreEntity core) {
        super(Atlas.CORE_MENU.get(), id); this.core = core; who = inv.player; int x = (WIDTH - 162) / 2 + 1;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, x + c * 18, INVENTORY + r * 18)); for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, x + c * 18, INVENTORY + 58));
    }
    public static CoreMenu open(int id, Inventory inv, RegistryFriendlyByteBuf b) { return new CoreMenu(id, inv, inv.player.level().getBlockEntity(b.readBlockPos()) instanceof CoreEntity c ? c : null); }
    @Override public ItemStack quickMoveStack(Player p, int i) { var s = slots.get(i); if (core == null || !s.hasItem()) return ItemStack.EMPTY; if (!p.level().isClientSide) s.set(core.store.insertItem(0, s.getItem(), false)); return ItemStack.EMPTY; }
    /** A building is large: whoever stands anywhere near it may go on working with it. */
    @Override public boolean stillValid(Player p) { if (core == null || core.isRemoved() || core.getLevel() != p.level()) return false; var lo = core.entry().lo(); var hi = core.entry().hi(); double r = Math.max(Math.max(-Math.min(lo.getX(), lo.getZ()), Math.max(hi.getX(), hi.getZ())) * 1.5, hi.getY()) + 16; return p.distanceToSqr(core.getBlockPos().getCenter()) < r * r; }
    @Override public void broadcastChanges() { super.broadcastChanges(); if (core != null && who instanceof ServerPlayer s && clock++ % 5 == 0) { Net.to(s, new Net.Report(core.getBlockPos(), "all", core.report(s.serverLevel(), seen))); seen = core.store.version(); } }
}
