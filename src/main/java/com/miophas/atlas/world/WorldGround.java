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
    static boolean natural(BlockState s) { return s.is(Atlas.NATURAL) && !s.hasBlockEntity(); }

    @Override public Look look(int x, int y, int z, int what) {
        var p = at(x, y, z); if (level.isOutsideBuildHeight(p)) return Look.DENIED; var c = chunk(p); if (c == null) return Look.AWAY; var s = c.getBlockState(p); if (p.equals(core.getBlockPos())) return Look.KEEP; if (s.isAir()) return Look.FREE;
        var k = Kind.ALL[what & 255]; boolean strict = plan.drawing().opens.contains(LongMap.key(x, y, z));
        if (s.getBlock() instanceof ModuleBlock m) return m.kind == k ? k.turn != Kind.Turn.SIDE || m.form(s) == k.turnedForm(what >> 8, turn) ? Look.RIGHT : Look.OURS : Plans.fits(k, strict, s) ? Look.KEEP : Look.OURS;
        if (s.getBlock() instanceof CoreBlock) return Look.FOREIGN; if (s.canBeReplaced() && !s.hasBlockEntity()) return Look.SOFT; if (s.getDestroySpeed(level, p) < 0) return Look.DENIED; if (natural(s)) return Look.EARTH; return Plans.fits(k, strict, s) ? Look.KEEP : Look.FOREIGN;
    }
    @Override public boolean place(int x, int y, int z, int what) {
        var p = at(x, y, z); var k = Kind.ALL[what & 255]; var block = Atlas.module(k); var s = block.with(block.defaultBlockState(), k.turnedForm(what >> 8, turn)); var who = FakePlayerFactory.get(level, owner()); var was = BlockSnapshot.create(level.dimension(), level, p);
        if (!level.mayInteract(who, p) || !level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return false; if (EventHooks.onBlockPlace(who, was, Direction.UP)) { was.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); return false; } return true;
    }
    @Override public boolean clear(int x, int y, int z) {
        var p = at(x, y, z); var s = level.getBlockState(p); boolean ours = s.getBlock() instanceof ModuleBlock; if (p.equals(core.getBlockPos()) || !ours && !natural(s)) return false; var who = FakePlayerFactory.get(level, owner());
        if (!level.mayInteract(who, p) || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, p, s, who)).isCanceled()) return false;
        if (!ours) for (var d : Block.getDrops(s, level, p, null)) if (d.isComponentsPatchEmpty()) core.store.add(Store.key(d.getItem()), d.getCount());
        return level.setBlock(p, s.getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
    @Override public boolean salvage(int x, int y, int z) { var i = Store.key(level.getBlockState(at(x, y, z)).getBlock().asItem()); if (core.store.total() >= core.store.limit()) return false; if (!clear(x, y, z)) return false; core.store.add(i, 1); return true; }
    private GameProfile owner() { return core.owner(); }
    @Override public boolean pay(long eu) { var f = core.facility(); return f != null && f.consume(core.getBlockPos(), eu, true) >= eu && f.consume(core.getBlockPos(), eu, false) >= eu; }
    private static String item(String good) { return good.indexOf(':') < 0 ? Atlas.ID + ":" + good : good; }
    @Override public boolean take(String g, int n) { var i = item(g); return core.store.has(i) >= n && core.store.remove(i, n) == n; }
    @Override public boolean give(String g, int n) { if (core.store.limit() - core.store.total() < n) return false; core.store.add(item(g), n); return true; }
}
