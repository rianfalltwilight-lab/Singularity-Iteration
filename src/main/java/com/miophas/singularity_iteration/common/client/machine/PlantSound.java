// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_energy_terminal;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionControllerBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Manual_KineticU_Generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_steam_reactor;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyTerminalBlockEntity;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Plant;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSteam;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopThermal;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Client observations only. No client energy, tank or recipe queries. */
final class PlantSound {
    private PlantSound() {}

    static WorkshopSource special(BlockEntity be) {
        if (be instanceof mio_icif_steam_turbine t) return steam(t.acousticSteam(), true);
        if (be instanceof mio_icif_steam_reactor r) return steam(r.acousticSteam(), false);
        if (be instanceof FusionControllerBlockEntity f) {
            var plasma = f.fx();
            double heat = Math.clamp(plasma.kev() / 15., 0, 1);
            return new Plant(Kind.PLASMA, "machine.workshop.plasma", .56f,
                (float)(.73 + .30 * heat + (plasma.hMode() ? .07 : 0)), plasma.plasma() ? .22 + .78 * heat : 0, 0);
        }
        if (be instanceof EnergyTerminalBlockEntity) {
            var state = be.getBlockState();
            boolean live = state.hasProperty(mio_icif_block_energy_terminal.ACTIVE)
                && state.getValue(mio_icif_block_energy_terminal.ACTIVE);
            return new Plant(Kind.TERMINAL, "terminal.ambient", .078f, 1, live ? 1 : 0, 0);
        }
        if (be instanceof mio_icif_pattern_storage p) return new WorkshopSource.Action(Layer.INDEX, p.acousticOperations());
        if (be instanceof mio_icif_Manual_KineticU_Generator g) return new WorkshopSource.Action(Layer.CRANK, g.acousticCrank());
        return null;
    }

    static Plant steam(WorkshopSteam s, boolean turbine) {
        double load = s.known() && s.active() ? .20 + .80 * s.load() : 0;
        if (turbine) return new Plant(Kind.TURBINE, "machine.loop.steam_turbine", .55f,
            (float)(.70 + .48 * Math.sqrt(s.load())), load, s.vent());
        return new Plant(Kind.BOILER, "machine.loop.reactor", .25f, (float)(.81 + .22 * s.load()), load, 0);
    }

    // Let the player-selected fluid loop follow actual work. Keep the original profile
    // for a server that does not publish a condenser sample.
    static Plant condensation(String event, float volume, double load) {
        double drive = Math.sqrt(Math.clamp(load, 0, 1));
        return new Plant(Kind.CONDENSER, event, volume, (float)(.85 + .32 * drive),
            drive > 0 ? .32 + .68 * drive : 0, 0);
    }

    // Transformer mode and stored EU are not evidence of throughput. Let power change level,
    // keeping the core tone nearly stationary instead of pitching it like a rotating machine.
    static Plant transformer(String event, double throughput) {
        double ratio = Double.isFinite(throughput) ? Math.clamp(throughput, 0, 1) : 0;
        return new Plant(Kind.GRID, event, .34f, (float)(.99 + .02 * ratio), ratio, 0);
    }

    static WorkshopSource profile(BlockEntity be) {
        var profile = MachineSoundManager.profile(be.getBlockState().getBlock());
        if (profile.volume() <= 0) return null;
        var event = profile.sound().get().getLocation().getPath();
        if (be instanceof IndependentTransformerBlockEntity t) return transformer(event, t.throughputRatio());
        if (event.equals("machine.loop.servo")
                && be instanceof com.miophas.singularity_iteration.common.machine.processing.WorkshopActivity.Source conveyor)
            return new Plant(Kind.LINE, "machine.workshop.belt", profile.volume() * .83f,
                .90f + (profile.pitch() - 1) * .65f, conveyor.acousticActivity(), 0);
        var kind = family(event);
        float trim = switch (kind) {
            case GRID -> .55f;
            case LINE -> .66f;
            default -> .81f;
        };
        float volume = profile.volume() * trim * balance(event);
        if (be instanceof mio_icif_condenser c && c.acousticCondensation().known())
            return condensation(event, volume, c.acousticCondensation().load());
        if (be instanceof WorkshopThermal.Source t && t.acousticThermal().known()) {
            var heat = t.acousticThermal();
            boolean steam = event.equals("machine.loop.steam_boiler") && heat.processing();
            double valve = steam ? heat.steamSetting() / 300. : 0;
            double rate = .79 + .16 * heat.heat() + .10 * heat.load() + (steam ? .055 + .14 * valve : 0);
            return new Plant(kind, event, volume, (float)rate, heat.active() ? .12 + .88 * heat.load() : 0, 0, heat.heat());
        }
        return new Plant(kind, event, volume, profile.pitch(), MachineSoundManager.isRunning(be) ? 1 : 0, 0);
    }

    // The original loops span more than 20 LU. Trim the loud takes before allocating voices.
    static float balance(String event) {
        return switch (event) {
            case "machine.loop.fluid" -> .26f;
            case "machine.loop.quantum_gen", "machine.loop.geomagnetic", "machine.loop.wind" -> .31f;
            case "machine.loop.matter_fab", "machine.loop.terraformer", "machine.loop.saw",
                "machine.loop.heat_exchanger", "machine.loop.replicator", "machine.loop.blast_furnace" -> .40f;
            case "machine.loop.reactor", "machine.loop.teleporter", "machine.loop.magnetizer",
                "machine.loop.electric_furnace", "machine.loop.centrifuge" -> .53f;
            case "machine.loop.chunk_loader", "machine.loop.combustion_heat" -> .64f;
            case "machine.loop.electric_motor", "machine.loop.induction_furnace", "machine.loop.drill" -> .81f;
            case "machine.loop.fluid_valve", "machine.loop.distiller", "machine.loop.pump",
                "machine.loop.electrolyzer", "machine.loop.crop_matron", "machine.loop.electric_heater" -> 1.30f;
            default -> 1;
        };
    }

    static Kind family(String event) {
        return switch (event) {
            case "machine.loop.electric_furnace", "machine.loop.induction_furnace", "machine.loop.blast_furnace",
                "machine.loop.combustion_heat", "machine.loop.electric_heater", "machine.loop.item_burner",
                "machine.loop.steam_boiler", "machine.loop.geothermal", "machine.loop.heat_exchanger" -> Kind.HOT;
            case "machine.loop.fluid", "machine.loop.pump", "machine.loop.canner", "machine.loop.washer",
                "machine.loop.fluid_valve", "machine.loop.fermenter", "machine.loop.distiller", "machine.loop.refinery",
                "machine.loop.coolant_injector", "machine.loop.electrolyzer" -> Kind.HYDRAULICS;
            case "machine.loop.kinetic_gen", "machine.loop.electric_motor", "machine.loop.stirling", "machine.loop.wind",
                "machine.loop.water_wheel", "machine.loop.steam_turbine", "machine.loop.diesel" -> Kind.DRIVE;
            case "machine.loop.transformer", "machine.loop.charger", "machine.loop.wireless_node", "machine.loop.tesla",
                "machine.loop.rtg", "machine.loop.geomagnetic", "machine.loop.photon_solar" -> Kind.GRID;
            case "machine.loop.servo", "machine.loop.batch_crafter", "machine.loop.crop_matron",
                "machine.loop.pattern_storage" -> Kind.LINE;
            case "machine.loop.matter_fab", "machine.loop.replicator", "machine.loop.molecular", "machine.loop.neutron",
                "machine.loop.scanner", "machine.loop.teleporter", "machine.loop.quantum_gen" -> Kind.SYNTHESIS;
            case "machine.loop.chunk_loader", "machine.loop.terraformer", "machine.loop.quantum_station",
                "machine.loop.reactor" -> Kind.TOWER;
            default -> Kind.MACHINE;
        };
    }
}
