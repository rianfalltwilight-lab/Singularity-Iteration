// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lab;

import com.miophas.atlas.engine.plan.*;
import java.util.*;

/** A small store and a book of recipes for the laboratory: enough to keep a factory busy. */
public final class Goods implements Shop.Store {
    public final Map<String, Long> all = new HashMap<>();
    @Override public long has(String i) { return all.getOrDefault(i, 0L); }
    @Override public boolean take(Map<String, Long> w) { for (var e : w.entrySet()) if (has(e.getKey()) < e.getValue()) return false; w.forEach((k, v) -> all.merge(k, -v, Long::sum)); return true; }
    @Override public boolean put(Map<String, Long> w) { w.forEach((k, v) -> all.merge(k, v, Long::sum)); return true; }
    @Override public Map<String, Long> all() { return Map.copyOf(all); }
    public static Recipe r(boolean heat, String makes, int n, int ticks, Object... needs) { var l = new ArrayList<Recipe.Need>(); for (int i = 0; i < needs.length; i += 2) l.add(new Recipe.Need(List.of(((String) needs[i]).split("\\|")), (int) needs[i + 1])); return new Recipe(makes, heat, makes, n, l, Map.of(), ticks * 32, ticks); }
    public static final Map<String, List<Recipe>> BOOK = new HashMap<>();
    static { for (var r : List.of(r(true, "iron", 1, 60, "iron_ore", 1), r(true, "copper", 1, 60, "copper_ore", 1), r(false, "plate", 1, 20, "iron", 1), r(false, "wire", 3, 20, "copper", 1), r(false, "planks", 4, 10, "log", 1), r(false, "circuit", 1, 40, "plate", 1, "wire", 6, "redstone", 2), r(false, "case", 1, 40, "plate", 8), r(false, "motor", 1, 40, "iron", 2, "wire", 9), r(false, "machine", 1, 80, "case", 1, "circuit", 2, "motor", 1, "planks|plastic", 4))) BOOK.computeIfAbsent(r.makes(), k -> new ArrayList<>()).add(r); }
    public static List<Recipe> making(String i) { return BOOK.getOrDefault(i, List.of()); }
}
