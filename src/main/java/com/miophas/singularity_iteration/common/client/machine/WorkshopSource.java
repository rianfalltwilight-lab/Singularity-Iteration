// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former_advanced;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.CompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Immutable observer samples. Unknown machines and missing server data use the existing loop profile. */
sealed interface WorkshopSource {
    enum Kind { MILL, CYCLONE, COMPRESSOR, HYDRAULIC, CENTRIFUGE, ROLL, CUT, EXTRUDE, ENGINE,
        MACHINE, HOT, HYDRAULICS, GRID, DRIVE, LINE, SYNTHESIS, TOWER, TURBINE, BOILER, PLASMA, TERMINAL, ACTION, CONDENSER }
    /** Keep banks of the same family but different recordings distinct. */
    default String event() { return ""; }
    record Plant(Kind kind, String event, float volume, float pitch, double load, double exhaust, double heat) implements WorkshopSource {
        Plant(Kind kind, String event, float volume, float pitch, double load, double exhaust) {
            this(kind, event, volume, pitch, load, exhaust, -1);
        }
        WorkshopMix.Layer metalSince(Plant old) {
            if (old.heat < 0 || heat < 0 || old.heat == heat) return null;
            // Actual temperature crossings only. Never sustain a loop on residual heat.
            if (active() && heat > old.heat && (cross(old.heat, heat, .125) || cross(old.heat, heat, .60)))
                return WorkshopMix.Layer.EXPAND;
            if (!active() && heat < old.heat && (cross(heat, old.heat, .80) || cross(heat, old.heat, .50)
                    || cross(heat, old.heat, .275) || cross(heat, old.heat, .125)))
                return WorkshopMix.Layer.CONTRACT;
            return null;
        }
        private static boolean cross(double low, double high, double mark) { return low < mark && high >= mark; }
        public boolean active() { return load > 0; }
    }
    record Action(WorkshopMix.Layer layer, long sequence) implements WorkshopSource {
        public Kind kind() { return Kind.ACTION; }
        public boolean active() { return false; }
        public String event() { return layer.path(); }
        boolean changed(Action old) {
            return layer == old.layer && sequence != old.sequence && (layer == WorkshopMix.Layer.INDEX || sequence != 0);
        }
    }
    Kind kind();
    boolean active();
    default long trip() { return 0; }

    /** A stopped machine can deliver the confirmed edge one scan after its loop ended.
     * The running lamp on basic mills also outlasts real processing. Never replay a baseline. */
    default int tripSince(WorkshopSource previous) {
        if (previous == null || previous.kind() != kind() || trip() == 0 || trip() == previous.trip()) return 0;
        if (this instanceof Former f && (!(previous instanceof Former old) || f.advanced != old.advanced || f.active)) return 0;
        if (this instanceof Press p && p.active()) return 0;
        return (int)(trip() & 255);
    }

    record Mill(boolean active, long trip) implements WorkshopSource {
        Mill(boolean active) { this(active, 0); }
        public Kind kind() { return Kind.MILL; }
    }
    record Cyclone(double speed, boolean grinding, boolean holding, long trip, int material) implements WorkshopSource {
        Cyclone(double speed, boolean grinding, boolean holding, long trip) { this(speed, grinding, holding, trip, 0); }
        Cyclone(double speed, boolean grinding, boolean holding) { this(speed, grinding, holding, 0); }
        public int tripSince(WorkshopSource previous) {
            if (!(previous instanceof Cyclone old) || !old.active() || !active() || grinding || trip == old.trip) return 0;
            return (int)(trip & 255);
        }
        WorkshopMix.Layer motionSince(Cyclone before) {
            if (active() != before.active()) return active() ? WorkshopMix.Layer.ENGAGE : WorkshopMix.Layer.LATCH;
            return active() && grinding && !before.grinding ? WorkshopMix.Layer.FEED : null;
        }
        public Kind kind() { return Kind.CYCLONE; }
        public boolean active() { return speed > 0; }
    }
    record Press(boolean hydraulic, boolean pressing, boolean pumping, double pressure, int strokes, long trip) implements WorkshopSource {
        Press(boolean hydraulic, boolean pressing, boolean pumping, double pressure, int strokes) {
            this(hydraulic, pressing, pumping, pressure, strokes, 0);
        }
        public Kind kind() { return hydraulic ? Kind.HYDRAULIC : Kind.COMPRESSOR; }
        public boolean active() { return pressing || pumping; }
        // A batch is one audible event. Never replay history on arrival, replacement or reload.
        boolean struckSince(WorkshopSource previous) {
            return previous instanceof Press old && old.hydraulic == hydraulic && strokes - old.strokes > 0;
        }
    }
    record Centrifuge(double speed, double heat, boolean heating, boolean processing) implements WorkshopSource {
        public Kind kind() { return Kind.CENTRIFUGE; }
        public boolean active() { return speed > 0 || heating || processing; }
    }
    record Former(Kind kind, boolean active, boolean advanced, long trip) implements WorkshopSource {
        Former(Kind kind, boolean active, boolean advanced) { this(kind, active, advanced, 0); }
    }
    record Engine(double rpm, double load, double warmth, double output, int cylinders, double discharge) implements WorkshopSource {
        Engine(double rpm, double load, double warmth, double output, int cylinders) {
            this(rpm, load, warmth, output, cylinders, 0);
        }
        public Kind kind() { return Kind.ENGINE; }
        public boolean active() { return rpm > 0; }
    }

    static WorkshopSource sample(BlockEntity be) {
        if (be instanceof com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_fluid pipe)
            return WorkshopLiquid.pipe(pipe.acousticFlow());
        if (be instanceof com.miophas.singularity_iteration.common.blockentity.build.mio_icif_tank_entity tank)
            return WorkshopLiquid.tank(tank);
        var special = PlantSound.special(be);
        if (special != null) return special;
        if (be instanceof WorkshopSignal.Governed g) {
            var e = g.acousticEngine();
            if (!e.known()) return PlantSound.profile(be);
            return new Engine(e.rpm(), e.load(), e.warmth(), e.output(), g.getEngine().cylinders, e.discharge());
        }
        if (be instanceof MaceratorBlockEntity m) return new Mill(MachineSoundManager.isRunning(be), m.acousticTrip());
        if (be instanceof AdvancedMaceratorBlockEntity m && m.hasAcousticState())
            return new Cyclone(m.acousticSpeed(), m.acousticGrinding(), m.acousticHolding(), m.acousticTrip(), m.acousticMaterial());
        if (be instanceof CompressorBlockEntity m && m.hasAcousticState())
            return new Press(false, m.acousticPressing(), false, 0, m.acousticStrokes(), m.acousticTrip());
        if (be instanceof AdvancedCompressorBlockEntity m && m.hasAcousticState())
            return new Press(true, m.acousticPressing(), m.acousticPumping(), m.acousticPressure(), m.acousticStrokes(), m.acousticTrip());
        if (be instanceof mio_icif_centrifuge_elc m && m.hasAcousticState())
            return new Centrifuge(m.acousticSpeed(), m.acousticHeat(), m.acousticHeating(), m.acousticProcessing());
        var state = be.getBlockState();
        if (be instanceof mio_icif_metal_former m && m.hasAcousticState() && state.hasProperty(mio_icif_block_metal_former.MODE)) {
            var mode = switch (state.getValue(mio_icif_block_metal_former.MODE)) {
                case ROLLING -> Kind.ROLL;
                case CUTTING -> Kind.CUT;
                case EXTRUDING -> Kind.EXTRUDE;
            };
            return new Former(mode, m.acousticForming(), false, m.acousticTrip());
        }
        if (be instanceof mio_icif_metal_former_advanced m && m.hasAcousticState() && state.hasProperty(mio_icif_block_metal_former_advanced.MODE)) {
            var mode = switch (state.getValue(mio_icif_block_metal_former_advanced.MODE)) {
                case ROLLING -> Kind.ROLL;
                case CUTTING -> Kind.CUT;
                case EXTRUDING -> Kind.EXTRUDE;
            };
            return new Former(mode, m.acousticForming(), true, m.acousticTrip());
        }
        return PlantSound.profile(be);
    }
}
