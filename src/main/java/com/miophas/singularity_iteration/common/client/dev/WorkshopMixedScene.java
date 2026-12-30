// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.client.machine.MachineRunState;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.machine.processing.SingleInputMachineBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Four production wings, each with 128 machines on four storeys. Run in a fresh flat capture world. */
final class WorkshopMixedScene extends ProductionScene<WorkshopMixedScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/workshop_mixed");
    private static final int PER_WING = 128, TOTAL = 4 * PER_WING, STOP = 640, STOCK = 16;
    private final AbstractProcessingMachineBlockEntity[] machines = new AbstractProcessingMachineBlockEntity[TOTAL];
    private final Container[] destinations = new Container[PER_WING];
    private final int[] withdrawn = new int[TOTAL];
    private ServerPlayer listener;
    private long supplied;
    private int rejected;
    private Probe last;

    record Probe(int tick, int working, int producers, int crushed, int ingots, int flint,
                 int sorted, int returned, long suppliedEU, int errors) {}

    // Client-only. Count the existing loop assets as well as the layered workshop voices.
    private final List<Long> scans = new ArrayList<>();
    private final Set<String> events = new TreeSet<>();
    private long lastScan;
    private boolean measuring;
    private int peakChannels, peakLoops, peakAudible, peakShots;

    private WorkshopMixedScene() { super("workshop_mixed"); }

    static void run() {
        var scene = new WorkshopMixedScene();
        CaptureDirector.client(1, () -> {
            FcsClientConfig.MACHINE_SOUNDS.set(true);
            FcsClientConfig.DYNAMIC_MACERATOR.set(true);
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> scene.measure());
        });
        scene.record(780, -15, 100, 180, 300, 410, 530, 625, 760);
    }

    private static BlockPos at(int index) {
        int wing = index / PER_WING;
        int x = (wing % 2 == 0 ? -10 : 3) + index % 8;
        int z = (wing < 2 ? -8 : 5) + index / 8 % 4;
        return new BlockPos(x, -60 + index % PER_WING / 32 * 4, z);
    }

    @Override void place(ServerLevel level) {
        listener = level.players().getFirst();
        var blocks = List.of(mio_icif_blocks.POWDER_ELC.get(), mio_icif_blocks.FURNACE_ELC.get(),
            mio_icif_blocks.EXTRACTOR_ELC.get(), mio_icif_blocks.SORTER_ELC.get());
        for (int i = 0; i < TOTAL; i++) {
            var pos = at(i);
            level.setBlock(pos, blocks.get(i / PER_WING).defaultBlockState(), 3);
            machines[i] = (AbstractProcessingMachineBlockEntity) level.getBlockEntity(pos);
            if (machines[i] instanceof mio_icif_sorter_elc) {
                level.setBlock(pos.below(), Blocks.BARREL.defaultBlockState(), 3);
                destinations[i % PER_WING] = (Container) level.getBlockEntity(pos.below());
            }
        }
    }

    private void walk(int t) {
        if (t < 100 || t > 600 || t % 4 != 0) return;
        double x = -6 * ramp(t, 100, 155) + 12 * ramp(t, 195, 275)
            - 12 * ramp(t, 430, 510) + 6 * ramp(t, 550, 600);
        double z = -3 * ramp(t, 100, 155) + 6 * ramp(t, 320, 390) - 3 * ramp(t, 550, 600);
        listener.teleportTo(listener.serverLevel(), x + .5, -60, z + .5, z > 0 ? 0 : 180, 0);
    }

    private static double ramp(int tick, int from, int to) {
        return Math.clamp((double) (tick - from) / (to - from), 0, 1);
    }

    private static Item inputFor(int wing) {
        return switch (wing) {
            case 0 -> Items.IRON_ORE;
            case 1 -> Items.RAW_IRON;
            case 2 -> Items.GRAVEL;
            default -> Items.COAL;
        };
    }

    private static Item outputFor(int wing) {
        return switch (wing) {
            case 0 -> mio_icif_resources.IRON_ORE_CRUSHED.get();
            case 1 -> Items.IRON_INGOT;
            case 2 -> Items.FLINT;
            default -> Items.COAL;
        };
    }

    // Supply stock and EU only. Never assign working flags, recipe progress, output or sound states.
    private void feed(int tick) {
        for (int i = 0; i < TOTAL; i++) {
            var m = machines[i];
            int wing = i / PER_WING;
            if (tick == 0 || wing == 3 && tick % 64 == 0) {
                int slot = wing == 3 ? mio_icif_sorter_elc.BUFFER_SLOT_START : 0;
                rejected += m.getItemHandler().insertItem(slot,
                    new ItemStack(inputFor(wing), wing == 3 ? 64 : STOCK), false).getCount();
            }
            supplied += supply(m, 32);
        }
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> begin("start", t);
            case 100 -> begin("grinding", t);
            case 195 -> begin("smelting", t);
            case 320 -> begin("shipping", t);
            case 430 -> begin("extracting", t);
            case 550 -> begin("return", t);
            case STOP -> {
                begin("drain", t);
                for (int i = 0; i < TOTAL; i++) {
                    int slot = i / PER_WING == 3 ? mio_icif_sorter_elc.BUFFER_SLOT_START : 0;
                    var stock = machines[i].getItemHandler().getStackInSlot(slot);
                    withdrawn[i] = stock.getCount();
                    if (!stock.isEmpty()) input(machines[i], slot, ItemStack.EMPTY);
                }
            }
            case 720 -> begin("quiet", t);
        }
        walk(t);
        if (t >= 0 && t < STOP) feed(t);
        // Full material audits run on the server and publish an immutable reading only twice a second.
        if (t % 10 == 0) last = audit(t);
        return last;
    }

    private Probe audit(int tick) {
        int[] products = new int[4];
        int working = 0, producers = 0, returned = 0, errors = rejected;
        for (int i = 0; i < TOTAL; i++) {
            var machine = machines[i];
            int wing = i / PER_WING;
            if (machine.isRemoved()) errors++;
            int made, remaining;
            if (machine instanceof SingleInputMachineBlockEntity<?> m) {
                if (m.isWorking()) working++;
                var output = m.getOutputItem();
                if (!output.isEmpty() && !output.is(outputFor(wing))) errors++;
                made = output.getCount();
                remaining = m.getInputItem().getCount();
            } else {
                var sorter = (mio_icif_sorter_elc) machine;
                if (sorter.acousticActivity() > 0) working++;
                made = destinations[i % PER_WING].countItem(Items.COAL);
                remaining = sorter.getItemHandler().getStackInSlot(mio_icif_sorter_elc.BUFFER_SLOT_START).getCount();
            }
            int loaded = tick < 0 ? 0 : wing == 3 ? Math.min(STOP, (tick / 64 + 1) * 64) : STOCK;
            if ((loaded - remaining - withdrawn[i]) * (wing == 0 ? 2 : 1) != made) errors++;
            if (made > 0) producers++;
            products[wing] += made;
            returned += withdrawn[i];
        }
        return new Probe(tick, working, producers, products[0], products[1], products[2], products[3],
            returned, supplied, errors);
    }

    private void measure() {
        if (!measuring) return;
        if (lastScan != MachineSoundManager.scanCount()) {
            lastScan = MachineSoundManager.scanCount();
            scans.add(MachineSoundManager.lastScanNanos());
        }
        int loops = 0, shots = 0, audible = 0;
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (!id.getNamespace().equals("mio_icif") || !id.getPath().startsWith("machine.")) continue;
            if (sound.isLooping()) {
                loops++;
                if (sound.getVolume() > .005f) {
                    audible++;
                    events.add(id.getPath());
                }
            } else shots++;
        }
        peakChannels = Math.max(peakChannels, loops + shots);
        peakLoops = Math.max(peakLoops, loops);
        peakShots = Math.max(peakShots, shots);
        peakAudible = Math.max(peakAudible, audible);
    }

    @Override void verify(String phase, Probe state, String diag, Map<String, Float> voices) {
        boolean on = state.tick >= 0 && state.tick < STOP;
        check(state.errors == 0, phase + " material imbalance");
        check(state.working == (on ? TOTAL : 0), phase + " server activity");
        check((value(diag, "targets") > 0) == on, phase + " allocated loops");
        int active = 0;
        var level = Minecraft.getInstance().level;
        for (int i = 0; i < TOTAL; i++) {
            var be = level.getBlockEntity(at(i));
            if (be instanceof mio_icif_sorter_elc sorter ? sorter.acousticActivity() > 0
                    : be != null && MachineRunState.isRunning(be.getBlockState())) active++;
        }
        check(active == (on ? TOTAL : 0), phase + " client activity " + active);
        LOG.info("[workshop_mixed] probe={} clientActive={} serverActive={} products={}/{}/{}/{}",
            phase, active, state.working, state.crushed, state.ingots, state.flint, state.sorted);
        if (on && !measuring) {
            measuring = true;
            lastScan = MachineSoundManager.scanCount();
        }
        if (phase.equals("return")) {
            measuring = false;
            Collections.sort(scans);
            double p95 = scans.isEmpty() ? 0 : scans.get((int) Math.ceil(.95 * scans.size()) - 1) / 1e6;
            LOG.info(String.format(Locale.ROOT,
                "[workshop_mixed] stats machines=%d scans=%d scanP95=%.4f peakChannels=%d peakLoops=%d peakAudibleLoops=%d peakShots=%d events=%s",
                TOTAL, scans.size(), p95, peakChannels, peakLoops, peakAudible, peakShots, events));
            check(scans.size() >= 30 && p95 > 0, "insufficient scan coverage");
            check(peakAudible > 0 && peakAudible <= MachineSoundManager.MAX_LOOPS, "mixed voice budget");
        }
        if (phase.equals("quiet")) {
            check(!measuring && scans.size() >= 30, "incomplete measurement window");
            check(events.contains("machine.macerator.near") || events.contains("machine.macerator.group"), "silent mills");
            check(events.contains("machine.workshop.belt"), "silent sorters");
            for (String event : List.of("electric_furnace", "extractor"))
                check(events.contains("machine.loop." + event), "silent " + event);
            check(state.producers == TOTAL && state.sorted == STOP * PER_WING && state.suppliedEU > 0, "missing output");
            check(Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet().stream().noneMatch(s ->
                s.isLooping() && s.getLocation().getNamespace().equals("mio_icif")
                    && s.getLocation().getPath().startsWith("machine.") && s.getVolume() > .005f), "loop after shutdown");
        }
    }
}
