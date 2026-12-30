// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Real 200-tick spin-up and 400-tick coast in the integrated server, without opening a menu. */
final class CycloneScene {
    static final BlockPos AT = new BlockPos(0, -60, -5);
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/cyclone");
    private static final int[] SAMPLES = {-10, 45, 100, 220, 285, 395, 510, 640, 740, 840, 1030};
    private static final String[] PHASES = {"idle", "spin", "half", "full", "loaded", "hold", "resume",
        "coast75", "coast50", "coast25", "quiet"};
    private record Probe(int tick, double speed, boolean work, boolean hold, int output, long updates) {}
    private static volatile Probe probe;
    private static long start;
    private static int index, continuity, gaps;
    private static SoundInstance reference;
    private static Object handle;
    private static boolean engage, latch, menu;
    private static int beforeHold, held;
    private static final List<String> failures = new ArrayList<>();

    private CycloneScene() {}

    static void run() {
        prepare();
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            sp.teleportTo(level, .5, -60, .5, 180, 0);
            var machine = place(level, AT);
            start = System.nanoTime();
            // The server owns this timeline, so client rendering stalls cannot stretch the hold or the coast.
            int[] clock = {-60};
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
                if (e.getServer() != level.getServer() || clock[0] > 1040) return;
                int t = clock[0]++;
                if (t == -60) mark("idle", t);
                if (t == 0) {
                    mark("spin", t);
                    machine.setHoldSpeed(true);
                    feed(machine, true);
                }
                if (t == 200) mark("full", t);
                if (t == 300) { mark("hold", t); feed(machine, false); }
                if (t == 420) { mark("resume", t); feed(machine, true); }
                if (t == 540) {
                    mark("coast", t);
                    machine.setHoldSpeed(false);
                    power(machine, false);
                }
                if (t >= 0 && t < 540 && t % 10 == 0) power(machine, true);
                if (t == 940) mark("settle", t);
                probe = new Probe(t, machine.getRotorSpeed(), machine.isWorking(), machine.isHolding(),
                    machine.getOutputItem().getCount(), machine.acousticSyncCount());
            });
        });
        CaptureDirector.until(1450, CycloneScene::watch);
        CaptureDirector.client(2, () -> {
            check(index == SAMPLES.length, "incomplete route");
            check(engage && latch, "missing start or stop cue");
            check(!menu, "menu opened");
            check(continuity > 500 && gaps == 0, "rotor channel interruption");
            LOG.info("[cyclone] RESULT {} samples={} engage={} latch={} menu={} continuity={} gaps={} final={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", index, engage, latch, menu, continuity, gaps, probe, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static void mark(String name, int tick) {
        LOG.info("[cyclone] begin={} tick={} ms={}", name, tick, elapsed());
    }

    private static long elapsed() { return (System.nanoTime() - start) / 1_000_000; }

    static void prepare() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            for (var source : SoundSource.values())
                options.getSoundSourceOptionInstance(source).set(source == SoundSource.MASTER ? .2
                    : source == SoundSource.BLOCKS ? 1.0 : 0.0);
        });
    }

    static AdvancedMaceratorBlockEntity place(ServerLevel level, BlockPos at) {
        level.setBlock(at, mio_icif_blocks.POWDER_ADVANCED_ELC.get().defaultBlockState(), 3);
        return (AdvancedMaceratorBlockEntity) level.getBlockEntity(at);
    }

    static void feed(AdvancedMaceratorBlockEntity machine, boolean enabled) {
        var inventory = (IItemHandlerModifiable) machine.getItemHandler();
        inventory.setStackInSlot(AdvancedMaceratorBlockEntity.INPUT_SLOT, enabled ? new ItemStack(Items.IRON_ORE, 32) : ItemStack.EMPTY);
    }

    @SuppressWarnings("deprecation")
    static void power(AdvancedMaceratorBlockEntity machine, boolean on) {
        var storage = machine.getEnergyStorageInternal();
        storage.setStored(on ? storage.getCapacity() : 0);
    }

    static boolean menuOpen() {
        var mc = Minecraft.getInstance();
        return mc.screen != null || mc.player.containerMenu != mc.player.inventoryMenu;
    }

    static boolean horizon(String path) {
        return switch (path) {
            case "machine.workshop.horizon_mill", "machine.workshop.horizon_steam",
                "machine.workshop.horizon_cool", "machine.workshop.horizon_field",
                "machine.workshop.horizon_vent" -> true;
            default -> false;
        };
    }

    static String category(String path) {
        if (path.startsWith("machine.macerator.rotor_")) return "machine.macerator.rotor";
        return path.startsWith("machine.macerator.grind_") ? "machine.macerator.grind" : path;
    }

    static String layer(SoundInstance sound) {
        var id = sound.getLocation();
        if (!id.getNamespace().equals("mio_icif")) return "";
        if (horizon(id.getPath())) return "ambient";
        return id.getPath().startsWith("machine.macerator.") ? category(id.getPath()).substring("machine.macerator.".length()) : id.getPath();
    }

    private static void check(boolean pass, String reason) {
        if (!pass) failures.add(reason);
    }

    private static boolean watch() {
        Probe sample = probe;
        if (sample == null) return false;
        var mc = Minecraft.getInstance();
        menu |= menuOpen();
        var channels = mc.getSoundManager().soundEngine.instanceToChannel;
        SoundInstance rotor = null, grind = null;
        for (var sound : channels.keySet()) {
            switch (layer(sound)) {
                case "engage" -> engage = true;
                case "latch" -> latch = true;
                case "rotor" -> rotor = sound;
                case "grind" -> grind = sound;
                default -> { }
            }
        }
        if (sample.tick >= 100 && sample.tick <= 840) {
            if (reference == null && rotor != null) {
                reference = rotor;
                handle = channels.get(rotor);
            }
            continuity++;
            if (rotor == null || reference != rotor || channels.get(rotor) != handle) gaps++;
        }
        if (index < SAMPLES.length && sample.tick >= SAMPLES[index]) {
            String phase = PHASES[index++];
            String diag = MachineSoundManager.describe();
            float rpm = rotor == null ? 0 : rotor.getPitch();
            float motor = rotor == null ? 0 : rotor.getVolume();
            float ore = grind == null ? 0 : grind.getVolume();
            var client = (AdvancedMaceratorBlockEntity) mc.level.getBlockEntity(AT);
            LOG.info("[cyclone] phase={} ms={} server={} client={} rotor={} pitch={} grind={} {}", phase,
                elapsed(), sample, client == null ? -1 : client.acousticSpeed(), motor, rpm, ore, diag);
            boolean active = !phase.equals("idle") && !phase.equals("quiet");
            boolean work = active && sample.tick < 540 && !phase.equals("hold");
            check(client != null && (!active || client.hasAcousticState()), phase + " client");
            check(sample.work == work && sample.hold == phase.equals("hold"), phase + " actual load");
            check(value(diag, "cyActive") == (active ? 1 : 0) && value(diag, "cyWork") == (work ? 1 : 0)
                && value(diag, "cyHold") == (sample.hold ? 1 : 0), phase + " load sync");
            check(value(diag, "targets") >= 0 && value(diag, "targets") <= MachineSoundManager.MAX_LOOPS, phase + " budget");
            check(Math.abs(value(diag, "cySpeed") - sample.speed) < .1, phase + " speed sync");
            if (active && client != null) {
                check(Math.abs(client.acousticSpeed() - sample.speed) < .07, phase + " client rpm");
                check(client.acousticGrinding() == work && client.acousticHolding() == sample.hold, phase + " client flags");
            }
            double expected = Math.clamp(sample.tick < 540 ? sample.tick / 200. : 1 - (sample.tick - 540) / 400., 0, 1);
            check(Math.abs(sample.speed - expected) < .025, phase + " rotor law");
            if (active && !phase.equals("spin")) check(motor > 0 && rpm > 0, phase + " rotor");
            if (work && sample.speed >= .95) check(ore > 0, phase + " missing grind");
            if (!work) check(ore <= .005f, phase + " grind leak");
            if (!active) check(rotor == null && grind == null, phase + " residual loop");
            switch (phase) {
                case "loaded" -> beforeHold = sample.output;
                case "hold" -> {
                    held = sample.output;
                    check(held >= beforeHold && held > 0, "no pre-hold output");
                }
                case "resume" -> check(sample.output > held, "no production after resume");
                case "quiet" -> check(value(diag, "cyStarts") == 1 && value(diag, "cyStops") == 1, "duplicate cues");
                default -> { }
            }
        }
        return sample.tick >= 1040;
    }
}
