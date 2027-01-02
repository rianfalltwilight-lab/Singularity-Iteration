// SPDX-License-Identifier: Apache-2.0
package com.miophas.atlas.world;

import com.miophas.atlas.engine.plant.CellPlant;
import com.miophas.atlas.engine.plant.CombinedPlant;
import com.miophas.atlas.engine.plant.SpinPlant;
import com.miophas.atlas.engine.works.Volta;
import java.util.Map;

/**
 * What a building is worth to a network. {@code capacity}: the account when it stands. {@code give}, {@code take}: EU a tick for one port. {@code packet}: the
 * voltage it starts with. {@code store}: a battery, not a generator. {@code fuel}: how much more it makes of a fuel than a plain generator, before its losses.
 * {@code holds}: items in its store.
 */
public record Specs(long capacity, long give, long take, long packet, boolean store, double fuel, long holds) {
    /** What the account of a site holds while it is built: enough to work, too little to be a battery. */
    public static final long SITE = 20_000_000, SITE_TAKE = 2_097_152;
    private static final String HULL = "mio_icif:producer/block_machine_hull_advanced";

    public static Specs of(String work, int l) {
        return switch (work) {
            case "array" -> { long n = 2L << l; yield new Specs((long) (SpinPlant.HOLDS * n), (long) (SpinPlant.FLOW * n), (long) (SpinPlant.FLOW * n), 2_048, true, 0, 4_096); }
            case "combine" -> new Specs(4_000_000L << l, (long) CombinedPlant.POWER << l, 0, 2_048, false, 2.15, 16_384);
            case "garden" -> new Specs(20_000_000, 32_768, 0, 8_192, false, 0, 16_384);
            case "pillar" -> new Specs(l == 0 ? 400_000_000_000L : 1_000_000_000_000L, 4_194_304, 4_194_304, 32_768, true, 0, 32_768);
            case "prometheus" -> new Specs(100_000_000, 0, 131_072, 8_192, false, 0, 262_144);
            case "daedalus" -> new Specs(100_000_000, 0, 2_097_152, 8_192, false, 0, 4_194_304);
            case "hyperion" -> new Specs(200_000_000, 0, 2_097_152, 32_768, false, 0, 65_536);
            case "vulcan" -> new Specs(20_000_000, 131_072, 0, 8_192, false, 0, 4_096);
            case "hermes" -> new Specs(20_000_000, 0, 262_144, 8_192, false, 0, 1_048_576);
            case "tethys" -> new Specs(100_000_000_000L, 1_048_576, 1_048_576, 8_192, true, 0, 16_384);
            case "argus" -> new Specs(1_000_000_000L * (l + 1), Bays.LINE, Bays.LINE, 32, false, 0, 4_096);
            case "volta" -> { long n = Volta.rows(l); yield new Specs((long) CellPlant.HOLDS * n, (long) CellPlant.FLOW / 4 * n, (long) CellPlant.FLOW / 4 * n, 8_192, true, 0, 8_192); }
            case "helios" -> new Specs(1_000_000_000_000L, 268_435_456, 268_435_456, 2_097_152, false, 0, 65_536);
            case "achelous" -> new Specs(SITE, 0, SITE_TAKE, 2_048, false, 0, 32_768);
            case "alpheus" -> new Specs(40_000_000L * (l + 1), 131_072, 0, 8_192, false, 0, 16_384);
            case "nereus" -> new Specs(20_000_000L * (l + 1), 32_768, 0, 2_048, false, 0, 65_536);
            default -> new Specs(SITE, 0, SITE_TAKE, 2_048, false, 0, 4_096);
        };
    }
    /** EU that a building keeps back for itself, so that it can start again when the networks around it are dead. */
    public static long reserve(String work, Specs s) { return work.equals("argus") ? s.capacity() / 100 : 0; }
    /** Machines of the main mod that are set into a section when its building begins. They come back when it is taken down. */
    public static Map<String, Integer> parts(String work, String zone) {
        return switch (work + "/" + zone) {
            case "combine/core", "garden/core", "prometheus/core", "vulcan/core", "tethys/core", "volta/core", "achelous/core", "alpheus/core", "nereus/core" -> Map.of(HULL, 4); case "daedalus/core", "hermes/core" -> Map.of(HULL, 8);
            case "hyperion/core" -> Map.of(HULL, 8, "mio_icif:fusion/block_fusion_toroidal_coil", 8, "mio_icif:wiring/cable/block_superconducting_cable", 64);
            case "argus/core" -> Map.of(HULL, 4, "mio_icif:wiring/cable/block_superconducting_cable", 32);
            case "helios/core" -> Map.of("mio_icif:fusion/block_fusion_toroidal_coil", 16, "mio_icif:wiring/block_smes", 4); case "helios/arms" -> Map.of("mio_icif:wiring/cable/block_superconducting_cable", 64);
            default -> work.equals("volta") ? Map.of("mio_icif:resource/item_lithium_dust", 64) : zone.startsWith("hall") ? Map.of(HULL, 8) : Map.of();
        };
    }
}
