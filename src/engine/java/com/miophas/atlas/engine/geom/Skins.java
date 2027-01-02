// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.engine.geom;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The pictures in use, by number. Every one is a PNG of 32 by 32 under textures/block. */
public final class Skins {
    private static final Map<String, Integer> AT = new HashMap<>(); private static final List<String> ALL = new ArrayList<>();
    private Skins() { }
    public static synchronized int of(String name) { return AT.computeIfAbsent(name, n -> { ALL.add(n); return ALL.size() - 1; }); }
    public static synchronized List<String> all() { return List.copyOf(ALL); }
}
