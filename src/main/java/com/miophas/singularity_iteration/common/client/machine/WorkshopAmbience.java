// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Collapse fully diffuse rooms into the two existing positional loops. No extra world queries. */
final class WorkshopAmbience {
    private WorkshopAmbience() {}

    interface Bed<T> extends WorkshopBudget.Loop {
        Vec3 point();
        float gain();
        float pitch();
        WorkshopHorizon horizon();
        default WorkshopHorizon heldHorizon() { return null; }
        T blend(Vec3 point, float gain, float pitch, WorkshopHorizon horizon);
    }

    // A nearby bank's quiet foundation can yield to a distant bank that has no direct voice.
    private static <T extends Bed<T>> boolean diffuse(T t, List<T> voices) {
        return t.layer() == Layer.AMBIENT && !WorkshopBudget.hasDirect(voices, t);
    }

    /** Return the number of contributing exterior banks, including those without a dedicated slot. */
    static <T extends Bed<T>> int fold(List<T> voices, Vec3 ears) {
        int count = 0;
        T first = null;
        for (T v : voices) if (diffuse(v, voices)) {
            count++;
            if (first == null || v.score() > first.score()) first = v;
        }
        if (count <= 2) return count;

        // Keep the strongest bank. Favour a separate bearing for the other anchor, even if
        // the two loudest motors sit next to one another. Retained voices get the usual hold bias.
        Vec3 a = first.point().subtract(ears).normalize();
        T second = null;
        double best = -1;
        for (T v : voices) if (v != first && diffuse(v, voices)) {
            double score = v.score() * (1.15 - a.dot(v.point().subtract(ears).normalize()));
            if (score > best) { best = score; second = v; }
        }

        Vec3 b = second.point().subtract(ears).normalize();
        var left = new Group<>(first);
        var right = new Group<>(second);
        // Removing a diffuse bed cannot change any remaining bank's direct voices.
        for (int i = voices.size() - 1; i >= 0; i--) {
            T v = voices.get(i);
            if (!diffuse(v, voices)) continue;
            voices.remove(i);
            Vec3 delta = v.point().subtract(ears);
            boolean withFirst = v == first || v != second && delta.dot(a) >= delta.dot(b);
            (withFirst ? left : right).add(v);
        }
        voices.add(left.mix());
        voices.add(right.mix());
        return count;
    }

    private static final WorkshopHorizon[] TONES = WorkshopHorizon.values();

    private static final class Group<T extends Bed<T>> {
        final T anchor;
        final double[] energy = new double[TONES.length];
        double power, peak, rate, x, y, z;

        Group(T anchor) { this.anchor = anchor; }

        void add(T v) {
            double p = (double)v.gain() * v.gain();
            energy[v.horizon().ordinal()] += p;
            power += p;
            peak = Math.max(peak, p);
            rate += v.pitch() * p;
            x += v.point().x * p;
            y += v.point().y * p;
            z += v.point().z * p;
        }

        T mix() {
            if (power == peak) return anchor;
            // Extra rooms move the apparent source and timbre without multiplying loudness.
            // At most 1.5 times the strongest room's power (+1.76 dB) in this group.
            float gain = (float)Math.sqrt(peak * (1 + .5 * (1 - peak / power)));
            // Direction and character are independent. Hold the current timbre across small load changes.
            WorkshopHorizon tone = anchor.horizon();
            for (var candidate : TONES)
                if (energy[candidate.ordinal()] > energy[tone.ordinal()]) tone = candidate;
            var held = anchor.heldHorizon();
            if (held != null && energy[held.ordinal()] * 1.40 >= energy[tone.ordinal()]) tone = held;
            return anchor.blend(new Vec3(x / power, y / power, z / power), gain, (float)(rate / power), tone);
        }
    }
}
