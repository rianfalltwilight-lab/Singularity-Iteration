// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;

/** Select a pre-mixed recording. Every recording uses the same two ambient slots. */
enum WorkshopHorizon {
    ORIGINAL("machine.macerator.ambient"),
    MILL("machine.workshop.horizon_mill"),
    STEAM("machine.workshop.horizon_steam"),
    VENT("machine.workshop.horizon_vent"),
    COOL("machine.workshop.horizon_cool"),
    FIELD("machine.workshop.horizon_field");

    final String path;

    WorkshopHorizon(String path) { this.path = path; }

    static WorkshopHorizon of(Kind kind, String event) {
        return switch (event) {
            case "machine.loop.fluid" -> kind == Kind.CONDENSER ? COOL : STEAM;
            case "machine.loop.steam_turbine", "machine.loop.steam_boiler",
                "machine.loop.geothermal" -> STEAM;
            case "machine.loop.reactor", "machine.loop.coolant_injector", "machine.loop.heat_exchanger",
                "machine.loop.rtg" -> COOL;
            case "machine.loop.quantum_station", "machine.loop.photon_solar" -> FIELD;
            default -> switch (kind) {
                case MILL, CYCLONE, COMPRESSOR, HYDRAULIC, CENTRIFUGE, ROLL, CUT, EXTRUDE,
                    ENGINE, DRIVE, MACHINE, LINE -> MILL;
                case TURBINE, HOT -> STEAM;
                case BOILER, HYDRAULICS, CONDENSER -> COOL;
                case SYNTHESIS, PLASMA -> FIELD;
                case GRID, TERMINAL, TOWER, ACTION -> ORIGINAL;
            };
        };
    }
}
