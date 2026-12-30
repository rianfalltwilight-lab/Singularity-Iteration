// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;

/** One production envelope per physical bank. No timeline, sound generation or inferred inventory links. */
final class WorkshopFlow {
    private double work, matchedChange, fullness, onset;
    private boolean initialized;
    private int last;

    static double effort(WorkshopSource source) {
        if (!source.active()) return 0;
        double value = switch (source) {
            case WorkshopSource.Cyclone c -> c.grinding() ? c.speed() : 0;
            case WorkshopSource.Press p -> p.pressing() ? 1 : 0;
            case WorkshopSource.Centrifuge c -> c.processing() ? c.speed() : 0;
            case WorkshopSource.Engine e -> e.output() > 0 ? e.load() : 0;
            case WorkshopSource.Plant p -> p.load();
            case WorkshopSource.Mill m -> 1;
            case WorkshopSource.Former f -> 1;
            case WorkshopSource.Action a -> 0;
        };
        return Double.isFinite(value) ? Math.clamp(value, 0, 1) : 0;
    }

    void add(WorkshopSource now, WorkshopSource previous) {
        double next = effort(now);
        work += next;
        // Unseen tiles joining the scan are a baseline. Never announce a chunk or camera move.
        if (previous != null) matchedChange += next - effort(previous);
    }

    void commit(int active, int tick) {
        int elapsed = tick - last;
        boolean fresh = !initialized || elapsed <= 0 || elapsed > 20;
        double target = active == 0 ? 0 : Math.clamp(work / active, 0, 1);
        if (active == 0 || fresh) {
            fullness = target;
            onset = 0;
        } else {
            // Fast pickup, slower release across gaps between real strokes.
            fullness += (target - fullness) * -Math.expm1(-elapsed / (target > fullness ? 12. : 34.));
            double attack = Math.clamp(matchedChange / Math.max(1., work), 0, 1);
            onset = Math.max(onset * Math.exp(-elapsed / 27.), attack * Math.sqrt(target));
            if (work == 0) onset = 0;
        }
        initialized = true;
        last = tick;
        work = matchedChange = 0;
    }

    double fullness() { return fullness; }
    double onset() { return onset; }

    // A real new process briefly leaves space in its neighbours. Restrict influence to audible loops.
    double priority(float level) {
        return onset * MaceratorMix.smooth((level - .012) / .15);
    }

    double trim(Layer layer, double foreground, double separation) {
        double rival = Math.max(0, foreground - onset) * MaceratorMix.smooth((18 - separation) / 10);
        double idle = 1 - fullness;
        return switch (layer) {
            case AMBIENT -> (1 - .40 * idle) * (1 - .14 * rival);
            case ROTOR, SPINDLE, CASING, FAN -> (1 - .16 * idle) * (1 - .16 * rival);
            // Keep pump and heater audible when charging independently of processing.
            case HEATER, PUMP, COMBUSTION, EXHAUST -> 1 - .08 * rival;
            default -> 1 - .19 * rival;
        };
    }
}
