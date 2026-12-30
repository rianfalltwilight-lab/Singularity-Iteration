// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A fixed listener and a changing building, then a walk through the front door. Fresh dev world only. */
final class BuildingScene {
    private enum Front { OPEN, SINGLE, DOUBLE, OFFSET, CENTER }
    private static final int Y = -60;
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/building");
    private static final List<String> failures = new ArrayList<>();
    private static long start;
    private static int samples;
    private static volatile int leftOutput, rightOutput;
    private static double singleGain, singleAmbient;
    private static int starts;

    private BuildingScene() {}

    static void run() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            for (var category : SoundSource.values())
                options.getSoundSourceOptionInstance(category).set(category == SoundSource.MASTER ? .2
                    : category == SoundSource.BLOCKS ? 1.0 : 0.0);
            start = System.nanoTime();
            LOG.info("[building] route start ms=0");
        });
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            move(sp, 8);
            for (int z = -13; z <= -4; z++) for (int x = -10; x <= 10; x++)
                for (int h = 0; h <= 4; h++)
                    if (h == 4 || z == -13 || Math.abs(x) == 10) stone(level, x, h, z, true);
            for (int i = 0; i < 8; i++) {
                level.setBlock(at(i), mio_icif_blocks.POWDER_ELC.get().defaultBlockState(), 3);
                var inv = (IItemHandlerModifiable) mill(level, i).getItemHandler();
                inv.setStackInSlot(MaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.IRON_ORE, 32));
            }
        });
        sample(65, "idle", 0, 0);
        CaptureDirector.server(1, sp -> power(sp.serverLevel(), true, true));
        sample(155, "joined", 8, 1);
        partition(true);
        sample(135, "split", 8, 2);
        partition(false);
        sample(135, "rejoined", 8, 1);

        // Same four running machines, same listener and direction. Only the front geometry changes.
        front(Front.OPEN);
        sample(160, "open", 4, 1);
        front(Front.SINGLE);
        sample(160, "single", 4, 1);
        front(Front.DOUBLE);
        sample(160, "double", 4, 1);
        front(Front.OFFSET);
        sample(160, "offset", 4, 1);
        front(Front.SINGLE);
        sample(160, "closed", 4, 1);
        front(Front.CENTER);
        sample(90, "door", 4, 1);
        traverse(8, 2);
        sample(80, "inside", 4, 1);
        traverse(2, 8);
        front(Front.SINGLE);
        traverse(8, 25);
        sample(160, "outside", 4, 1);
        CaptureDirector.server(1, sp -> {
            var level = sp.serverLevel();
            for (int i = 0; i < 8; i++) {
                int count = mill(level, i).getOutputItem().getCount();
                if (i < 4) leftOutput += count; else rightOutput += count;
            }
            power(level, false, false);
        });
        sample(145, "quiet", 0, 0);
        CaptureDirector.client(3, () -> {
            check(samples == 13, "missing phases");
            check(leftOutput > 0 && rightOutput > 0, "no recipe output");
            LOG.info("[building] RESULT {} ms={} samples={} leftOutput={} rightOutput={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", elapsed(), samples, leftOutput, rightOutput, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static long elapsed() { return (System.nanoTime() - start) / 1_000_000; }

    private static void stone(ServerLevel level, int x, int dy, int z, boolean solid) {
        level.setBlock(new BlockPos(x, Y + dy, z), (solid ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
    }

    private static void partition(boolean solid) {
        CaptureDirector.server(1, sp -> {
            for (int z = -12; z <= -4; z++) for (int h = 0; h < 4; h++) stone(sp.serverLevel(), 0, h, z, solid);
            power(sp.serverLevel(), true, true);
        });
    }

    private static void front(Front shape) {
        CaptureDirector.server(1, sp -> {
            var level = sp.serverLevel();
            for (int x = -9; x <= 9; x++) for (int h = 0; h < 4; h++) {
                boolean gap = h < 3 && ((shape == Front.OFFSET && x >= 4 && x <= 5)
                    || (shape == Front.CENTER && x >= 1 && x <= 3));
                stone(level, x, h, -4, shape != Front.OPEN && !gap);
                stone(level, x, h, -5, shape == Front.DOUBLE);
            }
            power(level, false, true);
        });
    }

    private static BlockPos at(int i) {
        return new BlockPos((i < 4 ? -3 : 2) + i % 2, Y, -8 - i / 2 % 2);
    }

    private static MaceratorBlockEntity mill(ServerLevel level, int i) {
        return (MaceratorBlockEntity) level.getBlockEntity(at(i));
    }

    @SuppressWarnings("deprecation")
    private static void power(ServerLevel level, boolean left, boolean right) {
        for (int i = 0; i < 8; i++) {
            var energy = mill(level, i).getEnergyStorageInternal();
            energy.setStored((i < 4 ? left : right) ? energy.getCapacity() : 0);
        }
    }

    private static void move(ServerPlayer sp, double distance) {
        sp.teleportTo(sp.serverLevel(), 2.5, Y, distance - 7.5, 180, 0);
    }

    private static void traverse(int from, int to) {
        int steps = Math.abs(to - from) * 2;
        for (int i = 1; i <= steps; i++) {
            double d = from + (to - from) * i / (double) steps;
            CaptureDirector.server(2, sp -> move(sp, d));
        }
        CaptureDirector.server(1, sp -> power(sp.serverLevel(), false, true));
    }

    private static void check(boolean ok, String error) {
        if (!ok) failures.add(error);
    }

    private static double metric(String diag, String key) {
        for (String word : diag.split(" "))
            if (word.startsWith(key + "=")) return Double.parseDouble(word.substring(key.length() + 1));
        return -1;
    }

    private static void sample(int wait, String phase, int expected, int banks) {
        CaptureDirector.client(0, () -> LOG.info("[building] begin={} ms={}", phase, elapsed()));
        CaptureDirector.client(wait, () -> {
            String diag = MachineSoundManager.describe();
            List<String> voices = new ArrayList<>();
            double total = 0, ambient = 0;
            for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
                var id = sound.getLocation();
                if (!id.getNamespace().equals("mio_icif") || (!id.getPath().startsWith("machine.macerator.") && !CycloneScene.horizon(id.getPath()))) continue;
                String layer = CycloneScene.layer(sound);
                voices.add(String.format(Locale.ROOT, "%s@%.2f:%.3f", layer, sound.getX(), sound.getVolume()));
                if (sound.isLooping()) total += sound.getVolume() * sound.getVolume();
                if (layer.equals("ambient")) ambient += sound.getVolume();
            }
            LOG.info("[building] phase={} ms={} voices={} power={} {}", phase, elapsed(), voices, total, diag);
            check(metric(diag, "running") == expected, phase + " running");
            check(metric(diag, "banks") == banks, phase + " banks");
            check(metric(diag, "targets") >= 0 && metric(diag, "targets") <= MachineSoundManager.MAX_LOOPS, phase + " budget");
            check(expected == 0 ? voices.isEmpty() : total > 0, phase + " channels");
            if (phase.equals("joined")) starts = (int)metric(diag, "starts");
            if (expected > 0) check(metric(diag, "starts") == starts, phase + " false start");
            var blocked = metric(diag, "blocked");
            var depth = metric(diag, "depth");
            var portal = metric(diag, "portal");
            switch (phase) {
                case "open", "door", "inside" -> check(depth == 0 && portal == 0 && blocked == 0, phase + " direct");
                case "single", "closed" -> {
                    check(depth == 1 && portal == 0 && blocked == 1 && ambient > 0, phase + " wall");
                    if (phase.equals("single")) {
                        singleGain = total;
                        singleAmbient = ambient;
                    } else check(Math.abs(singleAmbient - ambient) < .02, "closure did not restore wall sound");
                }
                case "double" -> check(depth == 2 && portal == 0 && blocked == 1 && total < singleGain, "double wall");
                case "offset" -> check(depth == 1 && portal == 1 && blocked >= .2 && blocked <= .8, "side opening");
                case "outside" -> check(ambient > 0 && voices.size() == 1, "outside ambience");
                default -> { }
            }
            samples++;
        });
    }
}
