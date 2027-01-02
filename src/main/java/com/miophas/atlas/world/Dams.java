// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plan.Valley;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** The {@link Valley} of one world, kept with the world: a power house finds its dam in it, also when nobody is near the dam. */
final class Dams extends SavedData {
    final Valley valley = new Valley();
    static Dams of(ServerLevel l) { return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Dams::new, Dams::load), "si_atlas_dams"); }
    static long id(BlockPos p) { long n = p.asLong(); return n == 0 ? 1 : n; }
    /** Strikes out a dam that is not there any more, as after work with a world editor. */
    void look(ServerLevel l, Valley.Dam d) { var p = new BlockPos(d.x, d.y, d.z); if (!d.loaded() && l.isLoaded(p) && !(l.getBlockEntity(p) instanceof CoreEntity c && c.work.id().equals("achelous")) && valley.gone(d.id)) setDirty(); }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        var all = new ListTag(); for (var d : valley.dams.values()) { var e = new CompoundTag(); e.putLong("id", d.id); e.putString("owner", d.owner); e.putIntArray("at", new int[]{d.x, d.y, d.z}); e.putDouble("stream", d.calm); e.putDouble("water", d.water); e.putLong("time", d.time); e.putBoolean("on", d.on); all.add(e); } t.put("dams", all); return t;
    }
    private static Dams load(CompoundTag t, HolderLookup.Provider p) {
        var s = new Dams(); for (var x : t.getList("dams", Tag.TAG_COMPOUND)) { var e = (CompoundTag) x; var at = e.getIntArray("at"); if (at.length != 3) continue; var d = new Valley.Dam(e.getLong("id"), e.getString("owner"), at[0], at[1], at[2]); d.stream = d.calm = e.getDouble("stream"); d.water = e.getDouble("water"); d.time = e.getLong("time"); d.on = e.getBoolean("on"); s.valley.dams.put(d.id, d); } return s;
    }
}
