// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;

/** Client only. State belongs to a physical group and dies with it. No synthetic RPM or production. */
final class WorkshopMotion {
    // Two signed manufacturing tolerances, derived without world seed access or discovery order.
    static long identity(int dimension, long position, String family, String event) {
        long x = position ^ ((long)dimension << 32) ^ (long)family.hashCode() * 0x9e3779b97f4a7c15L ^ event.hashCode();
        x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
        x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
        return x ^ (x >>> 31);
    }

    static final class Frame {
        private long tuning, colour, signature;
        private double torque, pulse;
        // Stable bearing phase per machine, independent of the client scan order and current listener.
        // Periods 3.7..6.85 s keep modulation slow relative to the 10-tick observer cadence.
        void add(long id, WorkshopSource source, long worldTick) {
            add(id, source);
            if (!source.active()) return;
            int period = 74 + (int)((id >>> 18) & 63);
            double phase = ((id >>> 48) & 65535) / 65536.;
            pulse += Math.sin(2 * Math.PI * (phase + Math.floorMod(worldTick, period) / (double)period));
        }
        private int count;

        void add(long id, WorkshopSource source) {
            if (!source.active()) return;
            count++;
            signature += id;
            tuning += (short)id;
            colour += (short)(id >>> 32);
            torque += switch (source) {
                case WorkshopSource.Cyclone c -> c.grinding() ? c.speed() : 0;
                case WorkshopSource.Engine e -> e.load();
                case WorkshopSource.Centrifuge c -> c.processing() ? c.speed() : 0;
                case WorkshopSource.Press p -> p.pressing() ? 1 : 0;
                case WorkshopSource.Plant p -> p.load();
                case WorkshopSource.Mill m -> 1;
                case WorkshopSource.Former f -> 1;
                case WorkshopSource.Action a -> 0;
            };
        }
    }

    private double detune, colour, load, texture, response, bearing;
    // Pin the housing at the first active frame until rest. Joining motors never restart the loop.
    int casing() { return (int)((character >>> 16) & 3); }
    double bearing() { return bearing; }
    private long elapsedTicks;
    private long character;
    private int lastCount;

    // Independent control points per physical bank, never a global oscillator or a random gain jump.
    private double contour(long index) {
        long x = character + 0x9e3779b97f4a7c15L * index;
        x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
        return (short)((x ^ (x >>> 27)) >>> 16) / 32768.;
    }

    double texture() { return texture; }
    double response() { return response; }
    private static boolean mechanical(Layer layer) {
        return switch (layer) {
            case NEAR, GROUP, ROTOR, GRIND, PUMP, PRESS, HEATER, SPINDLE, SEPARATE,
                ROLL, CUT, EXTRUDE, CASING, COMBUSTION, FAN, PROCESS, EXHAUST -> true;
            default -> false;
        };
    }
    private int last;
    private boolean initialized;

    void update(Frame f, int tick) {
        if (f.count == 0) { initialized = false; character = 0; detune = colour = load = texture = response = bearing = 0; return; }
        int elapsed = tick - last;
        if (initialized && elapsed == 0) return;
        boolean fresh = !initialized || elapsed < 0 || elapsed > 20;
        double target = Math.clamp(f.torque / f.count, 0, 1);
        if (fresh) {
            character = f.signature;
            elapsedTicks = 0;
            texture = response = 0;
        } else {
            elapsedTicks += elapsed;
            double u = elapsedTicks / (double)(127 + (character & 127));
            long i = (long)u;
            double curve = contour(i) + (contour(i+1)-contour(i)) * MaceratorMix.smooth(u-i);
            double step = (f.count - lastCount) / (double)Math.max(lastCount, f.count);
            double impulse = Math.clamp(target - load + .65 * step, -1, 1);
            response += (impulse - response) * -Math.expm1(-elapsed / 19.);
            texture = curve * target * MaceratorMix.smooth(elapsedTicks / 80.);
        }
        // Average the independently phased bearings. Hold speed keeps a faint unladen movement.
        double pressure = (f.pulse / f.count) * (.24 + .76 * target);
        bearing += (pressure - bearing) * (fresh ? 1 : -Math.expm1(-elapsed / 7.));
        lastCount = f.count;
        double damping = fresh ? 1 : -Math.expm1(-elapsed / 15.);
        detune += (f.tuning / (32768. * f.count) - detune) * damping;
        colour += (f.colour / (32768. * f.count) - colour) * damping;
        load += (target - load) * (fresh ? 1 : -Math.expm1(-elapsed / (target > load ? 6. : 14.)));
        initialized = true;
        last = tick;
    }

    float pitch(Layer layer, float rate) {
        double bias = switch (layer) {
            case ROTOR, SPINDLE, COMBUSTION -> .018 * detune - .009 * load;
            case GRIND, FAN, SEPARATE, EXHAUST -> .023 * colour;
            case AMBIENT -> .004 * detune;
            default -> .014 * detune;
        };
        if (mechanical(layer)) bias = Math.clamp(bias + .003 * texture - .005 * response + .0016 * bearing, -.029, .029);
        return (float)Math.clamp(rate * (1 + bias), .5, 2);
    }

    float gain(Layer layer, float level) {
        double scale = switch (layer) {
            case ROTOR, SPINDLE, CASING -> .94 + .08 * load + .035 * colour;
            case GRIND, SEPARATE, COMBUSTION -> .96 + .06 * load - .03 * colour;
            default -> 1;
        };
        if (mechanical(layer)) scale = Math.clamp(scale * (1 + .023 * texture + .045 * response + .034 * bearing), .905, 1.095);
        return (float)(level * scale);
    }

    double load() { return load; }
}
