package com.miophas.atlas.engine.plan;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.atlas.engine.plan.Dispatch.*;
import com.miophas.atlas.engine.plant.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Stations that send to each other: nothing is lost or doubled, whoever can be served is served, and it comes to rest. */
class DispatchTest {
    private static final String[] GOODS = {"iron", "copper", "gold", "coal"};
    private static final class Flight { int from, to, left; String item; long count; }
    /** A network as the mod keeps it: shelves, wishes and flights, with a real plant in each station. */
    private static final class Net {
        final List<Map<String, Long>> has = new ArrayList<>(), wants = new ArrayList<>(); final List<Flight> flights = new ArrayList<>(); final Load[] load; final FreightPlant[] plant; final Yard[] yard; final boolean[] sky, full; int starts;
        Net(int n) { load = new Load[n]; plant = new FreightPlant[n]; yard = new Yard[n]; sky = new boolean[n]; full = new boolean[n]; for (int i = 0; i < n; i++) { int me = i; sky[i] = true; has.add(new HashMap<>()); wants.add(new HashMap<>()); plant[i] = new FreightPlant(); plant[i].order(true); yard[i] = new Yard(1e7, 1e9) { @Override public Freight freight() { return at(me); } }; yard[i].feed = 50_000; } }
        List<Stand> stands() { var l = new ArrayList<Stand>(); for (int i = 0; i < has.size(); i++) { var c = new HashMap<String, Long>(); for (var f : flights) if (f.to == i) c.merge(f.item, f.count, Long::sum); for (var q : load) if (q != null && q.to() == i) c.merge(q.item(), q.count(), Long::sum); l.add(new Stand(has.get(i), wants.get(i), c, 1L << 40)); } return l; }
        Freight at(int me) { return new Freight() {
            @Override public double price() { if (load[me] == null) load[me] = Dispatch.next(stands(), me, 512, i -> !full[i]); if (load[me] != null && has.get(me).getOrDefault(load[me].item(), 0L) <= 0) load[me] = null; return load[me] == null ? 0 : load[me].count() * 100.0; }
            @Override public void launched() { var q = load[me]; load[me] = null; if (q == null) return; long n = Math.min(q.count(), has.get(me).getOrDefault(q.item(), 0L)); if (n <= 0) return; has.get(me).merge(q.item(), -n, Long::sum); var f = new Flight(); f.from = me; f.to = q.to(); f.item = q.item(); f.count = n; f.left = 100; flights.add(f); starts++; }
            @Override public boolean arriving() { return !full[me] && flights.stream().anyMatch(f -> f.to == me && f.left <= 0); }
            @Override public double landed() { var f = flights.stream().filter(q -> q.to == me && q.left <= 0).findFirst().orElse(null); if (f == null) return 0; flights.remove(f); has.get(me).merge(f.item, f.count, Long::sum); return f.count * 30.0; }
            @Override public boolean sky() { return sky[me]; } }; }
        void tick() { for (var f : flights) f.left--; for (int i = 0; i < plant.length; i++) { plant[i].step(yard[i]); yard[i].outside(); } }
        long all(String g) { long n = 0; for (var h : has) n += h.getOrDefault(g, 0L); for (var f : flights) if (f.item.equals(g)) n += f.count; return n; }
    }
    @Test void nothingIsLostAndWhoCanBeServedIsServed() {
        int most = 0; for (int seed = 0; seed < 40; seed++) { var r = new Random(seed); int n = 2 + r.nextInt(6); var net = new Net(n); var sum = new long[4]; for (int i = 0; i < n; i++) for (int g = 0; g < 4; g++) { if (r.nextInt(3) > 0) net.has.get(i).put(GOODS[g], (long) r.nextInt(4000)); if (r.nextInt(3) == 0) net.wants.get(i).put(GOODS[g], 1L + r.nextInt(3000)); } for (int g = 0; g < 4; g++) sum[g] = net.all(GOODS[g]);
            for (int t = 0; t < 24_000; t++) { if (t < 12_000) { int i = r.nextInt(n); if (r.nextInt(400) == 0) net.sky[i] = !net.sky[i]; if (r.nextInt(400) == 0) net.full[i] = !net.full[i]; if (r.nextInt(600) == 0) net.plant[i].order(!net.plant[i].ordered()); if (r.nextInt(300) == 0) { var o = new HashMap<String, Double>(); net.plant[i].save(o); net.plant[i] = new FreightPlant(); net.plant[i].load(o); net.load[i] = null; } if (r.nextInt(500) == 0) net.yard[i].stored = 0; }
                else if (t == 12_000) for (int i = 0; i < n; i++) { net.sky[i] = true; net.full[i] = false; net.plant[i].order(true); net.yard[i].stored = 1e8; }
                net.tick(); if (t % 50 == 0) for (int g = 0; g < 4; g++) assertEquals(sum[g], net.all(GOODS[g]), "seed " + seed + " tick " + t + " " + GOODS[g]); }
            assertTrue(net.flights.isEmpty(), "seed " + seed + ": still in the air"); most = Math.max(most, net.starts);
            for (int i = 0; i < n; i++) for (var w : net.wants.get(i).entrySet()) { long there = net.has.get(i).getOrDefault(w.getKey(), 0L), spare = 0; for (int k = 0; k < n; k++) if (k != i) spare += Math.max(0, net.has.get(k).getOrDefault(w.getKey(), 0L) - net.wants.get(k).getOrDefault(w.getKey(), 0L)); assertTrue(there * 4 > w.getValue() * 3 || spare == 0, "seed " + seed + ": station " + i + " has " + there + " of " + w.getValue() + " " + w.getKey() + " while others have " + spare + " to spare"); } }
        System.out.println("freight: at most " + most + " starts for one network, everything in its place");
    }
    @Test void oneStationSendsSoMuch() { var net = new Net(2); net.has.get(0).put("iron", 1_000_000L); net.wants.get(1).put("iron", 1_000_000L); net.yard[0].feed = 1e6; for (int t = 0; t < 12_000; t++) net.tick(); System.out.printf("freight: %.1f capsules a minute from one station to another%n", net.starts / 10.0); assertTrue(net.starts > 60); }

    /** A station as it lies on disk, and how far the book was for it. */
    private record Saved(Map<String, Long> has, long sent, long got) { }
    private static final class Shop implements Ledger.Shelf { Map<String, Long> has = new HashMap<>(); long sent, got; Ledger.Post post; boolean loaded = true; @Override public long take(String item, long n) { long h = has.getOrDefault(item, 0L), out = Math.min(h, n); has.put(item, h - out); return out; } @Override public void put(String item, long n) { has.merge(item, n, Long::sum); } }
    /**
     * The power fails at any moment. The book is as new as it can be; every station is as old as its chunk was. All that is known
     * afterwards must be what was there before, for every kind of goods, to the last piece.
     */
    @Test void aCrashLosesNothingAndDoublesNothing() {
        int crashes = 0, moved = 0, most = 0; for (int seed = 0; seed < 300; seed++) { var r = new Random(seed); int n = 2 + r.nextInt(4); var book = new Ledger(); var shops = new Shop[n]; var disk = new Saved[n]; var marks = new long[n][]; var sum = new long[4];
            for (int i = 0; i < n; i++) { shops[i] = new Shop(); for (int g = 0; g < 4; g++) { long k = r.nextInt(3000); shops[i].has.put(GOODS[g], k); sum[g] += k; } disk[i] = new Saved(Map.copyOf(shops[i].has), 0, 0); shops[i].post = book.settle("s" + i, "me", i, 0, 0, shops[i]); }
            for (int t = 0; t < 3000; t++) { int i = r.nextInt(n); var s = shops[i];
                if (s.loaded && r.nextInt(4) == 0) { var item = GOODS[r.nextInt(4)]; long k = s.take(item, 1 + r.nextInt(600)); int to = r.nextInt(n); if (k > 0) { book.launch(s.post, "s" + to, item, k, r.nextInt(40)); s.sent = s.post.sent; moved++; } }
                book.step(); for (int k = 0; k < n; k++) if (shops[k].loaded) { var f = book.above("s" + k); if (f != null && r.nextInt(3) == 0) { shops[k].put(f.item, f.count); book.land(shops[k].post, f); shops[k].got = shops[k].post.got; } }
                // a chunk goes to disk; some time later the book need not know what came before that
                if (s.loaded && r.nextInt(30) == 0) { disk[i] = new Saved(Map.copyOf(s.has), s.sent, s.got); marks[i] = new long[]{t + 20, s.sent, s.got}; } if (marks[i] != null && t > marks[i][0]) { book.forget("s" + i, marks[i][1], marks[i][2]); marks[i] = null; }
                // a chunk leaves with all that is in it, and comes back from disk
                if (r.nextInt(200) == 0) { if (s.loaded) { disk[i] = new Saved(Map.copyOf(s.has), s.sent, s.got); s.loaded = false; } else back(book, s, disk[i], i); }
                if (r.nextInt(400) == 0) { crashes++; var old = book; book = copy(old); for (int k = 0; k < n; k++) { shops[k] = new Shop(); marks[k] = null; shops[k].loaded = false; if (r.nextInt(4) > 0) back(book, shops[k], disk[k], k); } }
                most = Math.max(most, book.moves.size()); }
            for (int i = 0; i < n; i++) if (!shops[i].loaded) back(book, shops[i], disk[i], i); for (int g = 0; g < 4; g++) { long all = 0; for (var s : shops) all += s.has.getOrDefault(GOODS[g], 0L); for (var f : book.flights) if (f.item.equals(GOODS[g])) all += f.count; assertEquals(sum[g], all, "seed " + seed + " " + GOODS[g]); } }
        System.out.println("freight: " + crashes + " crashes among " + moved + " starts, every piece still there; at most " + most + " moves to remember"); assertTrue(crashes > 1000 && most < 1500);
    }
    private static void back(Ledger book, Shop s, Saved d, int i) { s.has = new HashMap<>(d.has); s.loaded = true; s.post = book.settle("s" + i, "me", i, d.sent, d.got, s); s.sent = s.post.sent; s.got = s.post.got; }
    /** As it is read from disk. */
    private static Ledger copy(Ledger a) { var b = new Ledger(); for (var p : a.posts.values()) { var q = new Ledger.Post(p.id, p.owner, p.at); q.sent = p.sent; q.got = p.got; q.gone = p.gone; b.posts.put(p.id, q); } for (var f : a.flights) b.flights.add(new Ledger.Flight(f.from, f.number, f.owner, f.to, f.item, f.count, f.left)); b.moves.addAll(a.moves); return b; }
    @Test void goodsForAStationThatIsGoneTurnBack() {
        var book = new Ledger(); var a = new Shop(); var b = new Shop(); a.post = book.settle("a", "me", 0, 0, 0, a); b.post = book.settle("b", "me", 1, 0, 0, b); book.launch(a.post, "b", "iron", 7, 50); book.retire("b"); book.step(); assertEquals("a", book.flights.getFirst().to);
        book.retire("a"); for (int i = 0; i < 300; i++) book.step(); assertNull(book.above("b")); assertEquals(1, book.flights.size()); book.settle("c", "you", 2, 0, 0, new Shop()); book.step(); assertEquals("a", book.flights.getFirst().to, "never to somebody else"); book.settle("d", "me", 3, 0, 0, new Shop()); book.step(); assertEquals("d", book.flights.getFirst().to);
    }
    /** The power fails before a new station was ever on disk with its name: its place tells who it is, and what it has sent is taken off its shelves. */
    @Test void aNewStationIsKnownByItsPlace() {
        var book = new Ledger(); var a = new Shop(); a.has.put("iron", 100L); a.post = book.settle("a", "me", 42, 0, 0, a); book.settle("b", "me", 43, 0, 0, new Shop()); a.take("iron", 60); book.launch(a.post, "b", "iron", 60, 50);
        var old = new Shop(); old.has.put("iron", 100L); var id = book.known(42); assertEquals("a", id); old.post = book.settle(id, "me", 42, 0, 0, old); assertEquals(40L, old.has.get("iron")); assertEquals(1, old.post.sent); book.retire("a"); assertNull(book.known(42));
    }
}
