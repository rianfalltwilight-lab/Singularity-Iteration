// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Server-owned production clock. Only the immutable reading crosses to the listening client. */
abstract class ProductionScene<T> {
    private record Frame<T>(int tick, String phase, T state) {}
    private final String name;
    private final Logger log;
    private final List<String> failures = new ArrayList<>();
    private final Set<SoundInstance> strokes = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<SoundInstance> diagnostics = Collections.newSetFromMap(new IdentityHashMap<>());
    private int peakLoops, peakDiagnostics, peakBeds;
    private volatile Frame<T> frame;
    private long start;
    private String phase;
    private boolean menu;
    private int index;

    ProductionScene(String name) {
        this.name = name;
        log = LoggerFactory.getLogger("mio_icif/" + name);
    }

    abstract void place(ServerLevel level);
    abstract T step(int tick);
    abstract void verify(String phase, T state, String diag, Map<String, Float> voices);

    final void record(int end, int... samples) {
        CycloneScene.prepare();
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            sp.teleportTo(level, .5, -60, .5, 180, 0);
            place(level);
            start = System.nanoTime();
            int[] clock = {-60};
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> {
                if (event.getServer() != level.getServer() || clock[0] > end) return;
                int tick = clock[0]++;
                if (tick == -60) begin("idle", tick);
                T state = step(tick);
                frame = new Frame<>(tick, phase, state);
            });
        });
        CaptureDirector.until(end + 450, () -> {
            Frame<T> f = frame;
            if (f == null) return false;
            menu |= CycloneScene.menuOpen();
            boolean sample = index < samples.length && f.tick >= samples[index];
            Map<String, Float> voices = sample ? new TreeMap<>() : null;
            int loops = 0, audibleTrips = 0, beds = 0;
            for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
                var id = sound.getLocation();
                if (id.getNamespace().equals("mio_icif") && (id.getPath().startsWith("machine.") || id.getPath().equals("terminal.ambient")) && sound.getVolume() > .005f) {
                    if (sound.isLooping()) loops++;
                    else if (switch (id.getPath()) {
                        case "machine.workshop.release", "machine.workshop.jam", "machine.workshop.bin",
                             "machine.macerator.contactor", "machine.macerator.chute" -> true;
                        default -> false;
                    }) {
                        audibleTrips++;
                        if (diagnostics.add(sound))
                            log.info("[{}] diagnostic={} tick={} ms={} x={} z={} gain={}", name, id.getPath(), f.tick,
                                elapsed(), sound.getX(), sound.getZ(), sound.getVolume());
                    }
                }
                if (!id.getNamespace().equals("mio_icif")) continue;
                if (CycloneScene.horizon(id.getPath()) || id.getPath().equals("machine.macerator.ambient")) {
                    if (sound.isLooping() && !(sound instanceof net.minecraft.client.resources.sounds.TickableSoundInstance s
                            && s.isStopped())) beds++;
                    continue;
                }
                if (!id.getPath().startsWith("machine.workshop.")) continue;
                String key = id.getPath().substring("machine.workshop.".length());
                if (key.equals("stroke")) {
                    if (sound.getVolume() > 0 && strokes.add(sound))
                        log.info("[{}] stroke={} ms={} tick={} volume={}", name, strokes.size(), elapsed(), f.tick, sound.getVolume());
                } else if (sample && sound.getVolume() > 0) voices.merge(key, sound.getVolume(), Float::max);
            }
            peakLoops = Math.max(peakLoops, loops);
            peakBeds = Math.max(peakBeds, beds);
            peakDiagnostics = Math.max(peakDiagnostics, audibleTrips);
            if (sample) {
                index++;
                String diag = MachineSoundManager.describe();
                log.info("[{}] phase={} ms={} tick={} server={} voices={} {}", name, f.phase, elapsed(), f.tick, f.state, voices, diag);
                double targets = value(diag, "targets");
                check(targets >= 0 && targets <= MachineSoundManager.MAX_LOOPS, f.phase + " voice budget");
                verify(f.phase, f.state, diag, voices);
            }
            return f.tick >= end;
        });
        CaptureDirector.client(2, () -> {
            check(index == samples.length && frame != null && frame.tick >= end, "incomplete route");
            check(!menu, "menu opened");
            check(peakLoops <= MachineSoundManager.MAX_LOOPS && peakDiagnostics <= 2, "live channel budget");
            check(peakBeds <= MachineSoundManager.MAX_PER_SOUND, "combined exterior channels " + peakBeds);
            log.info("[{}] soundSummary events={} peakLoops={} peakDiagnostics={} peakBeds={}", name, diagnostics.size(),
                peakLoops, peakDiagnostics, peakBeds);
            log.info("[{}] RESULT {} samples={} cues={} menu={} final={} failures={}", name,
                failures.isEmpty() ? "PASS" : "FAIL", index, strokes.size(), menu, frame, failures);
            Minecraft.getInstance().stop();
        });
    }

    final void begin(String label, int tick) {
        phase = label;
        log.info("[{}] begin={} ms={} tick={}", name, label, elapsed(), tick);
    }

    private long elapsed() { return (System.nanoTime() - start) / 1_000_000; }

    final int cues() { return strokes.size(); }

    final int heard(String shortName) { return heardPath("machine.workshop." + shortName); }

    final int heardPath(String path) {
        int n = 0;
        for (var sound : diagnostics) if (sound.getLocation().getPath().equals(path)) n++;
        return n;
    }

    final void check(boolean success, String reason) {
        if (!success) failures.add(reason);
    }

    static void input(AbstractProcessingMachineBlockEntity machine, int slot, ItemStack stack) {
        ((IItemHandlerModifiable) machine.getItemHandler()).setStackInSlot(slot, stack);
    }

    /** Fixture supplies only the allowed EU/t. The real recipe spends it and controls all machine state. */
    static long supply(AbstractProcessingMachineBlockEntity machine, long eu) {
        var store = machine.getEnergyStorage();
        return eu <= 0 ? 0 : store.generateEnergy(Math.min(eu, store.getMaxReceive()), false);
    }
}
