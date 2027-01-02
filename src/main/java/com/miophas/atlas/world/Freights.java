// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plan.Dispatch;
import com.miophas.atlas.engine.plan.Ledger;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

/**
 * The freight stations of one world and the book of all that is under way between them. The book has a file of its own. It is written,
 * in order, after each tick in which goods have left or come; before the chunk of a station goes to disk, this class waits until the
 * book is there. So the book is never older than a station, and {@link Ledger#settle} can put right what a crash has left behind.
 */
final class Freights {
    private static final Logger LOG = LogUtils.getLogger(); private static final int SAFE = 200;
    private static final Map<ServerLevel, Freights> ALL = new WeakHashMap<>();
    private static final ExecutorService DISK = Executors.newSingleThreadExecutor(r -> { var t = new Thread(r, "Atlas freight book"); t.setDaemon(true); return t; });
    /** A station that has gone to disk with these counts. */ private record Mark(long time, long sent, long got) { }
    final Ledger book = new Ledger(); final Map<String, Desk> desks = new LinkedHashMap<>(); private final Map<String, Mark> marks = new HashMap<>(); private final Path file; private Future<?> writing; private boolean hot, broken;

    private Freights(ServerLevel l) { file = DimensionType.getStorageFolder(l.dimension(), l.getServer().getWorldPath(LevelResource.ROOT)).resolve("data").resolve("si_atlas_freight.dat"); read(); }
    static Freights of(ServerLevel l) { return ALL.computeIfAbsent(l, Freights::new); }
    /** Goods have left or come: the book goes to disk at the end of this tick. */
    void touch() { hot = true; }

    static void begin(IEventBus bus) {
        bus.addListener((LevelTickEvent.Post e) -> { if (e.getLevel() instanceof ServerLevel l) { var f = ALL.get(l); if (f != null) f.tick(l); } });
        bus.addListener((ChunkDataEvent.Save e) -> { if (e.getLevel() instanceof ServerLevel l) { var f = ALL.get(l); if (f != null) f.saved(l, e.getChunk().getPos()); } });
        bus.addListener((LevelEvent.Save e) -> { if (e.getLevel() instanceof ServerLevel l) { var f = ALL.get(l); if (f != null && !f.book.posts.isEmpty()) f.write(); } });
        bus.addListener((LevelEvent.Unload e) -> { if (e.getLevel() instanceof ServerLevel l) { var f = ALL.remove(l); if (f != null && !f.book.posts.isEmpty()) { f.write(); f.await(); } } });
    }
    private void tick(ServerLevel l) {
        long now = l.getGameTime(); if (!marks.isEmpty() && now % 20 == 0) marks.entrySet().removeIf(m -> { if (now < m.getValue().time + SAFE) return false; book.forget(m.getKey(), m.getValue().sent, m.getValue().got); return true; });
        // a station that vanished without a word, as after work with a world editor
        if (now % 100 == 0) for (var p : List.copyOf(book.posts.values())) { var at = BlockPos.of(p.at); if (p.gone < 0 && !desks.containsKey(p.id) && l.isLoaded(at) && !(l.getBlockEntity(at) instanceof CoreEntity c && c.desk != null && (c.desk.id.isEmpty() || c.desk.id.equals(p.id)))) { book.retire(p.id); hot = true; } }
        hot |= book.step(); if (hot) { hot = false; write(); }
    }
    private void saved(ServerLevel l, ChunkPos c) { boolean any = false; for (var d : desks.values()) if (new ChunkPos(d.at()).equals(c)) { any = true; var old = marks.get(d.id); if (old == null) marks.put(d.id, new Mark(l.getGameTime(), d.sent, d.got)); } if (!any) return; if (hot) { hot = false; write(); } await(); }

    /** What this station should send next, and to whom. */
    Map.Entry<Desk, Dispatch.Load> next(Desk me) {
        var near = new ArrayList<Desk>(); int from = -1; for (var d : desks.values()) if (d.owner().equals(me.owner())) { if (d == me) from = near.size(); near.add(d); } if (from < 0 || near.size() < 2) return null;
        var all = new ArrayList<Dispatch.Stand>(); for (var d : near) { var coming = book.coming(d.id); for (var q : near) if (q != me && q.load != null && q.to == d) coming.merge(q.load.item(), q.load.count(), Long::sum); all.add(new Dispatch.Stand(d.store().all(), d.wants, coming, d.store().limit() - d.store().total())); }
        var load = Dispatch.next(all, from, Desk.MOST, i -> near.get(i).open()); return load == null ? null : Map.entry(near.get(load.to()), load);
    }

    // ---- the file
    private CompoundTag tag() {
        var t = new CompoundTag(); var p = new ListTag(); for (var q : book.posts.values()) { var e = new CompoundTag(); e.putString("id", q.id); e.putString("owner", q.owner); e.putLong("at", q.at); e.putLong("sent", q.sent); e.putLong("got", q.got); e.putInt("gone", q.gone); p.add(e); } t.put("stations", p);
        var f = new ListTag(); for (var q : book.flights) { var e = new CompoundTag(); e.putString("from", q.from); e.putLong("number", q.number); e.putString("owner", q.owner); e.putString("to", q.to); e.putString("item", q.item); e.putLong("count", q.count); e.putInt("left", q.left); f.add(e); } t.put("flights", f);
        var m = new ListTag(); for (var q : book.moves) { var e = new CompoundTag(); e.putString("station", q.station()); e.putBoolean("out", q.out()); e.putLong("number", q.number()); e.putString("item", q.item()); e.putLong("count", q.count()); m.add(e); } t.put("moves", m); return t;
    }
    private void read() {
        if (!Files.exists(file)) return; try { var t = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            for (var x : t.getList("stations", Tag.TAG_COMPOUND)) { var e = (CompoundTag) x; var p = new Ledger.Post(e.getString("id"), e.getString("owner"), e.getLong("at")); p.sent = e.getLong("sent"); p.got = e.getLong("got"); p.gone = e.getInt("gone"); book.posts.put(p.id, p); }
            for (var x : t.getList("flights", Tag.TAG_COMPOUND)) { var e = (CompoundTag) x; book.flights.add(new Ledger.Flight(e.getString("from"), e.getLong("number"), e.getString("owner"), e.getString("to"), e.getString("item"), e.getLong("count"), e.getInt("left"))); }
            for (var x : t.getList("moves", Tag.TAG_COMPOUND)) { var e = (CompoundTag) x; book.moves.add(new Ledger.Move(e.getString("station"), e.getBoolean("out"), e.getLong("number"), e.getString("item"), e.getLong("count"))); }
        } catch (IOException | RuntimeException e) { broken = true; LOG.error("The book of the freight stations could not be read: {}. No station will send anything until this is put right, and the file is left as it is", file, e); }
    }
    /** Whether goods may travel: not while the book cannot be read or written. */
    boolean works() { return !broken; }
    private void write() {
        if (broken) return; var t = tag(); writing = DISK.submit(() -> { try { Files.createDirectories(file.getParent()); IOUtilities.writeNbtCompressed(t, file); } catch (IOException e) { LOG.error("The book of the freight stations could not be written: {}", file, e); } });
    }
    private void await() { if (writing == null) return; try { writing.get(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } catch (java.util.concurrent.ExecutionException e) { LOG.error("The book of the freight stations could not be written", e); } writing = null; }
}
