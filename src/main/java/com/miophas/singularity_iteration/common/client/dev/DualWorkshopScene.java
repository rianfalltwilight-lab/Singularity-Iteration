// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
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

/** Developer-only integrated game. The same route runs against the original one-bank baseline. */
final class DualWorkshopScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/dual-workshop");
    private static final int WEST = -1, EAST = 1, Y = -60;
    private static final List<String> failures = new ArrayList<>();
    private static boolean multi;
    private static volatile int leftOutput, rightOutput;
    private static long start;
    private static int samples, continuityTicks;
    private static SoundInstance reference;
    private static Object channel;
    private static int interruptions;
    private static float openAmbient;

    private DualWorkshopScene() {}

    static void run() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            for (var category : SoundSource.values())
                options.getSoundSourceOptionInstance(category).set(category == SoundSource.MASTER ? .2
                    : category == SoundSource.BLOCKS ? 1.0 : 0.0);
            multi = MachineSoundManager.describe().contains("banks=");
            start = System.nanoTime();
            LOG.info("[dual_workshop] route start mode={}", multi ? "multi" : "baseline");
        });
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            walk(sp, 0);
            build(level, WEST);
            build(level, EAST);
        });
        sample(65, "idle", 0, 0);
        supply(true, false);
        sample(125, "west", 16, 0);
        supply(true, true);
        sample(125, "both", 16, 16);
        CaptureDirector.server(1, sp -> {
            door(sp.serverLevel(), WEST, true);
            power(sp.serverLevel(), true, true);
        });
        sample(95, "west_closed", 16, 16);
        CaptureDirector.server(1, sp -> door(sp.serverLevel(), WEST, false));
        sample(90, "west_open", 16, 16);
        supply(true, true);
        traverse(0, -8);
        sample(85, "inside", 16, 16);
        supply(true, true);
        traverse(-8, 0);
        sample(95, "center", 16, 16);
        supply(false, true);
        CaptureDirector.until(140, () -> {
            var map = Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel;
            if (multi && (reference == null || channel == null || map.get(reference) != channel)) interruptions++;
            continuityTicks++;
            return false;
        });
        sample(0, "west_off", 0, 16);
        supply(true, true);
        sample(130, "west_restart", 16, 16);
        CaptureDirector.server(1, sp -> {
            leftOutput = output(sp.serverLevel(), WEST);
            rightOutput = output(sp.serverLevel(), EAST);
            power(sp.serverLevel(), false, false);
        });
        sample(165, "quiet", 0, 0);
        CaptureDirector.client(3, () -> {
            check(samples == 10, "incomplete route");
            check(leftOutput > 0 && rightOutput > 0, "no recipe output");
            if (multi) check(continuityTicks >= 140 && interruptions == 0, "east interrupted during west outage");
            if (multi) {
                var diag = MachineSoundManager.describe();
                check(metric(diag, "batches") > 0 && metric(diag, "merged") > 0, "no grouped recipe cues");
            }
            LOG.info("[dual_workshop] RESULT {} mode={} westOutput={} eastOutput={} continuityTicks={} interruptions={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", multi ? "multi" : "baseline-single-bank",
                leftOutput, rightOutput, continuityTicks, interruptions, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static void build(ServerLevel level, int side) {
        for (int d = 5; d <= 15; d++) for (int z = -5; z <= 5; z++) for (int y = 0; y <= 4; y++) {
            if (y == 4 || d == 5 || d == 15 || Math.abs(z) == 5)
                level.setBlock(new BlockPos(side * d, Y + y, z), Blocks.STONE.defaultBlockState(), 3);
        }
        door(level, side, false);
        for (int i = 0; i < 16; i++) {
            var pos = at(side, i);
            level.setBlock(pos, mio_icif_blocks.POWDER_ELC.get().defaultBlockState(), 3);
            var items = (IItemHandlerModifiable) machine(level, pos).getItemHandler();
            items.setStackInSlot(MaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.IRON_ORE, 32));
        }
    }

    private static void door(ServerLevel level, int side, boolean closed) {
        for (int z = -2; z <= 2; z++) for (int h = 0; h < 3; h++)
            level.setBlock(new BlockPos(side * 5, Y + h, z), (closed ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
    }

    private static BlockPos at(int side, int i) { return new BlockPos(side * (10 + i / 4), Y, i % 4 - 2); }

    private static MaceratorBlockEntity machine(ServerLevel level, BlockPos pos) {
        return (MaceratorBlockEntity) level.getBlockEntity(pos);
    }

    private static int output(ServerLevel level, int side) {
        int total = 0;
        for (int i = 0; i < 16; i++) total += machine(level, at(side, i)).getOutputItem().getCount();
        return total;
    }

    private static void supply(boolean west, boolean east) {
        CaptureDirector.server(1, sp -> power(sp.serverLevel(), west, east));
    }

    @SuppressWarnings("deprecation")
    private static void power(ServerLevel level, boolean west, boolean east) {
        for (int side : new int[]{WEST, EAST}) for (int i = 0; i < 16; i++) {
            var energy = machine(level, at(side, i)).getEnergyStorageInternal();
            boolean on = side == WEST ? west : east;
            energy.setStored(on ? energy.getCapacity() : 0);
        }
    }

    private static void traverse(int from, int to) {
        for (int i = 1; i <= 40; i++) {
            double x = from + (to - from) * i / 40.0;
            CaptureDirector.server(2, sp -> walk(sp, x));
        }
    }

    private static void walk(ServerPlayer sp, double x) {
        sp.teleportTo(sp.serverLevel(), .5 + x, Y, .5, 180, 0);
    }

    private static void check(boolean ok, String why) {
        if (!ok) failures.add(why);
    }

    private static int metric(String description, String name) {
        for (String token : description.split(" "))
            if (token.startsWith(name + "=")) return Integer.parseInt(token.substring(name.length() + 1));
        return -1;
    }

    private static void sample(int wait, String phase, int west, int east) {
        CaptureDirector.client(wait, () -> {
            var map = Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel;
            var voices = new ArrayList<String>();
            int left = 0, right = 0;
            float ambient = 0, best = 0;
            var diag = MachineSoundManager.describe();
            for (var entry : map.entrySet()) {
                SoundInstance sound = entry.getKey();
                var id = sound.getLocation();
                if (!id.getNamespace().equals("mio_icif") || (!id.getPath().startsWith("machine.macerator.") && !CycloneScene.horizon(id.getPath()))) continue;
                String layer = CycloneScene.layer(sound);
                boolean isWest = sound.getX() < .5;
                voices.add(String.format(Locale.ROOT, "%s/%s@%.1f:%.3f#%x", isWest ? "W" : "E", layer,
                    sound.getX(), sound.getVolume(), System.identityHashCode(sound)));
                if (!sound.isLooping() || sound.getVolume() <= .005f) continue;
                if (isWest) left++; else right++;
                if (isWest && layer.equals("ambient")) ambient = sound.getVolume();
                if (phase.equals("center") && !isWest && sound.getVolume() > best) {
                    best = sound.getVolume();
                    reference = sound;
                    channel = entry.getValue();
                }
            }
            LOG.info("[dual_workshop] phase={} ms={} voices={} {}", phase, (System.nanoTime() - start) / 1000000, voices, diag);
            check(metric(diag, "running") == west + east, phase + " running");
            int slots = metric(diag, "targets");
            check(slots >= 0 && slots <= MachineSoundManager.MAX_LOOPS, phase + " budget");
            if (west + east == 0) check(voices.isEmpty(), phase + " lingering voices");
            if (multi) {
                check((left > 0) == (west > 0), phase + " west");
                check((right > 0) == (east > 0), phase + " east");
                check(metric(diag, "banks") == (west > 0 ? 1 : 0) + (east > 0 ? 1 : 0), phase + " banks");
                if (phase.equals("both")) openAmbient = ambient;
                if (phase.equals("west_closed")) check(ambient > openAmbient, "west occlusion");
                if (phase.equals("west_open")) check(ambient <= openAmbient + .02f, "west reopening");
            }
            samples++;
        });
    }
}
