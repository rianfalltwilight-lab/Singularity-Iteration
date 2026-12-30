// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.machine.processing.GrindingMaterial;
import static com.miophas.singularity_iteration.common.client.machine.MaceratorMix.smooth;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;

/** Reduces active machines to one motion model per physical bank. No game or audio-thread state. */
final class WorkshopMix {
    enum Layer {
        NEAR, GROUP, AMBIENT, STARTUP, SHUTDOWN, ROTOR, GRIND, ENGAGE, LATCH, FEED, DISCHARGE,
        PUMP, PRESS, STROKE, HEATER, SPINDLE, SEPARATE, ROLL, CUT, EXTRUDE,
        CASING, COMBUSTION, FAN, CONTACTOR, CHUTE, RELEASE, JAM, BIN, PROCESS, EXHAUST, INDEX, CRANK, EXPAND, CONTRACT;
        String path() {
            String family = switch (this) {
                case NEAR, GROUP, AMBIENT, STARTUP, SHUTDOWN, ROTOR, GRIND, ENGAGE, LATCH, FEED, DISCHARGE, CONTACTOR, CHUTE -> "macerator";
                default -> "workshop";
            };
            return "machine." + family + "." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    @FunctionalInterface
    interface Sink { void offer(Layer layer, float gain, float pitch); }

    final Kind kind;
    int count;
    private double speedSquared, load, heat, pressure;
    private final double[] grains;
    private double effort;
    // Only a clear majority can colour a mixed bank. Never split the rotor or allocate a loop per material.
    int texture() {
        if (grains != null) for (int i = 1; i < grains.length; i++) if (grains[i] > .6 * load) return i;
        return 0;
    }

    private int pumping, pressing, heaters, fast;
    private final EngineBank engine;
    private double watts, weightedPitch, activity, ventPower;

    WorkshopMix(Kind kind) {
        this.kind = kind;
        grains = kind == Kind.CYCLONE ? new double[6] : null;
        engine = kind == Kind.ENGINE ? new EngineBank() : null;
    }

    void add(WorkshopSource sample) {
        if (!sample.active()) return;
        count++;
        switch (sample) {
            case WorkshopSource.Cyclone c -> {
                speedSquared += c.speed() * c.speed();
                if (c.grinding()) {
                    load += c.speed();
                    grains[GrindingMaterial.family(c.material())] += c.speed();
                    effort += GrindingMaterial.effort(c.material()) * c.speed();
                }
            }
            case WorkshopSource.Press p -> {
                if (p.pressing()) pressing++;
                if (p.pumping()) { pumping++; pressure += p.pressure(); }
            }
            case WorkshopSource.Centrifuge c -> {
                speedSquared += c.speed() * c.speed();
                if (c.processing()) load += c.speed();
                if (c.heating()) { heaters++; heat += c.heat(); }
            }
            case WorkshopSource.Former f -> { if (f.advanced()) fast++; }
            case WorkshopSource.Engine e -> engine.add(e);
            case WorkshopSource.Plant p -> {
                double drive = Math.clamp(p.load(), 0, 1);
                double power = p.volume() * p.volume() * drive;
                watts += power;
                weightedPitch += power * p.pitch();
                activity += drive;
                ventPower += drive * p.exhaust() * p.exhaust();
            }
            case WorkshopSource.Action a -> throw new AssertionError("action cannot run");
            case WorkshopSource.Mill m -> { }
        }
    }

    MaceratorMix emit(double distance, WorkshopPath path, Sink output) {
        if (count == 0 || distance >= MaceratorMix.RANGE) return MaceratorMix.SILENCE;
        if (kind == Kind.MILL) {
            var levels = MaceratorMix.at(count, distance, path);
            output.offer(Layer.NEAR, levels.near(), 1);
            output.offer(Layer.GROUP, levels.group(), 1);
            output.offer(Layer.AMBIENT, levels.ambient(), 1);
            return levels;
        }
        double speed = Math.sqrt(speedSquared / count);
        if (kind == Kind.CYCLONE) {
            var levels = CycloneMix.at(count, speed, load / count, distance, path);
            output.offer(Layer.ROTOR, levels.rotor(), levels.rotorPitch());
            double resistance = load > 0 ? effort / load : 0;
            output.offer(Layer.GRIND, (float)(levels.grind() * (1 + .10 * resistance)),
                (float)(levels.grindPitch() * (1 - .065 * resistance)));
            output.offer(Layer.AMBIENT, levels.ambient(), levels.bedPitch());
            return MaceratorMix.SILENCE;
        }

        double d = Math.max(1, distance);
        double hall = Math.max(smooth((d - 11) / 12), .83 * path.blocked());
        double range = (1 + .20 * smooth((count - 1) / 7.)) * (1 - .35 * path.blocked())
            * (1 - smooth((d - 28) / 4)) / (1 + .054 * (d - 1));
        double detail = range * Math.sqrt(1 - hall) * path.detail() * Math.pow(.50, path.extraLayers());
        double bed = range * Math.sqrt(hall) * path.bed() * Math.pow(.78, path.extraLayers());
        switch (kind) {
            case ENGINE -> engine.emit(count, detail, bed, hall, output);
            case COMPRESSOR, HYDRAULIC -> {
                // At zero inflow the accumulator can still drive the ram, but the pump falls silent.
                if (pumping > 0) output.offer(Layer.PUMP, (float)(.51 * detail * fraction(pumping)),
                    (float)(.78 + .32 * pressure / pumping));
                if (pressing > 0) output.offer(Layer.PRESS, (float)(.61 * detail * fraction(pressing)),
                    kind == Kind.HYDRAULIC ? 1.04f : .81f);
                output.offer(Layer.AMBIENT, (float)(bed * (.31 + .13 * pressing / count)), .86f);
            }
            case CENTRIFUGE -> {
                // A low-temperature recipe can start turning while the heater is still drawing power.
                if (heaters > 0) output.offer(Layer.HEATER, (float)(.42 * detail * fraction(heaters)),
                    (float)(.8 + .23 * heat / heaters));
                output.offer(Layer.SPINDLE, (float)(.54 * detail * Math.pow(speed, .74)), (float)(.52 + .82 * speed));
                output.offer(Layer.SEPARATE, (float)(.4 * detail * Math.sqrt(load / count)), (float)(.65 + .45 * speed));
                output.offer(Layer.AMBIENT, (float)(bed * Math.max(.3 * fraction(heaters), .44 * speed)), .98f);
            }
            case ROLL, CUT, EXTRUDE -> {
                float pitch = (float)(.96 + .13 * fast / count);
                if (kind == Kind.ROLL) output.offer(Layer.ROLL, (float)(.60 * detail), pitch);
                if (kind == Kind.CUT) output.offer(Layer.CUT, (float)(.47 * detail), pitch);
                if (kind == Kind.EXTRUDE) output.offer(Layer.EXTRUDE, (float)(.57 * detail), pitch);
                output.offer(Layer.AMBIENT, (float)(.4 * bed), 1.06f);
            }
            case ACTION -> throw new AssertionError(kind);
            default -> plant(detail, bed, output);
        }
        return MaceratorMix.SILENCE;
    }

    // Only a sustained, appreciable share of exhaust changes the distant recording.
    // This is a power-weighted measure of a whole bank, not a count of open vents.
    boolean venting(boolean held) {
        double threshold = held ? .18 : .35;
        return kind == Kind.TURBINE && activity > 0 && ventPower > activity * threshold * threshold;
    }

    /** Sum power, never add a copy of the recording for every block. Idle stores have no bed. */
    private void plant(double detail, double bed, Sink output) {
        if (watts <= 0) return;
        double load = Math.sqrt(activity / count);
        double pitch = weightedPitch / watts;
        double tone = switch (kind) {
            case HOT, BOILER -> .88;
            case DRIVE, MACHINE -> .98;
            case GRID, TERMINAL -> .83;
            case HYDRAULICS, TURBINE -> 1.06;
            case CONDENSER -> .88 + .13 * load;
            case SYNTHESIS, PLASMA -> .78;
            case LINE -> 1.12;
            default -> .94;
        };
        double ambient = switch (kind) {
            case TERMINAL -> .06;
            case GRID, LINE -> .19;
            case PLASMA, BOILER, TOWER -> .46;
            case CONDENSER -> .43;
            default -> .34;
        };
        output.offer(Layer.PROCESS, (float)(detail * Math.sqrt(watts / count)), (float)pitch);
        if (ventPower > 0)
            output.offer(Layer.EXHAUST, (float)(.45 * detail * Math.sqrt(ventPower / count)), (float)(.77 + .25 * load));
        output.offer(Layer.AMBIENT, (float)(ambient * bed * load), (float)tone);
    }

    private double fraction(int n) { return Math.sqrt(n / (double)count); }

    /** Sum layer power separately. A coasting neighbour should never slow a firing engine's cadence. */
    private static final class EngineBank {
        double body, pulses, fan, bed, bodyRate, pulseRate, fanRate;

        void add(WorkshopSource.Engine e) {
            double rate = e.rpm() / 1350;
            double turn = Math.min(1, e.rpm() / 920);
            double shell = square(turn * (.37 + .49 * e.load() + .12 * (1 - e.warmth())));
            double air = square(turn * (.29 + .28 * e.warmth() + .36 * e.load()));
            // Gate the firing layer on delivered generation. Residual load and rpm survive fuel cut.
            double burn = square(turn * (.39 + .63 * e.output()) * Math.min(1, e.output() * 28));
            // Actual output still gates firing. Let reserve draw shift energy toward the casing and
            // firing pulse, and give cooling air more room when topping up. Preserve shaft cadence.
            double balance = e.output() > 0 ? Math.clamp(e.discharge(), -1, 1) : 0;
            double draw = Math.max(0, balance), refill = Math.max(0, -balance);
            shell *= square(1 + .10 * draw - .12 * refill);
            burn *= square(1 + .11 * draw - .21 * refill);
            air *= square(1 - .15 * draw + .08 * refill);
            body += shell;
            fan += air;
            pulses += burn;
            bed += square(turn * (.26 + .18 * e.load() + .04 * e.output()) * (1 + .09 * draw - .13 * refill));
            bodyRate += shell * (.62 + .38 * rate);
            fanRate += air * (.78 + .22 * rate);
            // A lower register suggests the four-cylinder rhythm without retuning the whole plant.
            pulseRate += burn * Math.max(.5, (.34 + .66 * rate) * (e.cylinders() == 4 ? .84 : 1));
        }

        void emit(int count, double detail, double diffuse, double hall, Sink out) {
            // Near-field take 03. As the direct path closes, trade ignition detail for casing and room tone.
            double fire = .60 + .07 * smooth((Math.sqrt(pulses / count) - .65) / .35);
            if (body > 0) out.offer(Layer.CASING, (float)(detail * (.57 + .31 * hall) * Math.sqrt(body / count)),
                (float)(bodyRate / body));
            if (pulses > 0) out.offer(Layer.COMBUSTION, (float)(detail * (fire - (fire - .28) * hall) * Math.sqrt(pulses / count)),
                (float)(pulseRate / pulses));
            if (fan > 0) out.offer(Layer.FAN, (float)(detail * (.68 - .36 * hall) * Math.sqrt(fan / count)),
                (float)(fanRate / fan));
            if (diffuse > 0) out.offer(Layer.AMBIENT, (float)(diffuse * Math.sqrt(bed / count)), .88f);
        }

        private static double square(double x) { return x * x; }
    }
}
