// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plan;

import java.util.*;

/**
 * The floor of the factory: orders, and stations that work on them side by side. The store is the only place where goods are: a
 * station takes what it needs when it begins and puts what it made back when it is done; so goods are never in two places, and when the
 * work is stopped half way everything that was taken is given back.
 */
public final class Shop {
    /** The goods. Both answers are exact: what is taken is gone, what is put is there. */
    public interface Store { long has(String item); /** All or nothing. */ boolean take(Map<String, Long> what); /** True when there was room for all of it. */ boolean put(Map<String, Long> what); Map<String, Long> all(); }
    public static final int TABLES = 6, FURNACES = 2, BATCH = 16, HEAT_BATCH = 64;

    public static final class Order { public final int id; public final Plan plan; final long[] begun, done; Order(int id, Plan plan) { this.id = id; this.plan = plan; begun = new long[plan.jobs().size()]; done = new long[begun.length]; }
        /** How many of what was ordered are still to come. */
        public long left() { long n = plan.count(); for (int i = 0; i < done.length; i++) { var r = plan.jobs().get(i).recipe(); if (r.makes().equals(plan.item())) n -= done[i] * r.count(); } return Math.max(1, n); }
        public double progress() { double a = 0, b = 0; for (int i = 0; i < done.length; i++) { var j = plan.jobs().get(i); double w = j.recipe().ticks(); a += done[i] * w; b += j.times() * w; } return b == 0 ? 1 : a / b; } public boolean finished() { for (int i = 0; i < done.length; i++) if (done[i] < plan.jobs().get(i).times()) return false; return true; } }
    public static final class Station { public final boolean heat; Order order; int job = -1; long times; double left, whole, eu; Map<String, Long> holds = Map.of(), gives = Map.of(); Station(boolean heat) { this.heat = heat; }
        public boolean busy() { return job >= 0; } public double progress() { return busy() ? 1 - left / whole : 0; } public String makes() { return busy() ? order.plan.jobs().get(job).recipe().makes() : ""; } public boolean blocked() { return busy() && left <= 0; } }

    public final List<Station> stations; private final ArrayList<Order> orders = new ArrayList<>(); private int next = 1; private long made; public boolean wanting;
    public Shop() { var l = new ArrayList<Station>(); for (int i = 0; i < TABLES + FURNACES; i++) l.add(new Station(i >= TABLES)); stations = List.copyOf(l); }
    public List<Order> orders() { return Collections.unmodifiableList(orders); }
    public long made() { return made; }
    public Order add(Plan plan) { if (!plan.ready()) throw new IllegalArgumentException("not ready"); var o = new Order(next++, plan); orders.add(o); return o; }

    /** Takes an order back; what its stations hold goes into the store again. False when there is no room for it: then nothing changes. */
    public boolean cancel(int id, Store store) {
        for (var s : stations) if (s.busy() && s.order.id == id) { if (!store.put(s.holds)) return false; s.order.begun[s.job] -= s.times; clear(s); } return orders.removeIf(o -> o.id == id);
    }
    private static void clear(Station s) { s.order = null; s.job = -1; s.holds = s.gives = Map.of(); s.left = 0; }

    /** One tick. {@code pay}: asks for EU and gets what there is. {@code speed}: work of a tick. Returns the EU used. */
    public double step(Store store, java.util.function.DoubleUnaryOperator pay, double speed) {
        double used = 0; wanting = false;
        for (var s : stations) { if (!s.busy()) begin(s, store); if (!s.busy()) continue;
            if (s.left > 0) { double step = Math.min(speed, s.left), need = s.eu * step / s.whole, got = need <= 0 ? 0 : pay.applyAsDouble(need); used += got; if (need > 0 && got < need * 0.999) wanting = true; s.left -= need <= 0 ? step : step * Math.min(1, got / need); if (s.left < 1e-9) s.left = 0; }
            if (s.left <= 0 && store.put(s.gives)) { s.order.done[s.job] += s.times; made += s.times; clear(s); } }
        orders.removeIf(Order::finished); return used;
    }
    private void begin(Station s, Store store) {
        for (var o : orders) for (int i = 0; i < o.begun.length; i++) { var j = o.plan.jobs().get(i); if (j.recipe().heat() != s.heat || o.begun[i] >= j.times()) continue; boolean ok = true; for (int a : j.after()) ok &= o.done[a] >= o.plan.jobs().get(a).times(); if (!ok) continue;
            long n = Math.min(s.heat ? HEAT_BATCH : BATCH, j.times() - o.begun[i]); var what = share(j, o.begun[i], n); if (!store.take(what)) continue;
            s.order = o; s.job = i; s.times = n; s.holds = what; var g = new HashMap<String, Long>(); g.put(j.recipe().makes(), n * j.recipe().count()); j.recipe().also().forEach((k, v) -> g.merge(k, n * v, Long::sum)); s.gives = g; s.whole = s.left = Math.max(1, j.recipe().ticks()) * (s.heat ? 1 : 1 + (n - 1) * 0.25); s.eu = j.recipe().eu() * n; o.begun[i] += n; return; }
    }
    /** What the crafts {@code from .. from + n} of a job use, so that all shares together are exactly what the plan says. */
    static Map<String, Long> share(Plan.Job j, long from, long n) { var o = new HashMap<String, Long>(); j.uses().forEach((k, v) -> { long a = part(v, from, j.times()), b = part(v, from + n, j.times()); if (b > a) o.put(k, b - a); }); return o; }
    private static long part(long all, long at, long of) { return Math.floorDiv(Math.multiplyExact(all, at) + of - 1, of); }

    // ---- saving: whatever a station holds is given back to the store on loading, and its work begins again; orders are planned again by their item and count
    public List<Map<String, Long>> held() { var l = new ArrayList<Map<String, Long>>(); for (var s : stations) if (s.busy()) l.add(s.holds); return l; }
}
