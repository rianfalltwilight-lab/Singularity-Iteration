// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.lab;

import com.miophas.atlas.engine.plant.Plant;
import java.util.function.DoubleConsumer;

/** What happens in a laboratory run: "2:start 130:stop 90:demand=1e9 200:trip 0:missing=hall/1". */
final class Script {
    private Script() { }
    static DoubleConsumer of(String text, Plant plant, Bench b) {
        var parts = text.isBlank() ? new String[0] : text.trim().split("\\s+"); var done = new boolean[parts.length];
        return now -> { for (int i = 0; i < parts.length; i++) { int c = parts[i].indexOf(':'); if (done[i] || now < Double.parseDouble(parts[i].substring(0, c))) continue; done[i] = true; var w = parts[i].substring(c + 1).split("=");
            switch (w[0]) { case "start" -> plant.order(true); case "stop" -> plant.order(false); case "trip" -> plant.trip(); case "demand" -> b.demand = Double.parseDouble(w[1]); case "day" -> b.day = Double.parseDouble(w[1]); case "capacity" -> b.capacity = Double.parseDouble(w[1]); case "feed" -> b.feed = Double.parseDouble(w[1]); case "stored" -> b.stored = Double.parseDouble(w[1]);
                case "stream" -> b.stream = Double.parseDouble(w[1]); case "height" -> b.height = Double.parseDouble(w[1]); case "way" -> b.way = Double.parseDouble(w[1]); case "tide" -> b.tide = Double.parseDouble(w[1]); case "strength" -> b.strength = Double.parseDouble(w[1]); case "waves" -> b.waves = Double.parseDouble(w[1]); case "pool" -> b.pool = Double.parseDouble(w[1]); case "draw" -> b.drawn = Double.parseDouble(w[1]);
                case "set" -> { var q = w[1].split(","); var m = new java.util.HashMap<String, Double>(); plant.save(m); m.put(q[0], Double.parseDouble(q[1])); plant.load(m); }
                case "open" -> b.open = true; case "close" -> b.open = false; case "missing" -> b.missing.add(w[1]); case "back" -> b.missing.remove(w[1]); case "light" -> b.light = Double.parseDouble(w[1]); case "line", "rank", "off", "on" -> { var q = w[1].split(","); int k = Integer.parseInt(q[0]); switch (w[0]) { case "line" -> b.need[k] = Double.parseDouble(q[1]); case "rank" -> b.rank[k] = Integer.parseInt(q[1]); default -> b.off[k] = w[0].equals("off"); } } default -> throw new IllegalArgumentException(parts[i]); } } };
    }
}
