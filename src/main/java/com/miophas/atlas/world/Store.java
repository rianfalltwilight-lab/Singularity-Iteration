// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plan.Shop;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/** The store of a building: plain items by number, many of each. Things that carry data of their own (tools, full cells) are not taken, so nothing can lose what it holds. */
public final class Store implements IItemHandler, Shop.Store {
    private final Map<String, Long> all = new HashMap<>(); private final List<String> keys = new ArrayList<>(); private final Runnable changed; private long limit, total; private int version;
    public Store(long limit, Runnable changed) { this.limit = limit; this.changed = changed; }
    public void limit(long n) { limit = n; } public long limit() { return limit; } public long total() { return total; } /** Grows with every change. */ public int version() { return version; }
    public static String key(Item i) { return BuiltInRegistries.ITEM.getKey(i).toString(); }
    public static Item item(String key) { var id = ResourceLocation.tryParse(key); return id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id); }
    public String key(int slot) { return slot < keys.size() ? keys.get(slot) : ""; }

    public long add(String key, long n) { long in = Math.clamp(limit - total, 0, n); if (in > 0) { if (all.merge(key, in, Long::sum) == in) keys.add(key); total += in; touch(); } return in; }
    /** Takes all of it, also beyond the limit: for goods that have no other place to be. */
    public void force(String key, long n) { if (n <= 0) return; if (all.merge(key, n, Long::sum) == n) keys.add(key); total += n; touch(); }
    public long remove(String key, long n) { long had = all.getOrDefault(key, 0L), out = Math.min(had, n); if (out > 0) { if (out == had) { all.remove(key); keys.remove(key); } else all.put(key, had - out); total -= out; touch(); } return out; }
    private void touch() { version++; changed.run(); }

    @Override public long has(String item) { return all.getOrDefault(item, 0L); }
    @Override public boolean take(Map<String, Long> what) { for (var e : what.entrySet()) if (has(e.getKey()) < e.getValue()) return false; what.forEach(this::remove); return true; }
    @Override public boolean put(Map<String, Long> what) { long n = 0; for (long v : what.values()) n += v; if (n > limit - total) return false; what.forEach(this::add); return true; }
    @Override public Map<String, Long> all() { return Collections.unmodifiableMap(all); }

    @Override public int getSlots() { return keys.size() + 1; }
    @Override public ItemStack getStackInSlot(int slot) { if (slot < 0 || slot >= keys.size()) return ItemStack.EMPTY; var i = item(keys.get(slot)); return new ItemStack(i, (int) Math.min(has(keys.get(slot)), i.getDefaultMaxStackSize())); }
    @Override public ItemStack insertItem(int slot, ItemStack s, boolean simulate) {
        if (s.isEmpty() || !isItemValid(slot, s)) return s; long in = Math.clamp(limit - total, 0, s.getCount()); if (!simulate) in = add(key(s.getItem()), in); return in == 0 ? s : s.copyWithCount((int) (s.getCount() - in));
    }
    @Override public ItemStack extractItem(int slot, int n, boolean simulate) { if (slot < 0 || slot >= keys.size() || n <= 0) return ItemStack.EMPTY; var key = keys.get(slot); var i = item(key); int out = (int) Math.min(Math.min(n, i.getDefaultMaxStackSize()), has(key)); if (i == Items.AIR || out <= 0) return ItemStack.EMPTY; if (!simulate) remove(key, out); return new ItemStack(i, out); }
    @Override public int getSlotLimit(int slot) { return Item.ABSOLUTE_MAX_STACK_SIZE; }
    @Override public boolean isItemValid(int slot, ItemStack s) { return s.isComponentsPatchEmpty(); }

    public CompoundTag save() { var t = new CompoundTag(); all.forEach(t::putLong); return t; }
    /** Takes everything back, also what would not find room today. */
    public void load(CompoundTag t) { all.clear(); keys.clear(); total = 0; for (var k : t.getAllKeys()) { long n = t.getLong(k); if (n > 0) { all.put(k, n); keys.add(k); total += n; } } version++; }
}
