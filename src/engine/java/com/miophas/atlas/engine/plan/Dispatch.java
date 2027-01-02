// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plan;

import java.util.List;
import java.util.Map;

/**
 * Who sends what to whom. Each station says what it wants to have; nobody has to draw a route. A station gives away only what it does
 * not want itself, and it goes for the emptiest shelf first. A shelf that is still three quarters full waits: a capsule for one ingot
 * is a waste of energy.
 */
public final class Dispatch {
    /** {@code coming}: on the way to this station, or loaded for it. {@code room}: how much more it can hold in all. */
    public record Stand(Map<String, Long> has, Map<String, Long> wants, Map<String, Long> coming, long room) { }
    public record Load(int to, String item, long count) { }
    private Dispatch() { }

    /** The next load of station {@code from}, or null. {@code most}: what one capsule holds. {@code open}: whether a station can take anything now. */
    public static Load next(List<Stand> all, int from, long most, java.util.function.IntPredicate open) {
        var me = all.get(from); Load best = null; double least = 2;
        for (int i = 0; i < all.size(); i++) { if (i == from || !open.test(i)) continue; var s = all.get(i); long room = s.room; for (long n : s.coming.values()) room -= n; if (room <= 0) continue;
            for (var w : s.wants.entrySet()) { long want = w.getValue(), there = s.has.getOrDefault(w.getKey(), 0L) + s.coming.getOrDefault(w.getKey(), 0L), lack = want - there; if (lack <= 0 || lack * 4 < want) continue;
                long spare = me.has.getOrDefault(w.getKey(), 0L) - me.wants.getOrDefault(w.getKey(), 0L), n = Math.min(Math.min(lack, spare), Math.min(room, most)); if (n <= 0) continue; double full = (double) there / want;
                if (full < least - 1e-9 || full < least + 1e-9 && best != null && (n > best.count || n == best.count && w.getKey().compareTo(best.item) < 0)) { least = Math.min(least, full); best = new Load(i, w.getKey(), n); } } }
        return best;
    }
}
