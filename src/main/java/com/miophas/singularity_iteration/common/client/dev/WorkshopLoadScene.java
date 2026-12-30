// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Fresh superflat integrated world only. Run with -PsiCaptureScene=workshop_load. */
final class WorkshopLoadScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/workshop-load");
    private static final int[][] BANKS = {
        {-14, 0}, {14, 0}, {0, -14}, {0, 14}, {-14, -14}, {14, -14}, {-14, 14}, {14, 14}
    };
    private static final int[] FLOORS = {-53, -46, -60, -39};
    private static final List<String> failures = new ArrayList<>();
    private static int samples;
    private static volatile int producing;
    private static volatile int output;

    private WorkshopLoadScene() {}

    static void run() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            options.getSoundSourceOptionInstance(SoundSource.MASTER).set(.2);
            options.getSoundSourceOptionInstance(SoundSource.BLOCKS).set(1.0);
            options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            options.getSoundSourceOptionInstance(SoundSource.WEATHER).set(0.0);
            options.getSoundSourceOptionInstance(SoundSource.AMBIENT).set(0.0);
            FcsClientConfig.MACHINE_SOUNDS.set(true);
        });
        CaptureDirector.server(40, sp -> {
            ServerLevel level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            level.setBlock(new BlockPos(0, -51, 0), Blocks.STONE.defaultBlockState(), 3);
            sp.teleportTo(level, .5, -50, .5, 180, 0);
        });
        sample("empty", 0, false, false);
        int previous = 0;
        for (int total : new int[]{1, 32, 164, 512}) {
            for (int i = previous; i < total; i += 128) {
                int start = i;
                CaptureDirector.server(1, sp -> install(sp.serverLevel(), start, Math.min(start + 128, total)));
            }
            sample("mills" + total, total, false, false);
            previous = total;
        }
        // Two layers of non-machine block entities per floor. Their positions don't intersect the mills.
        for (int i = 0; i < 512; i += 128) {
            int start = i;
            CaptureDirector.server(1, sp -> {
                for (int n = start; n < start + 128; n++) {
                    for (int dy : new int[]{2, 4})
                        sp.serverLevel().setBlock(at(n).above(dy), Blocks.BARREL.defaultBlockState(), 3);
                }
            });
        }
        sample("mills512_barrels1024", 512, true, false);
        CaptureDirector.client(1, () -> FcsClientConfig.MACHINE_SOUNDS.set(false));
        sample("mills512_barrels1024_muted", 512, true, true);
        CaptureDirector.server(1, sp -> {
            int active = 0, count = 0;
            for (int i = 0; i < 512; i++) {
                int items = mill(sp.serverLevel(), i).getOutputItem().getCount();
                if (items > 0) active++;
                count += items;
            }
            producing = active;
            output = count;
        });
        CaptureDirector.client(12, () -> {
            FcsClientConfig.MACHINE_SOUNDS.set(true);
            if (samples != 7) failures.add("incomplete samples " + samples);
            if (producing != 512) failures.add("missing recipe output");
            LOG.info("[workshop_load] RESULT {} samples={} producers={} output={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", samples, producing, output, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static BlockPos at(int index) {
        int[] center = BANKS[index / 16 % BANKS.length];
        return new BlockPos(center[0] + index % 4 - 2, FLOORS[index / 128], center[1] + index / 4 % 4 - 2);
    }

    private static MaceratorBlockEntity mill(ServerLevel level, int index) {
        return (MaceratorBlockEntity) level.getBlockEntity(at(index));
    }

    private static void install(ServerLevel level, int from, int to) {
        for (int i = from; i < to; i++) {
            level.setBlock(at(i), mio_icif_blocks.POWDER_ELC.get().defaultBlockState(), 3);
            var inventory = (IItemHandlerModifiable) mill(level, i).getItemHandler();
            inventory.setStackInSlot(MaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.IRON_ORE, 32));
        }
    }

    @SuppressWarnings("deprecation")
    private static void refill(ServerLevel level, int total) {
        for (int i = 0; i < total; i++) {
            var storage = mill(level, i).getEnergyStorageInternal();
            storage.setStored(storage.getCapacity());
        }
    }

    private static int field(String line, String key) {
        for (String token : line.split(" "))
            if (token.startsWith(key + "=")) return Integer.parseInt(token.substring(key.length() + 1));
        return -1;
    }

    // Keep diagnostic formatting and direct block entity lookups outside timed windows.
    private static void verify(String name, int mills, boolean muted) {
        String line = MachineSoundManager.describe();
        int running = field(line, "running"), targets = field(line, "targets"), banks = field(line, "banks");
        int expected = muted ? 0 : mills;
        if (running != expected) failures.add(name + " running=" + running);
        if (targets < 0 || targets > MachineSoundManager.MAX_LOOPS || (expected == 0) != (targets == 0))
            failures.add(name + " targets=" + targets);
        if (line.contains("banks=") && banks != (expected + 15) / 16)
            failures.add(name + " banks=" + banks);
        LOG.info("[workshop_load] {} {}", name, line);
    }

    private static void sample(String name, int mills, boolean barrels, boolean muted) {
        CaptureDirector.server(1, sp -> refill(sp.serverLevel(), mills));
        CaptureDirector.client(barrels ? 65 : 50, () -> {
            verify(name + "/start", mills, muted);
            if (barrels) {
                int present = 0;
                var level = Minecraft.getInstance().level;
                for (int i = 0; i < 512; i++) {
                    if (level.getBlockEntity(at(i).above(2)) instanceof BarrelBlockEntity) present++;
                    if (level.getBlockEntity(at(i).above(4)) instanceof BarrelBlockEntity) present++;
                }
                if (present != 1024) failures.add(name + " barrels=" + present);
                LOG.info("[workshop_load] {} barrels={}", name, present);
            }
            WorkshopMetrics.begin(name);
        });
        CaptureDirector.client(139, () -> {
            WorkshopMetrics.end();
            verify(name + "/end", mills, muted);
            samples++;
        });
    }
}
