// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.slf4j.LoggerFactory;

/** Dev-only measurements. A scan is the manager's search and scheduling work, not OpenAL's CPU time. */
final class WorkshopMetrics {
    private static String stage;
    private static long lastFrame, lastScan;
    private static long warmScan, warmPeak;
    private static int ticks, peak;
    private static final List<Long> frames = new ArrayList<>(), scans = new ArrayList<>();
    private static final Set<SoundInstance> instances = Collections.newSetFromMap(new IdentityHashMap<>());

    static void begin(String name) {
        LoggerFactory.getLogger("mio_icif/workshop").info("[workshop_warmup] label={} peakScanMs={}", name, warmPeak / 1e6);
        warmPeak = 0;
        stage = name;
        frames.clear();
        scans.clear();
        instances.clear();
        ticks = peak = 0;
        lastFrame = 0;
        lastScan = MachineSoundManager.scanCount();
    }

    static void frame() {
        if (stage == null) return;
        long now = System.nanoTime();
        if (lastFrame != 0) frames.add(now - lastFrame);
        lastFrame = now;
    }

    static void tick() {
        if (stage == null) {
            if (warmScan != MachineSoundManager.scanCount()) {
                warmScan = MachineSoundManager.scanCount();
                warmPeak = Math.max(warmPeak, MachineSoundManager.lastScanNanos());
            }
            return;
        }
        ticks++;
        if (MachineSoundManager.scanCount() != lastScan) {
            lastScan = MachineSoundManager.scanCount();
            scans.add(MachineSoundManager.lastScanNanos());
        }
        int active = 0;
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (id.getNamespace().equals("mio_icif") && (id.getPath().startsWith("machine.macerator.")
                    || id.getPath().startsWith("machine.workshop."))) {
                instances.add(sound);
                active++;
            }
        }
        peak = Math.max(peak, active);
    }

    private static double percentile(List<Long> sorted, double q) {
        return sorted.isEmpty() ? 0 : sorted.get((int)Math.ceil(sorted.size() * q) - 1) / 1e6;
    }

    static void end() {
        String label = stage;
        warmScan = MachineSoundManager.scanCount();
        stage = null;
        Collections.sort(frames);
        Collections.sort(scans);
        double total = scans.stream().mapToLong(Long::longValue).sum() / 1e6;
        LoggerFactory.getLogger("mio_icif/workshop").info(String.format(Locale.ROOT,
            "[workshop_stats] label=%s ticks=%d scans=%d scanMsPerTick=%.5f scanMedian=%.4f scanP95=%.4f scanMax=%.4f frames=%d frameMedian=%.3f frameP95=%.3f frameP99=%.3f peakChannels=%d instances=%d",
            label, ticks, scans.size(), total / Math.max(1, ticks), percentile(scans,.5), percentile(scans,.95),
            percentile(scans,1), frames.size(), percentile(frames,.5), percentile(frames,.95), percentile(frames,.99),
            peak, instances.size()));
    }
}
