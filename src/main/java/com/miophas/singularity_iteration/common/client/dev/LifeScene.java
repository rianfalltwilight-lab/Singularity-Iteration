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
final class LifeScene {
    static final BlockPos AT = new BlockPos(0, -60, -4);
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/life");
    private static final int[] SAMPLES = {-10, 90, 180, 280, 380, 480, 580, 680, 780, 880, 980, 1100, 1200, 1300, 1470};
    private static final String[] PHASES = {"idle", "spin", "rise", "full", "hold", "resume", "blocked",
        "clear", "loss", "restart", "loaded", "coast75", "coast50", "coast25", "quiet"};
    private static final java.util.Set<SoundInstance> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private static final List<String> events = new ArrayList<>();
    private record Probe(int tick, double speed, boolean work, boolean hold, int output, int trips) {}
    private static volatile Probe probe;
    private static long start;
    private static int index, continuity, gaps;
    private static SoundInstance reference;
    private static Object handle;
    private static boolean engage, latch, menu;
    private static int beforeHold, held;
    private static final List<String> failures = new ArrayList<>();

    private LifeScene() {}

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
                if (e.getServer() != level.getServer() || clock[0] > 1500) return;
                int t = clock[0]++;
                if (t == -60) mark("idle", t);
                if (t == 0) {
                    mark("spin", t);
                    machine.setHoldSpeed(true);
                    feed(machine, true);
                }
                if (t == 200) mark("full", t);
                if (t == 300) { mark("hold", t); feed(machine, false); }
                if (t == 400) { mark("resume", t); feed(machine, true); }
                if (t == 500 || t == 600) {
                    mark(t == 500 ? "blocked" : "clear", t);
                    var inventory = (IItemHandlerModifiable) machine.getItemHandler();
                    inventory.setStackInSlot(AdvancedMaceratorBlockEntity.OUTPUT_SLOT,
                        t == 500 ? machine.getOutputItem().copyWithCount(64) : ItemStack.EMPTY);
                }
                if (t == 700) mark("loss", t);
                if (t == 800) mark("restart", t);
                if (t == 1000) {
                    mark("coast", t);
                    machine.setHoldSpeed(false);
                    feed(machine, false);
                }
                if (t >= 0 && t % 10 == 0) power(machine, t < 700 || t >= 800);
                if (t == 1400) mark("settle", t);
                probe = new Probe(t, machine.getRotorSpeed(), machine.isWorking(), machine.isHolding(),
                    machine.getOutputItem().getCount(), machine.acousticTripCount());
            });
        });
        CaptureDirector.until(2050, LifeScene::watch);
        CaptureDirector.client(2, () -> {
            check(index == SAMPLES.length, "incomplete route");
            check(events.removeIf("discharge"::equals), "no discharge");
            check(events.equals(List.of("engage", "feed", "chute", "feed", "contactor", "feed", "latch")), events.toString());
            check(!menu, "menu opened");
            check(continuity > 900 && gaps == 0, "rotor channel interruption");
            LOG.info("[life] RESULT {} samples={} engage={} latch={} menu={} continuity={} gaps={} final={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", index, engage, latch, menu, continuity, gaps, probe, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static void mark(String name, int tick) {
        LOG.info("[life] begin={} tick={} ms={}", name, tick, elapsed());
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

    static String layer(SoundInstance sound) {
        var id = sound.getLocation();
        if (!id.getNamespace().equals("mio_icif")) return "";
        if (horizon(id.getPath())) return "ambient";
        return id.getPath().startsWith("machine.macerator.") ? id.getPath().substring("machine.macerator.".length()) : id.getPath();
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
            String key = CycloneScene.layer(sound);
            if (!key.isEmpty() && !key.equals("grind") && !key.equals("rotor") && !key.equals("ambient") && seen.add(sound)) {
                events.add(key);
                LOG.info("[life] heard={} tick={} ms={} output={}", key, sample.tick, elapsed(), sample.output);
            }
            switch (key) {
                case "engage" -> engage = true;
                case "latch" -> latch = true;
                case "rotor" -> rotor = sound;
                case "grind" -> grind = sound;
                default -> { }
            }
        }
        if (sample.tick >= 100 && sample.tick <= 1300) {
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
            LOG.info("[life] phase={} ms={} server={} client={} rotor={} pitch={} grind={} {}", phase,
                elapsed(), sample, client == null ? -1 : client.acousticSpeed(), motor, rpm, ore, diag);
            boolean active = !phase.equals("idle") && !phase.equals("quiet");
            boolean work = active && sample.tick < 1000 && !List.of("hold", "blocked", "loss").contains(phase);
            check(client != null && (!active || client.hasAcousticState()), phase + " sync");
            check(sample.work == work && sample.hold == (phase.equals("hold") || phase.equals("blocked")), phase + " load");
            check((motor > 0) == active && (ore > 0) == work, phase + " layers");
            check(sample.trips == (sample.tick < 500 ? 0 : sample.tick < 700 ? 1 : 2), phase + " faults");
            switch (phase) {
                case "full" -> { beforeHold = sample.output; check(sample.speed == 1 && beforeHold > 0, "full"); }
                case "hold" -> { held = sample.output; check(held >= beforeHold && sample.speed == 1, "hold"); }
                case "resume" -> check(sample.output > held, "no output");
                case "blocked" -> check(sample.output == 64, "jam");
                case "clear" -> check(sample.output > 0 && sample.output < 64, "clear");
                case "loss" -> check(Math.abs(sample.speed - .8) < .03, "inertia");
                case "restart" -> check(sample.speed == 1, "restart");
                case "quiet" -> check(sample.speed == 0, "rest");
                default -> { }
            }
        }
        return sample.tick >= 1500;
    }
}
