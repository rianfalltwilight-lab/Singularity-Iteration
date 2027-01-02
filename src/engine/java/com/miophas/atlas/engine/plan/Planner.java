// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plan;

import java.util.*;

/**
 * Finds out how to make something from what there is. It tries the recipes of an item in turn and takes the first one for which
 * nothing is missing, otherwise the one that misses least. What one step leaves over, the next ones may use. A thing is never made
 * from itself. The work is limited: an order that is too large is refused, it does not stop the server.
 */
public final class Planner {
    private final Recipe.Book book; private final int most; private int steps;
    public Planner(Recipe.Book book, int most) { this.book = book; this.most = most; }

    /** What is there, what was taken of it, what has been made and not used. Undone step by step when a way turns out wrong. */
    private static final class State {
        final Map<String, Long> store, left = new HashMap<>(), missing = new LinkedHashMap<>(); final ArrayList<Made> made = new ArrayList<>(); final ArrayDeque<Runnable> undo = new ArrayDeque<>(); final Map<String, Integer> maker = new HashMap<>();
        final String goal;
        State(Map<String, Long> store, String goal) { this.store = store; this.goal = goal; }
        void change(Map<String, Long> m, String k, long by) { Long had = m.get(k); long now = (had == null ? 0 : had) + by; if (now == 0) m.remove(k); else m.put(k, now); undo.push(() -> { if (had == null) m.remove(k); else m.put(k, had); }); }
        void back(int to) { while (undo.size() > to) undo.pop().run(); }
    }
    private record Made(Recipe recipe, long times, Map<String, Long> uses, TreeSet<Integer> after) { }

    public Plan plan(String item, long count, Map<String, Long> store) {
        steps = 0; var s = new State(store, item); boolean large = false;
        try { make(s, item, count, new HashSet<>(), new HashMap<>(), new TreeSet<>(), 0); } catch (TooLarge x) { large = true; }
        var takes = new LinkedHashMap<String, Long>(); var jobs = new ArrayList<Plan.Job>(); double eu = 0;
        for (var m : s.made) { jobs.add(new Plan.Job(m.recipe, m.times, Map.copyOf(m.uses), List.copyOf(m.after))); eu += m.recipe.eu() * m.times; }
        for (var e : taken(s).entrySet()) takes.put(e.getKey(), e.getValue());
        return new Plan(item, count, List.copyOf(jobs), Collections.unmodifiableMap(takes), Collections.unmodifiableMap(new LinkedHashMap<>(s.missing)), eu, steps, large);
    }
    private static Map<String, Long> taken(State s) { var o = new TreeMap<String, Long>(); for (var e : s.left.entrySet()) if (e.getKey().startsWith("-")) o.put(e.getKey().substring(1), e.getValue()); return o; }
    private static final class TooLarge extends RuntimeException { TooLarge() { super(null, null, false, false); } }

    /** What can be had at once: made before and left over, then from the store. Returns what is still wanted. */
    private static long fetch(State s, String item, long count, Map<String, Long> uses, TreeSet<Integer> after) {
        long over = Math.min(count, s.left.getOrDefault("+" + item, 0L)); if (over > 0) { s.change(s.left, "+" + item, -over); uses.merge(item, over, Long::sum); if (s.maker.containsKey(item)) after.add(s.maker.get(item)); count -= over; }
        if (item.equals(s.goal)) return count;   // what was ordered is never used up to make more of it
        long there = s.store.getOrDefault(item, 0L) - s.left.getOrDefault("-" + item, 0L), t = Math.min(count, Math.max(0, there)); if (t > 0) { s.change(s.left, "-" + item, t); uses.merge(item, t, Long::sum); count -= t; }
        return count;
    }

    /** Gets {@code count} of an item: from the store for a part, made for an order ({@code depth} 0 is always made). Returns how much is missing. */
    private long make(State s, String item, long count, Set<String> open, Map<String, Long> uses, TreeSet<Integer> after, int depth) {
        if (++steps > most) throw new TooLarge();
        if (depth > 0) count = fetch(s, item, count, uses, after); if (count <= 0) return 0;
        if (depth < 48 && open.add(item)) try {
            long best = Long.MAX_VALUE; Recipe choice = null; var list = book.making(item);
            for (var r : list) { int mark = s.undo.size(), jobs = s.made.size(); long lacks = craft(s, r, item, count, open, depth); if (lacks == 0) { give(s, item, count, uses, after); return 0; } if (lacks < best) { best = lacks; choice = r; } s.back(mark); trim(s, jobs); }
            if (choice != null) { craft(s, choice, item, count, open, depth); give(s, item, count, uses, after); return best; }
        } finally { open.remove(item); }
        s.change(s.missing, item, count); uses.merge(item, count, Long::sum); return count;
    }
    private static void trim(State s, int to) { while (s.made.size() > to) s.made.removeLast(); }
    private static void give(State s, String item, long count, Map<String, Long> uses, TreeSet<Integer> after) { s.change(s.left, "+" + item, -count); uses.merge(item, count, Long::sum); after.add(s.maker.get(item)); }

    private long craft(State s, Recipe r, String item, long count, Set<String> open, int depth) {
        long times = (count + r.count() - 1) / r.count(), lacks = 0; var uses = new HashMap<String, Long>(); var after = new TreeSet<Integer>();
        for (var n : r.needs()) { long want = Math.multiplyExact(times, (long) n.count());
            for (var a : n.any()) { want = fetch(s, a, want, uses, after); if (want == 0) break; }      // first what is there, of any kind
            if (want == 0) continue; long least = Long.MAX_VALUE; String which = null;
            for (var a : n.any()) { if (n.any().size() == 1) { which = a; break; } int mark = s.undo.size(), jobs = s.made.size(); var u = new HashMap<String, Long>(); var f = new TreeSet<Integer>(); long l = make(s, a, want, open, u, f, depth + 1); s.back(mark); trim(s, jobs); if (l < least) { least = l; which = a; } if (l == 0) break; if (steps > most) throw new TooLarge(); }
            lacks += make(s, which, want, open, uses, after, depth + 1); }
        int at = s.made.size(); s.made.add(new Made(r, times, uses, after)); Integer had = s.maker.put(item, at); s.undo.push(() -> { if (had == null) s.maker.remove(item); else s.maker.put(item, had); });
        s.change(s.left, "+" + item, times * r.count()); for (var e : r.also().entrySet()) { s.change(s.left, "+" + e.getKey(), times * e.getValue()); Integer h = s.maker.put(e.getKey(), at); s.undo.push(() -> { if (h == null) s.maker.remove(e.getKey()); else s.maker.put(e.getKey(), h); }); }
        return lacks;
    }
}
