// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.Atlas;
import com.miophas.atlas.engine.build.Ground;
import com.miophas.atlas.engine.geom.Kind;
import com.miophas.atlas.engine.geom.LongMap;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The world as a building site sees it. It works in the name of the player who placed the core, so land that is protected from that player is protected from the site. */
final class WorldGround implements Ground {
    private final CoreEntity core; private final ServerLevel level; private final Plans.Entry plan; private final int turn;
    WorldGround(CoreEntity core, ServerLevel level) { this.core = core; this.level = level; plan = core.entry(); turn = core.turn().ordinal(); }

    private BlockPos at(int x, int y, int z) { return core.place(x, y, z); }
    private LevelChunk chunk(BlockPos p) { return level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4); }
    private boolean natural(BlockPos p, BlockState s) { return !s.hasBlockEntity() && (s.is(Atlas.NATURAL) || s.is(net.minecraft.tags.BlockTags.LOGS) && tree(p)); }
    /** A trunk is a tree when leaves that have grown by themselves hang on it, further up or right beside it. A log house has none. */
    private boolean tree(BlockPos p) { var q = p.mutable(); for (int i = 0; i < 24; i++, q.move(0, 1, 0)) { var s = level.getBlockState(q); if (grown(s)) return true; if (!s.is(net.minecraft.tags.BlockTags.LOGS)) return false; for (var d : Direction.values()) { var n = q.relative(d); if (level.isLoaded(n) && grown(level.getBlockState(n))) return true; } } return false; }
    private static boolean grown(BlockState s) { return s.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && !s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT); }

    @Override public Look look(int x, int y, int z, int what) {
        var p = at(x, y, z); if (level.isOutsideBuildHeight(p)) return Look.DENIED; var c = chunk(p); if (c == null) return Look.AWAY; var s = c.getBlockState(p); if (p.equals(core.getBlockPos())) return Look.KEEP; if (s.isAir()) return Look.FREE;
        var k = Kind.ALL[what & 255]; boolean strict = plan.drawing().opens.contains(LongMap.key(x, y, z));
        if (s.getBlock() instanceof ModuleBlock m) return m.kind == k ? k.turn != Kind.Turn.SIDE || m.form(s) == k.turnedForm(what >> 8, turn) ? Look.RIGHT : Look.OURS : Plans.fits(k, strict, s) ? Look.KEEP : Look.OURS;
        if (s.getBlock() instanceof CoreBlock) return Look.FOREIGN; if (s.canBeReplaced() && !s.hasBlockEntity()) return Look.SOFT; if (s.getDestroySpeed(level, p) < 0) return Look.DENIED; if (natural(p, s)) return Look.EARTH; return Plans.fits(k, strict, s) ? Look.KEEP : Look.FOREIGN;
    }
    @Override public boolean place(int x, int y, int z, int what) {
        var p = at(x, y, z); var k = Kind.ALL[what & 255]; var block = Atlas.module(k); var s = block.with(block.defaultBlockState(), k.turnedForm(what >> 8, turn)).setValue(ModuleBlock.OPEN, core.armed() && plan.drawing().opens.contains(LongMap.key(x, y, z))); var who = FakePlayerFactory.get(level, owner()); var was = BlockSnapshot.create(level.dimension(), level, p);
        if (!level.mayInteract(who, p) || !level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return false; if (EventHooks.onBlockPlace(who, was, Direction.UP)) { was.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); return false; } told(p, k); return true;
    }
    /** The site looks at the place at once, and a pipe or a cable beside a port learns of it. */
    private void told(BlockPos p, Kind k) { if (core.site() != null) core.site().blockChanged(p); if (k == Kind.PORT || k == Kind.POWER) level.updateNeighborsAt(p, Atlas.module(k)); }
    @Override public boolean clear(int x, int y, int z) { return clear(at(x, y, z)); }
    boolean clear(BlockPos p) {
        var s = level.getBlockState(p); boolean ours = s.getBlock() instanceof ModuleBlock; if (p.equals(core.getBlockPos()) || !ours && !natural(p, s)) return false; var who = FakePlayerFactory.get(level, owner());
        if (!level.mayInteract(who, p) || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, p, s, who)).isCanceled()) return false;
        if (!ours) for (var d : Block.getDrops(s, level, p, null)) if (d.isComponentsPatchEmpty()) core.store.add(Store.key(d.getItem()), d.getCount());
        var left = s.getFluidState().createLegacyBlock(); if (left.isAir() && core.wet(p)) left = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(); if (!level.setBlock(p, left, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return false; told(p, s.getBlock() instanceof ModuleBlock m ? m.kind : Kind.HULL); return true;
    }
    @Override public boolean salvage(int x, int y, int z) { if (!(level.getBlockState(at(x, y, z)).getBlock() instanceof ModuleBlock m)) return false; var i = Store.key(Atlas.module(m.kind).asItem()); if (core.store.total() >= core.store.limit()) return false; if (!clear(x, y, z)) return false; core.store.add(i, 1); return true; }
    private GameProfile owner() { return core.owner(); }
    @Override public boolean pay(long eu) { var f = core.facility(); return f != null && f.consume(core.getBlockPos(), eu, true) >= eu && f.consume(core.getBlockPos(), eu, false) >= eu; }
    static String item(String good) { return good.indexOf(':') < 0 ? Atlas.ID + ":" + good : good; }
    @Override public boolean take(String g, int n) { var i = item(g); return core.store.has(i) >= n && core.store.remove(i, n) == n; }
    @Override public boolean give(String g, int n) { if (core.store.limit() - core.store.total() < n) return false; core.store.add(item(g), n); return true; }
}
