// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** One shared ray and loop budget. The input banks have already been sorted by range. */
final class WorkshopBudget {
    private WorkshopBudget() {}

    interface Bank {
        double distance();
        Kind kind();
        default Vec3 center() { return Vec3.ZERO; }
    }

    interface Loop extends Bank {
        Layer layer();
        double score();
        default Object event() { return layer(); }
        default Object bank() { return kind(); }
    }

    static <T extends Bank> List<T> probes(List<T> banks, int limit) {
        return probes(banks, limit, Vec3.ZERO);
    }

    static <T extends Bank> List<T> probes(List<T> banks, int limit, Vec3 ears) {
        if (limit <= 0) return List.of();
        if (banks.size() <= limit) return banks;
        var selected = new ArrayList<T>(limit);
        var represented = EnumSet.noneOf(Kind.class);
        int ranges = 0;
        // Preserve an audible exterior even when close rooms contain many independent banks.
        for (T bank : banks) {
            int bit = bank.distance() <= 4 ? 1 : bank.distance() < 23 ? 2 : 4;
            if ((ranges & bit) != 0) continue;
            ranges |= bit;
            represented.add(bank.kind());
            selected.add(bank);
            if (selected.size() == limit || ranges == 7) break;
        }
        // A row of identical motors cannot use every probe before a neighbouring press is considered.
        for (T bank : banks) {
            if (selected.size() == limit) break;
            if (represented.add(bank.kind())) selected.add(bank);
        }
        // After process diversity, one spare probe can reach a second distant direction.
        // Use horizontal bearings. A second row behind the first is not a separate direction.
        if (selected.size() < limit && (ranges & 4) != 0) {
            T far = null;
            int distant = 0;
            for (T bank : selected) if (bank.distance() >= 23) { far = bank; distant++; }
            if (distant == 1) {
                double ax = far.center().x - ears.x, az = far.center().z - ears.z;
                double norm = Math.sqrt(ax * ax + az * az);
                // Take the closest distinct bearing before a more distant, almost inaudible bank.
                double threshold = Math.cos(Math.PI / 6);
                for (T bank : banks) {
                    if (bank == far || bank.distance() < 23) continue;
                    double x = bank.center().x - ears.x, z = bank.center().z - ears.z;
                    double den = norm * Math.sqrt(x * x + z * z);
                    if (den <= 1e-8) continue;
                    double cos = (x * ax + z * az) / den;
                    if (cos <= threshold) {
                        selected.add(bank);
                        break;
                    }
                }
            }
        }
        for (T bank : banks) {
            if (selected.size() == limit) break;
            if (!selected.contains(bank)) selected.add(bank);
        }
        return selected;
    }

    static <T extends Loop> void rank(List<T> loops, int limit, int perSound) {
        if (limit <= 0 || perSound <= 0) { loops.clear(); return; }
        loops.sort(Comparator.comparingDouble(Loop::score).reversed());
        var counts = new HashMap<Object, Integer>();
        var kinds = EnumSet.noneOf(Kind.class);
        var banks = new HashSet<Object>();
        var chosen = new ArrayList<T>(limit);
        // Reserve only beds that are a bank's sole representation. A third local bank must
        // not evict every audible room tone merely because all three offer direct layers.
        int spareBeds = perSound;
        for (T t : loops)
            if (t.layer() == Layer.AMBIENT && !hasDirect(loops, t)) spareBeds--;
        // First preserve distinct processes, then other physical rooms, then local detail.
        // Enforce the event cap on admission: a rejected layer can still have an alternative.
        for (int pass = 0; pass < 3 && chosen.size() < limit; pass++) {
            if (pass == 2) loops.sort(Comparator.<T>comparingInt(t ->
                t.layer() == Layer.AMBIENT && t.distance() < 11 ? 1 : 0).thenComparingDouble(Loop::distance));
            for (T t : loops) {
                if (pass == 0 && kinds.contains(t.kind()) || pass == 1 && banks.contains(t.bank())) continue;
                if (counts.getOrDefault(t.event(), 0) >= perSound) continue;
                if (pass == 2 && chosen.contains(t)) continue;
                if (pass < 2 && t.layer() == Layer.AMBIENT && hasDirect(loops, t)) {
                    if (spareBeds <= 0) continue;
                    spareBeds--;
                }
                counts.merge(t.event(), 1, Integer::sum);
                kinds.add(t.kind());
                banks.add(t.bank());
                chosen.add(t);
                if (chosen.size() == limit) break;
            }
        }
        // Merge with ordinary sound profiles by actual distance.
        loops.clear();
        loops.addAll(chosen);
        loops.sort(Comparator.comparingDouble(Loop::distance));
    }

    static boolean hasDirect(List<? extends Loop> loops, Loop source) {
        for (Loop v : loops)
            if (v.layer() != Layer.AMBIENT && v.bank().equals(source.bank())) return true;
        return false;
    }

    static float scale(double squaredGain) {
        return (float)(.87 / Math.sqrt(Math.max(.87 * .87, squaredGain)));
    }
}
