// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.plan;

import java.util.List;
import java.util.Map;

/** One way to make something. {@code needs}: for each place what may lie in it. {@code also}: what is left over, such as an empty bucket. */
public record Recipe(String id, boolean heat, String makes, int count, List<Need> needs, Map<String, Integer> also, double eu, int ticks) {
    public record Need(List<String> any, int count) { public Need { any = List.copyOf(any); } }
    public Recipe { needs = List.copyOf(needs); also = Map.copyOf(also); if (count < 1) throw new IllegalArgumentException(id); }

    /** Where recipes are found. The best one first. */
    @FunctionalInterface public interface Book { List<Recipe> making(String item); }
}
