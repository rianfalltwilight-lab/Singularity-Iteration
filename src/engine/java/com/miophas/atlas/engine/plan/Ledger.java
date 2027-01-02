// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * All goods on their way, and what each station has sent and received lately. A world is saved in pieces and at different times: after
 * a crash a station may be as it was some minutes ago. This book is written to disk in the tick in which it changes, so it is never
 * older than a station, and it can tell each of them what has happened since. Nothing is lost by that and nothing is there twice.
 */
public final class Ledger {
    /** One start or landing. Each station counts its starts and its landings. */
    public record Move(String station, boolean out, long number, String item, long count) { }
    public static final class Flight {
        public final String from, owner, item; public final long number, count; public String to; /** Ticks until it is above its station. */ public int left;
        public Flight(String from, long number, String owner, String to, String item, long count, int left) { this.from = from; this.number = number; this.owner = owner; this.to = to; this.item = item; this.count = count; this.left = left; }
    }
    /** {@code gone}: ticks since it was taken down; -1: it stands. */
    public static final class Post { public final String id; public String owner; public long at, sent, got; public int gone = -1; public Post(String id, String owner, long at) { this.id = id; this.owner = owner; this.at = at; } }
    /** What a station has on its shelves. */
    public interface Shelf { long take(String item, long n); void put(String item, long n); }
    /** So many moves are kept at most, and a station that was taken down is known for so long. */
    private static final int MOST = 20_000, HOUR = 72_000;
    public final Map<String, Post> posts = new LinkedHashMap<>(); public final List<Flight> flights = new ArrayList<>(); public final List<Move> moves = new ArrayList<>();

    /** A station is there (again). Its shelves are brought up to what this book says. Returns its post, with both of its counts. */
    public Post settle(String id, String owner, long at, long sent, long got, Shelf shelf) {
        var p = posts.computeIfAbsent(id, k -> new Post(id, owner, at)); p.owner = owner; p.at = at; p.gone = -1;
        for (var m : moves) if (m.station.equals(id) && m.number > (m.out ? sent : got)) { if (m.out) shelf.take(m.item, m.count); else shelf.put(m.item, m.count); } p.sent = Math.max(p.sent, sent); p.got = Math.max(p.got, got); return p;
    }
    /** The name under which a station at this place is known, or null. A station that was never on disk with its name finds it again here. */
    public String known(long at) { for (var p : posts.values()) if (p.gone < 0 && p.at == at) return p.id; return null; }
    /** The goods have left the shelves of {@code p}. */
    public void launch(Post p, String to, String item, long count, int ticks) { flights.add(new Flight(p.id, ++p.sent, p.owner, to, item, count, ticks)); note(new Move(p.id, true, p.sent, item, count)); }
    /** The goods lie on the shelves of {@code p}. */
    public void land(Post p, Flight f) { if (!flights.remove(f)) throw new IllegalStateException("This flight has landed before"); note(new Move(p.id, false, ++p.got, f.item, f.count)); }
    private void note(Move m) { moves.add(m); if (moves.size() > MOST) moves.removeFirst(); }
    /** The station is on disk with these counts: what came before needs no telling. */
    public void forget(String id, long sent, long got) { moves.removeIf(m -> m.station.equals(id) && m.number <= (m.out ? sent : got)); }
    public void retire(String id) { var p = posts.get(id); if (p != null && p.gone < 0) p.gone = 0; }
    /** What waits above this station, or null. */
    public Flight above(String id) { for (var f : flights) if (f.left <= 0 && f.to.equals(id)) return f; return null; }
    public Map<String, Long> coming(String id) { var m = new HashMap<String, Long>(); for (var f : flights) if (f.to.equals(id)) m.merge(f.item, f.count, Long::sum); return m; }
    /** One tick. What was on its way to a station that is no more turns back, or goes to another one of the same owner; if there is none, it waits. True when something got a new goal. */
    public boolean step() {
        boolean turned = false; for (var f : flights) { if (f.left > 0) f.left--; if (stands(f.to)) continue; String to = stands(f.from) ? f.from : posts.values().stream().filter(p -> p.gone < 0 && p.owner.equals(f.owner)).map(p -> p.id).findFirst().orElse(null); if (to != null) { f.to = to; f.left = Math.max(f.left, 100); turned = true; } }
        for (Iterator<Post> i = posts.values().iterator(); i.hasNext(); ) { var p = i.next(); if (p.gone >= 0 && ++p.gone > HOUR) { i.remove(); moves.removeIf(m -> m.station.equals(p.id)); } } return turned;
    }
    private boolean stands(String id) { var p = posts.get(id); return p != null && p.gone < 0; }
}
