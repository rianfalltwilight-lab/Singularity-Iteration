// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import java.util.List;

/** One control pass over admitted loops. No extra room queries or sound instances. */
final class WorkshopDistrict {
    interface Stem {
        Layer layer();
        float gain();
        double distance();
        Object bank();
        default String spectrumKey() { return ""; }
    }
    // Fractions of loop power below 220 Hz and above 1.5 kHz, measured offline.
    // This estimates masking at control rate, never filters the player's master mix.
    private record Bands(double low, double high) {
        double mid() { return 1 - low - high; }
    }
    private static final Bands BOILER = new Bands(.72,.004), PIPE = new Bands(.73,.008),
        FILL = new Bands(.46,.04), DRAIN = new Bands(.54,.009), TURBINE = new Bands(.50,.12),
        CORE = new Bands(.79,.01), FURNACE = new Bands(.65,.007), AIR = new Bands(.07,.09),
        MILL = new Bands(.02,.08), ORE = new Bands(.32,.005), CRYSTAL = new Bands(.004,.40),
        PUMP = new Bands(.86,.002), SPINDLE = new Bands(.52,.009);

    private static Bands spectrum(Stem s) {
        return switch (s.layer()) {
            case ROTOR -> CORE;
            case FAN, EXHAUST -> AIR;
            case SPINDLE -> SPINDLE;
            case PUMP -> PUMP;
            case GRIND -> switch (s.spectrumKey()) {
                case "crystal" -> CRYSTAL;
                case "iron", "dense" -> ORE;
                default -> MILL;
            };
            case PROCESS -> switch (s.spectrumKey()) {
                case "machine.loop.steam_boiler" -> BOILER;
                case "machine.loop.steam_turbine" -> TURBINE;
                case "machine.loop.pipe_flow" -> PIPE;
                case "machine.loop.tank_fill" -> FILL;
                case "machine.loop.tank_drain" -> DRAIN;
                case "machine.loop.electric_furnace" -> FURNACE;
                case "machine.loop.diesel", "machine.loop.transformer" -> CORE;
                case "machine.loop.pump" -> MILL;
                default -> null;
            };
            default -> null;
        };
    }

    private double focus, sustained, bass, body, presence;
    double overlap() { return Math.max(bass, Math.max(body, presence)); }

    private static double follow(double previous, double power, double scale) {
        double demand = MaceratorMix.smooth((power - .001) / scale);
        return previous + (demand - previous) * (demand > previous ? .071 : .15);
    }

    // Only admitted voices, at most six. Layers of one machine don't compete with each other.
    private void masking(List<? extends Stem> mix) {
        double low = 0, mid = 0, high = 0;
        for (int i = 0; i < mix.size(); i++) {
            Stem a = mix.get(i);
            Bands x = spectrum(a);
            if (x == null) continue;
            for (int j = i + 1; j < mix.size(); j++) {
                Stem b = mix.get(j);
                Bands y = spectrum(b);
                if (y == null || a.bank().equals(b.bank())) continue;
                double common = Math.min(a.gain(), b.gain());
                common *= common;
                low += common * Math.min(x.low, y.low);
                mid += common * Math.min(x.mid(), y.mid());
                high += common * Math.min(x.high, y.high);
            }
        }
        bass = follow(bass, low, .085);
        body = follow(body, mid, .10);
        presence = follow(presence, high, .012);
    }
    private Object lead;
    private double range;

    void reset() {
        lead = null;
        bass = body = presence = 0;
        focus = sustained = range = 0;
    }

    double focus() { return focus; }
    double sustained() { return sustained; }

    // Inputs already include transmission, distance and the existing hold bias.
    void observe(List<? extends Stem> mix) {
        if (mix.isEmpty()) { reset(); return; }
        masking(mix);
        double strongest = 0, detailPower = 0;
        Stem front = null;
        for (var s : mix) {
            if (s.layer() == Layer.AMBIENT) continue;
            if (persistent(s.layer())) detailPower += s.gain() * s.gain();
            double weight = s.gain() * MaceratorMix.smooth((12 - s.distance()) / 8);
            if (s.bank().equals(lead)) weight *= 1.12;
            if (weight > strongest) { strongest = weight; front = s; }
        }
        double target = MaceratorMix.smooth((strongest - .08) / .30);
        focus += (target - focus) * (target > focus ? .48 : .24);
        if (front != null && target > 0) {
            lead = front.bank();
            range = front.distance();
        } else if (focus < .01) lead = null;
        // Slow trim of sustained detail. A single half-second scan cannot pump the mix.
        double stress = MaceratorMix.smooth((detailPower - .035) / .19);
        sustained += (stress - sustained) * (stress > sustained ? .019 : .041);
    }

    private static boolean persistent(Layer l) {
        return switch (l) {
            case GRIND, NEAR, FAN, COMBUSTION, CUT, SEPARATE, SPINDLE, EXTRUDE, ROLL, PROCESS -> true;
            default -> false;
        };
    }

    float gain(Stem s) {
        double trim = persistent(s.layer()) ? 1 - .16 * sustained : 1;
        if (lead != null && !lead.equals(s.bank())) {
            double separation = MaceratorMix.smooth((s.distance() - range) / 7);
            // Preserve the skyline. Close competitors at equal range cross without a hard switch.
            trim *= 1 - focus * separation * (s.layer() == Layer.AMBIENT ? .10 : .34);
        }
        var bands = spectrum(s);
        if (bands != null) {
            double density = .18 * bass * bands.low + .12 * body * bands.mid() + .23 * presence * bands.high;
            // Protect nearby detail continuously, avoiding a gain step when the nearest bank changes.
            double background = MaceratorMix.smooth((s.distance() - 3) / 8);
            trim *= 1 - density * background;
        }
        return (float)(s.gain() * trim);
    }
}
