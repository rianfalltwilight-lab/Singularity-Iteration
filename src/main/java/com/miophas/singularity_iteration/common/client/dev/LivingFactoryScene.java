// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Fresh integrated test world only. The fixture supplies power, moves actual outputs and reads the line. */
final class LivingFactoryScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/living-factory");
    private static final BlockPos PRESS = CycloneScene.AT;
    private static final boolean FLOW = "flow".equals(System.getProperty("si.capture.scene"));
    private static final int EXTRA = FLOW ? 880 : 0;
    private static final int END = 2060 + EXTRA;
    private static double peakOnset, nearWork, farWork;
    private static int handoffs;
    private static final int[] SAMPLES = FLOW
        ? new int[]{-12, 245, 399, 575, 1065, 1219, 1395, 1715, 1905, 2055, 2290, 2445, 2810, 2930}
        : new int[]{-12, 245, 399, 575, 835, 1025, 1175, 1410, 1565, 1930, 2050};
    private static final String[] PHASES = FLOW
        ? new String[]{"idle", "line", "drain", "empty", "farLine", "farDrain", "farEmpty", "refeed", "limited",
            "restored", "outside", "returned", "bulk", "steady"}
        : new String[]{"idle", "line", "drain", "empty", "refeed", "limited", "restored",
        "outside", "returned", "bulk", "steady"};
    private static final List<String> failures = new ArrayList<>();
    private record Probe(int tick, int grinding, boolean pressBusy, boolean limited, long eu, int transferred,
                         int queued, int finished, int producers, int products, long syncs, boolean conserved) {}
    private static volatile Probe probe;
    private static long start;
    private static int index, productsAtStart, limitOutput, steadyTicks, peakLoops, peakTargets, scanSamples;
    private static long lastScan, syncsAtStart;
    private static boolean sawStroke, menu, timing;

    private LivingFactoryScene() {}

    static void run() {
        CycloneScene.prepare();
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            move(sp, 5);
            var line = new Line(level);
            start = System.nanoTime();
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> {
                if (event.getServer() == level.getServer() && line.time <= END) line.step(sp);
            });
        });
        CaptureDirector.until(2900 + EXTRA, LivingFactoryScene::watch);
        CaptureDirector.client(2, () -> {
            if (timing) WorkshopMetrics.end();
            check(probe != null && probe.tick == END && index == SAMPLES.length, "incomplete route");
            if (FLOW) {
                check(peakOnset > .2 && handoffs > 0, "missing load transfer");
                check(nearWork > 1.4 && farWork > 1.4 && Math.abs(nearWork - farWork) < .55, "distance changed work");
                LOG.info("[flow] peak={} handoffs={} near={} far={}", peakOnset, handoffs, nearWork, farWork);
            }
            check(!menu && sawStroke, "menu opened or missing real stroke sound");
            check(steadyTicks >= 90 && scanSamples >= 8 && peakLoops > 0, "short stability sample");
            check(peakTargets <= MachineSoundManager.MAX_LOOPS, "target overflow");
            LOG.info("[living_factory] RESULT {} ms={} samples={} steadyTicks={} scans={} peakTargets={} steadyPeakLoops={} stroke={} final={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", elapsed(), index, steadyTicks, scanSamples, peakTargets, peakLoops, sawStroke, probe, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static void move(ServerPlayer sp, double distance) {
        sp.teleportTo(sp.serverLevel(), .5, -60, distance - 4.5, 180, 0);
    }

    private static long elapsed() { return (System.nanoTime() - start) / 1_000_000; }

    private static void mark(String phase, int tick) {
        LOG.info("[living_factory] begin={} tick={} ms={}", phase, tick, elapsed());
    }

    private static void put(AbstractProcessingMachineBlockEntity machine, ItemStack stack) {
        ((IItemHandlerModifiable) machine.getItemHandler()).setStackInSlot(0, stack);
    }

    private static AbstractProcessingMachineBlockEntity place(ServerLevel level, BlockPos at, Block block) {
        level.setBlock(at, block.defaultBlockState(), 3);
        return (AbstractProcessingMachineBlockEntity) level.getBlockEntity(at);
    }

    @SuppressWarnings("deprecation")
    private static void supply(AbstractProcessingMachineBlockEntity machine) {
        var storage = machine.getEnergyStorageInternal();
        storage.setStored(storage.getCapacity());
    }

    /** Only touched by the server thread. Five rods per mill make ten press loads. No press input is fabricated. */
    private static final class Line {
        final ServerLevel level;
        final AdvancedMaceratorBlockEntity[] mills;
        final AdvancedCompressorBlockEntity press;
        final List<AbstractProcessingMachineBlockEntity> bulk = new ArrayList<>();
        int time = -60, transferred, fed;
        boolean limited, conserved = true, drained, empty;

        Line(ServerLevel level) {
            this.level = level;
            mills = new AdvancedMaceratorBlockEntity[]{CycloneScene.place(level, PRESS.west(2)),
                CycloneScene.place(level, PRESS.west(1))};
            press = (AdvancedCompressorBlockEntity) place(level, PRESS, mio_icif_blocks.COMPRESSOR_ADVANCED_ELC.get());
            for (int x = -8; x <= 8; x++) for (int y = -60; y <= -56; y++) {
                if (Math.abs(x) <= 1 && y < -57) continue;
                level.setBlock(new BlockPos(x, y, 7), Blocks.STONE.defaultBlockState(), 3);
            }
        }

        void gate(boolean close) {
            for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
                level.setBlock(new BlockPos(x, y, 7), (close ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
        }

        void transfer(AdvancedMaceratorBlockEntity mill) {
            var from = mill.getItemHandler();
            var to = press.getItemHandler();
            var dust = from.getStackInSlot(AdvancedMaceratorBlockEntity.OUTPUT_SLOT);
            if (dust.isEmpty()) return;
            if (!dust.is(Items.BLAZE_POWDER)) { conserved = false; return; }
            if (!to.insertItem(0, dust, true).isEmpty()) return;
            var stack = from.extractItem(AdvancedMaceratorBlockEntity.OUTPUT_SLOT, dust.getCount(), false);
            transferred += stack.getCount();
            if (!to.insertItem(0, stack, false).isEmpty()) conserved = false;
        }

        // Four 32-machine banks. All are continuously powered and have room for the entire measured window.
        void install(int family) {
            Block block = switch (family) {
                case 0 -> mio_icif_blocks.POWDER_ELC.get();
                case 1 -> mio_icif_blocks.POWDER_ADVANCED_ELC.get();
                case 2 -> mio_icif_blocks.COMPRESSOR_ADVANCED_ELC.get();
                default -> mio_icif_blocks.METAL_FORMER.get();
            };
            for (int i = 0; i < 32; i++) {
                var at = new BlockPos((family % 2 == 0 ? -10 : 7) + i % 4, -60 + 4 * (i / 16),
                    (family < 2 ? -10 : 8) + i / 4 % 4);
                var machine = place(level, at, block);
                put(machine, switch (family) {
                    case 2 -> new ItemStack(Items.BLAZE_POWDER, 60);
                    case 3 -> new ItemStack(Items.IRON_INGOT, 32);
                    default -> new ItemStack(Items.IRON_ORE, 30);
                });
                bulk.add(machine);
            }
        }

        @SuppressWarnings("deprecation")
        void step(ServerPlayer sp) {
            int clock = time++;
            // Insert a second identical batch behind the wall after the first coast.
            // Keep the original supply and stress-test schedule relative to the end of the comparison.
            boolean repeat = FLOW && clock >= 620 && clock < 620 + EXTRA;
            int t = repeat ? 500 + clock % 10 : clock >= 620 + EXTRA ? clock - EXTRA : clock;
            if (repeat) {
                if (clock == 620) mark("walkOut", clock);
                if (clock <= 720 && clock % 2 == 0) move(sp, 5 + (clock-620) / 5.);
                if (clock == 720) gate(true);
                if (clock == 820) {
                    mark("farFeed", clock);
                    for (var mill : mills) { fed += 5; put(mill, new ItemStack(Items.BLAZE_ROD, 5)); }
                }
                if (clock == 1400) { gate(false); mark("walkBack", clock); }
                if (clock >= 1400 && clock % 2 == 0) move(sp, 25 - (clock-1400) / 5.);
            }
            if (t == -60) mark("idle", t);
            if (t == 0 || t == 620) {
                mark(t == 0 ? "feed" : "refeed", t);
                for (var mill : mills) {
                    int count = t == 0 ? 5 : 32;
                    fed += count;
                    put(mill, new ItemStack(Items.BLAZE_ROD, count));
                }
            }
            var tank = press.getEnergyStorageInternal();
            // Draw off residual energy between completed strokes. Leave the current stroke intact.
            if (t >= 900 && t < 1080 && !limited && press.getProgress() == 0) {
                mark("limited", t);
                tank.setStored(0);
                limited = true;
            }
            if (t == 1080) { mark("restored", t); limited = false; }
            if (t == 1120) {
                var mill = place(level, PRESS.west(4), mio_icif_blocks.POWDER_ELC.get());
                put(mill, new ItemStack(Items.IRON_ORE, 32));
                var former = place(level, PRESS.east(3), mio_icif_blocks.METAL_FORMER.get());
                put(former, new ItemStack(Items.IRON_INGOT, 32));
            }
            if (t == 1190) mark("depart", t);
            if (t >= 1190 && t <= 1290 && t % 2 == 0) move(sp, 5 + (t - 1190) / 5.);
            if (t == 1250) gate(true);
            if (t == 1290) mark("outside", t);
            if (t == 1440) { mark("return", t); gate(false); }
            if (t >= 1440 && t <= 1540 && t % 2 == 0) move(sp, 25 - (t - 1440) / 5.);
            if (t == 1580) mark("bulk", t);
            if (t >= 1580 && t <= 1610 && t % 10 == 0) install((t - 1580) / 10);
            int working = 0, remaining = 0, storedDust = 0;
            long updates = press.acousticSyncCount();
            for (var mill : mills) {
                if (t >= 0 && t % 10 == 0) supply(mill);
                if (mill.isWorking()) working++;
                transfer(mill);
                remaining += mill.getItemHandler().getStackInSlot(0).getCount();
                storedDust += mill.getOutputItem().getCount();
                updates += mill.acousticSyncCount();
            }
            if (!drained && t > 0 && remaining == 0) { drained = true; mark("drain", t); }
            if (limited) tank.setStored(tank.getAmount() + 3);
            else if (t >= 0 && t % 10 == 0) supply(press);
            if (t >= 1120 && t % 10 == 0) {
                supply((MaceratorBlockEntity) level.getBlockEntity(PRESS.west(4)));
                supply((mio_icif_metal_former) level.getBlockEntity(PRESS.east(3)));
            }
            int producers = 0, products = 0;
            for (var machine : bulk) {
                if (t % 10 == 0) supply(machine);
                if (t == 1900 && machine instanceof AdvancedCompressorBlockEntity)
                    machine.getItemHandler().insertItem(0, new ItemStack(Items.BLAZE_POWDER, 10), false);
                if (machine instanceof AdvancedMaceratorBlockEntity mill) updates += mill.acousticSyncCount();
                if (machine instanceof AdvancedCompressorBlockEntity high) updates += high.acousticSyncCount();
                int count = machine.getItemHandler().getStackInSlot(
                    machine instanceof AdvancedCompressorBlockEntity || machine instanceof AdvancedMaceratorBlockEntity ? 1 : 2).getCount();
                if (count > 0) producers++;
                products += count;
            }
            var result = press.getItemHandler().getStackInSlot(AdvancedCompressorBlockEntity.OUTPUT_SLOT);
            int queued = press.getItemHandler().getStackInSlot(0).getCount();
            if (!empty && drained && result.getCount() == 10 && queued == 0) {
                empty = true;
                mark("empty", t);
            }
            conserved &= (result.isEmpty() || result.is(Items.BLAZE_ROD))
                && (fed - remaining) * 5 == transferred + storedDust
                && transferred == queued + 5 * result.getCount();
            probe = new Probe(clock, working, press.getProgress() > 0, limited, tank.getAmount(), transferred,
                queued, result.getCount(), producers, products, updates, conserved);
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok && failures.size() < 24) failures.add(message);
    }

    private static boolean watch() {
        Probe now = probe;
        if (now == null) return false;
        menu |= CycloneScene.menuOpen();
        if (now.tick >= 1920 + EXTRA && !timing) {
            timing = true;
            mark("steady", now.tick);
            WorkshopMetrics.begin("living_factory_128");
            productsAtStart = now.products;
            syncsAtStart = now.syncs;
        }
        boolean sample = index < SAMPLES.length && now.tick >= SAMPLES[index];
        boolean scan = lastScan != MachineSoundManager.scanCount();
        if (scan) lastScan = MachineSoundManager.scanCount();
        String diag = scan || sample ? MachineSoundManager.describe() : "";
        if (scan || sample) {
            int targets = (int) value(diag, "targets");
            peakTargets = Math.max(peakTargets, targets);
            check(targets >= 0 && targets <= MachineSoundManager.MAX_LOOPS, "budget at " + now.tick);
            if (scan && timing) scanSamples++;
            if (FLOW && scan) {
                double work = value(diag, "flowWork"), onset = value(diag, "flowPeak"), trim = value(diag, "flowTrim");
                if (now.tick >= 0 && now.tick < 610) {
                    peakOnset = Math.max(peakOnset, onset);
                    if (now.tick > 100 && onset > .1 && trim < .98) handoffs++;
                }
                check(work >= 0 && onset >= 0 && onset <= 1 && trim >= .51 && trim <= 1, "flow bounds");
                LOG.info("[flow] ms={} tick={} mills={} press={} queued={} finished={} work={} peak={} trim={} targets={}",
                    elapsed(), now.tick, now.grinding, now.pressBusy, now.queued, now.finished, work, onset, trim, targets);
            }
        }
        List<String> layers = sample ? new ArrayList<>() : null;
        int loops = 0;
        var mc = Minecraft.getInstance();
        for (var sound : mc.getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var layer = CycloneScene.layer(sound);
            if ("machine.workshop.stroke".equals(layer) && sound.getVolume() > .005f) sawStroke = true;
            if (layer.isEmpty() || !sound.isLooping() || sound.getVolume() <= .005f) continue;
            loops++;
            if (sample) layers.add(layer);
            if (sample && now.tick >= 2050 + EXTRA)
                LOG.info("[living_factory] sustain={} gain={} pitch={}", sound.getLocation().getPath(),
                    sound.getVolume(), sound.getPitch());
        }
        if (timing) {
            peakLoops = Math.max(peakLoops, loops);
            steadyTicks++;
        }
        if (sample) {
            var phase = PHASES[index++];
            var client = (AdvancedCompressorBlockEntity) mc.level.getBlockEntity(PRESS);
            boolean known = client != null && client.hasAcousticState();
            LOG.info("[living_factory] phase={} ms={} server={} clientStrokes={} pressure={} loops={} {}",
                phase, elapsed(), now, known ? client.acousticStrokes() : -1,
                known ? client.acousticPressure() : -1, layers, diag);
            check(now.conserved, phase + " lost material");
            if (!phase.equals("idle")) {
                check(known, phase + " missing press sync");
                if (known) check(Math.abs(now.finished - client.acousticStrokes()) <= 1, phase + " stroke count drift");
            }
            switch (phase) {
                case "idle" -> check(now.finished == 0 && loops == 0, "not idle");
                case "farLine", "farDrain", "farEmpty" -> {
                    check(layers.stream().allMatch("ambient"::equals), phase + " leaked detail");
                    if (phase.equals("farLine")) {
                        farWork = value(diag, "flowWork");
                        check(now.grinding == 2 && now.finished > 10 && layers.contains("ambient"), "far batch");
                    } else if (phase.equals("farDrain")) {
                        check(now.grinding == 0 && now.transferred == 100 && now.queued > 0, "far handoff");
                    } else check(now.finished == 20 && now.queued == 0 && !now.pressBusy, "far empty");
                }
                case "line" -> {
                    if (FLOW) nearWork = value(diag, "flowWork");
                    check(now.grinding == 2 && now.finished > 0 && now.queued > 0, "initial chain");
                    check(value(diag, "cyWork") == 2 && layers.contains("grind")
                        && layers.contains("machine.workshop.press"), "mixed grinding and press");
                }
                case "drain" -> {
                    check(now.grinding == 0 && now.transferred == 50 && now.queued > 0, "press did not drain stock");
                    check(value(diag, "cyWork") == 0 && !layers.contains("grind")
                        && layers.contains("machine.workshop.press"), "load did not pass downstream");
                }
                case "empty" -> check(now.finished == 10 && now.queued == 0 && !now.pressBusy
                    && value(diag, "pressing") == 0 && !layers.contains("machine.workshop.press"), "exhausted line");
                case "refeed" -> check(now.finished > 10 && now.grinding == 2 && layers.contains("grind")
                    && layers.contains("machine.workshop.press"), "restart");
                case "limited" -> {
                    limitOutput = now.finished;
                    check(now.limited && now.queued > 0 && !now.pressBusy && now.eu > 0 && now.eu < 1200,
                        "weak supply not charging");
                    check(known && client.acousticPumping() && !client.acousticPressing()
                        && layers.contains("machine.workshop.pump") && !layers.contains("machine.workshop.press"), "pump under load");
                }
                case "restored" -> check(!now.limited && now.finished > limitOutput && layers.contains("machine.workshop.press"),
                    "pressure recovery");
                case "outside" -> check(layers.contains("ambient") && layers.stream().allMatch("ambient"::equals), "exterior bed");
                case "returned" -> check(layers.contains("machine.workshop.roll") && layers.contains("machine.workshop.press"),
                    "lost workshop detail after return");
                case "bulk", "steady" -> {
                    check(now.producers == 128, phase + " incomplete production");
                    check(value(diag, "running") >= 32 && value(diag, "cyWork") >= 32
                        && value(diag, "forming") >= 32 && value(diag, "pressing") >= 32, phase + " missing family");
                    check(loops >= 2 && loops <= MachineSoundManager.MAX_LOOPS, phase + " live channels");
                }
            }
        }
        if (now.tick < END) return false;
        check(now.products > productsAtStart && now.conserved, "no bulk progress or material lost");
        check(peakLoops <= MachineSoundManager.MAX_LOOPS, "steady loop count");
        LOG.info("[living_factory] window ms={} gainedProducts={} pressAndRotorSyncBatches={}",
            elapsed(), now.products - productsAtStart, now.syncs - syncsAtStart);
        return true;
    }
}
