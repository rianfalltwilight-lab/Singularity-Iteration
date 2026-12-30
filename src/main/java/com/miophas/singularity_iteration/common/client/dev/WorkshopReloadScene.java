// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.elapsed;
import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.field;
import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Recreate the actual sound engine while four ore-fed machines keep working in the integrated world. */
final class WorkshopReloadScene {
    private enum Mode { DYNAMIC, MUTED, LEGACY }
    private record ServerProbe(String phase, int running, int output) {}
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/workshop-reload");
    private static final boolean DRY = Boolean.getBoolean("si.acoustics.noEfx");
    private static final List<String> failures = new ArrayList<>();
    private static final Set<Object> oldHandles = Collections.newSetFromMap(new IdentityHashMap<>());
    private static volatile ServerProbe probe;
    private static int phases;

    private WorkshopReloadScene() {}

    static void run() {
        AcousticLabScene.prepare();
        CaptureDirector.server(45, sp -> {
            AcousticLabScene.front(sp.serverLevel(), Blocks.STONE);
            AcousticLabScene.supply(sp.serverLevel(), true);
        });
        checkStage("before", Mode.DYNAMIC, 100);
        CaptureDirector.client(1, () -> FcsClientConfig.MACHINE_SOUNDS.set(false));
        checkStage("muted", Mode.MUTED, 35);
        CaptureDirector.client(1, () -> FcsClientConfig.MACHINE_SOUNDS.set(true));
        checkStage("restored", Mode.DYNAMIC, 65);
        CaptureDirector.client(1, () -> FcsClientConfig.MACERATOR_EFFECTS.set(false));
        checkStage("bypass", Mode.DYNAMIC, 32);
        CaptureDirector.client(1, () -> FcsClientConfig.MACERATOR_EFFECTS.set(true));
        checkStage("enabled", Mode.DYNAMIC, 32);
        CaptureDirector.client(1, () -> {
            var sounds = Minecraft.getInstance().getSoundManager();
            oldHandles.addAll(sounds.soundEngine.instanceToChannel.values());
            sounds.reload();
            LOG.info("[workshop_reload] reload ms={} oldHandles={} {}", elapsed(), oldHandles.size(), MachineSoundManager.describe());
        });
        checkStage("reloaded", Mode.DYNAMIC, 90);
        CaptureDirector.client(1, () -> FcsClientConfig.DYNAMIC_MACERATOR.set(false));
        checkStage("legacy", Mode.LEGACY, 55);
        CaptureDirector.client(1, () -> FcsClientConfig.DYNAMIC_MACERATOR.set(true));
        checkStage("dynamic", Mode.DYNAMIC, 70);
        CaptureDirector.client(3, () -> {
            check(phases == 8, "incomplete route");
            check(probe != null && probe.output >= 4, "missing recipe output");
            LOG.info("[workshop_reload] RESULT {} ms={} noEfx={} phases={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", elapsed(), DRY, phases, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static void check(boolean ok, String reason) {
        if (!ok) failures.add(reason);
    }

    private static void checkStage(String phase, Mode mode, int wait) {
        CaptureDirector.server(wait, sp -> {
            int running = 0, output = 0;
            for (int i = 0; i < 4; i++) {
                var machine = AcousticLabScene.mill(sp.serverLevel(), i);
                if (machine.isWorking()) running++;
                output += machine.getOutputItem().getCount();
            }
            AcousticLabScene.supply(sp.serverLevel(), true);
            probe = new ServerProbe(phase, running, output);
        });
        CaptureDirector.until(30, () -> probe != null && probe.phase.equals(phase));
        CaptureDirector.client(0, () -> {
            var sample = probe;
            check(sample != null && sample.phase.equals(phase) && sample.running == 4, phase + " actual processing");
            int layered = 0, legacy = 0, transientCount = 0;
            for (var entry : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.entrySet()) {
                var sound = entry.getKey();
                var id = sound.getLocation();
                if (!id.getNamespace().equals("mio_icif")) continue;
                if (id.getPath().equals("machine.loop.macerator")) legacy++;
                if ((!id.getPath().startsWith("machine.macerator.") && !CycloneScene.horizon(id.getPath()))) continue;
                if (sound.isLooping() && sound.getVolume() > .005f) layered++; else transientCount++;
                if (phase.equals("reloaded")) check(!oldHandles.contains(entry.getValue()), "stale channel handle");
            }
            var diag = MachineSoundManager.describe();
            LOG.info("[workshop_reload] phase={} ms={} server={} layered={} legacy={} transient={} {}",
                phase, elapsed(), sample, layered, legacy, transientCount, diag);
            check(transientCount == 0, phase + " stale layer or false restart");
            check(mode == Mode.DYNAMIC ? layered > 0 : layered == 0, phase + " dynamic channels");
            check(mode == Mode.LEGACY ? legacy > 0 : legacy == 0, phase + " original channels");
            check(MachineSoundManager.muted() == (mode == Mode.MUTED), phase + " mute");
            if (mode == Mode.DYNAMIC) {
                check(value(diag, "running") == 4, phase + " client state");
                check(field(diag, "efx").equals(DRY || phase.equals("bypass") ? "off" : "on"), phase + " EFX");
                double updates = value(diag, "fxUpdates");
                check(DRY ? updates == 0 : updates > 0, phase + " effect writes");
            }
            if (phase.equals("reloaded")) oldHandles.clear();
            phases++;
        });
    }
}
