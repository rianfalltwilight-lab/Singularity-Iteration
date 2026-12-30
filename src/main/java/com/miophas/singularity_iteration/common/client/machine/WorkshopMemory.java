// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

/** No saved identities. A fixed layout in a dimension has the same anchor after a fresh login. */
final class WorkshopMemory {
    private WorkshopMemory() {}

    static int shell(int dimension, long position, String family, String event) {
        return Math.floorMod(WorkshopMotion.identity(dimension, position, family, event), 3);
    }

    static String model(String event) {
        return switch (event) {
            case "machine.loop.electric_furnace", "machine.loop.steam_boiler", "machine.loop.steam_turbine",
                 "machine.loop.pipe_flow", "machine.loop.distiller", "machine.loop.electrolyzer",
                 "machine.loop.scanner", "machine.loop.replicator", "machine.loop.transformer" -> event.substring(13);
            default -> "";
        };
    }
}
