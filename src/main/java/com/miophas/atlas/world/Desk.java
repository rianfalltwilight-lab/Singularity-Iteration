// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plan.Dispatch;
import com.miophas.atlas.engine.plan.Ledger;
import com.miophas.atlas.engine.plant.Freight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** The part of a freight station that knows the others: what it wants to have, what it is about to send, and how many times it has sent and received. */
public final class Desk implements Freight, Ledger.Shelf {
    /** Items in one capsule, EU for one of them at the start, EU for it and each block of the way, the part of all that which the brakes give back, and blocks a tick. */
    public static final long MOST = 16_384; private static final double BASE = 8, WAY = 0.01, BACK = 0.3, SPEED = 10; private static final int KINDS = 64, SHOWN = 256;
    private final CoreEntity core; String id = ""; long sent, got; final Map<String, Long> wants = new TreeMap<>(); Dispatch.Load load; Desk to; private Freights net; private Ledger.Post post; private int look; private boolean sky, full;
    Desk(CoreEntity c) { core = c; }
    Store store() { return core.store; } BlockPos at() { return core.getBlockPos(); } String owner() { return core.owner().getId().toString(); }
    /** Whether others may send something here now. */
    boolean open() { return core.whole() && core.plant().ordered() && sky && !core.isRemoved(); }
    @Override public long take(String item, long n) { return store().remove(item, n); }
    @Override public void put(String item, long n) { store().force(item, n); }

    /** Once after loading, before anything else, and then a look at the sky now and then. */
    void tick(ServerLevel l) {
        if (net == null) { var n = Freights.of(l); if (id.isEmpty()) { var k = n.book.known(at().asLong()); if (k != null && !n.desks.containsKey(k)) { id = k; sent = got = 0; } } var other = n.desks.get(id); if (id.isEmpty() || other != null && other != this && !other.core.isRemoved()) { id = UUID.randomUUID().toString(); sent = got = 0; } net = n; post = n.book.settle(id, owner(), at().asLong(), sent, got, this); sent = post.sent; got = post.got; n.desks.put(id, this); n.touch(); core.setChanged(); }
        if (look % 20 == 0) { var p = core.place(0, 15, 0); sky = l.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) <= p.getY() + 1; post.owner = owner(); } look++;
    }
    void left() { if (net != null) net.desks.remove(id, this); net = null; }
    /** The station is taken down. What comes for it turns round. */
    void retire() { if (net != null) { net.book.retire(id); net.touch(); } }

    private static double way(BlockPos a, BlockPos b) { return Math.sqrt(a.distSqr(b)); }
    private static double cost(long n, double way) { return n * (BASE + WAY * way); }
    @Override public double price() {
        if (net == null || !net.works()) return 0;
        if (load != null && (to.core.isRemoved() || !to.open() || store().has(load.item()) <= 0)) load = null;
        if (load == null && look % 10 == 0) { var n = net.next(this); if (n != null) { to = n.getKey(); load = n.getValue(); } } return load == null ? 0 : cost(Math.min(load.count(), store().has(load.item())), way(at(), to.at()));
    }
    @Override public void launched() {
        var q = load; load = null; if (q == null || net == null) return; long n = store().remove(q.item(), q.count()); if (n <= 0) return; net.book.launch(post, to.id, q.item(), n, Math.max(80, (int) (way(at(), to.at()) / SPEED))); sent = post.sent; net.touch();
    }
    @Override public boolean arriving() { var f = net == null ? null : net.book.above(id); full = f != null && store().limit() - store().total() < f.count; return f != null && !full; }
    @Override public double landed() { var f = net == null ? null : net.book.above(id); if (f == null) return 0; store().force(f.item, f.count); net.book.land(post, f); got = post.got; net.touch(); var a = net.book.posts.get(f.from); return BACK * cost(f.count, a == null ? 0 : way(at(), BlockPos.of(a.at))); }
    @Override public boolean sky() { return sky; }
    /** Whether something waits above because there is no room for it. */
    boolean full() { return full; }
    void want(String item, long n) { if (n <= 0) wants.remove(item); else if (wants.containsKey(item) || wants.size() < KINDS) wants.put(item, n); }

    // ---- what the window shows
    void report(CompoundTag t) {
        var w = new ListTag(); var coming = net == null ? Map.<String, Long>of() : net.book.coming(id); for (var e : wants.entrySet()) { var q = new CompoundTag(); q.putString("item", e.getKey()); q.putLong("want", e.getValue()); q.putLong("has", store().has(e.getKey())); q.putLong("coming", coming.getOrDefault(e.getKey(), 0L)); w.add(q); } t.put("wants", w);
        var spare = new HashMap<String, Long>(); int n = 0, air = 0; if (net != null) { for (var d : net.desks.values()) if (d.owner().equals(owner())) { n++; if (d != this) d.store().all().forEach((k, v) -> { long s = v - d.wants.getOrDefault(k, 0L); if (s > 0) spare.merge(k, s, Long::sum); }); } for (var f : net.book.flights) if (f.owner.equals(owner())) air++; }
        var s = new CompoundTag(); List<Map.Entry<String, Long>> l = new ArrayList<>(spare.entrySet()); l.sort(Comparator.comparingLong((Map.Entry<String, Long> e) -> -e.getValue()).thenComparing(Map.Entry::getKey)); for (int i = 0; i < Math.min(SHOWN, l.size()); i++) s.putLong(l.get(i).getKey(), l.get(i).getValue()); t.put("spare", s); t.putInt("stations", n); t.putInt("air", air);
        if (load != null && to != null) { var q = new CompoundTag(); q.putString("item", load.item()); q.putLong("count", load.count()); q.putInt("x", to.at().getX()); q.putInt("z", to.at().getZ()); t.put("load", q); }
    }
    CompoundTag save() { var t = new CompoundTag(); t.putString("id", id); t.putLong("sent", sent); t.putLong("got", got); var w = new CompoundTag(); wants.forEach(w::putLong); t.put("wants", w); return t; }
    void load(CompoundTag t) { id = t.getString("id"); sent = t.getLong("sent"); got = t.getLong("got"); wants.clear(); var w = t.getCompound("wants"); for (var k : w.getAllKeys()) wants.put(k, w.getLong(k)); }
}
