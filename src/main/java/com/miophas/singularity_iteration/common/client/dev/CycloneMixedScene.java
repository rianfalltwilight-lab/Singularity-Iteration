// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Half-speed hold, material and distance changes, legacy fallback, then four banks of 16 cyclones. */
final class CycloneMixedScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/cyclone-mixed");
    private static final BlockPos ORDINARY = CycloneScene.AT.west(4);
    private static final int[] SAMPLES = {150, 300, 370, 433, 492, 580, 635, 880};
    private static final String[] PHASES = {"half_hold", "full", "pair", "wall", "far", "legacy", "returned", "load"};
    private static final List<String> failures = new ArrayList<>();
    private record Probe(int tick, double speed, int work, boolean held, int advancedOutput, int normalOutput, long syncs) {}
    private static volatile Probe probe;
    private static boolean menu, disabled, restored;
    private static int index;

    private CycloneMixedScene() {}

    static void run() {
        CycloneScene.prepare();
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            move(sp, 5);
            var mills = new ArrayList<AdvancedMaceratorBlockEntity>();
            mills.add(CycloneScene.place(level, CycloneScene.AT));
            int[] clock = {-55};
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
                if (e.getServer() == level.getServer() && clock[0] <= 885)
                    step(sp, mills, clock[0]++);
            });
        });
        CaptureDirector.until(1250, CycloneMixedScene::watch);
        CaptureDirector.client(2, () -> {
            FcsClientConfig.DYNAMIC_MACERATOR.set(true);
            check(index == SAMPLES.length, "incomplete route");
            check(!menu, "menu opened");
            LOG.info("[cyclone_mixed] RESULT {} phases={} menu={} final={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", index, menu, probe, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static void move(ServerPlayer sp, int distance) {
        sp.teleportTo(sp.serverLevel(), .5, -60, distance - 4.5, 180, 0);
    }

    private static void wall(ServerLevel level, boolean closed) {
        for (int x = -8; x <= 8; x++) for (int y = -60; y < -55; y++)
            level.setBlock(new BlockPos(x, y, -3), (closed ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
    }

    @SuppressWarnings("deprecation")
    private static void step(ServerPlayer sp, List<AdvancedMaceratorBlockEntity> mills, int t) {
        ServerLevel level = sp.serverLevel();
        var first = mills.get(0);
        if (t == 0) {
            first.setHoldSpeed(true);
            CycloneScene.feed(first, true);
        }
        if (t == 100) CycloneScene.feed(first, false);
        if (t == 170) CycloneScene.feed(first, true);
        if (t == 310) {
            level.setBlock(ORDINARY, mio_icif_blocks.POWDER_ELC.get().defaultBlockState(), 3);
            var machine = (MaceratorBlockEntity) level.getBlockEntity(ORDINARY);
            ((IItemHandlerModifiable) machine.getItemHandler()).setStackInSlot(MaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.IRON_ORE, 32));
        }
        if (t == 375) wall(level, true);
        if (t == 440) move(sp, 25);
        if (t == 500) {
            wall(level, false);
            move(sp, 5);
        }
        if (t == 650) {
            for (int bank = 0; bank < 4; bank++) for (int i = 0; i < 16; i++) {
                BlockPos pos = switch (bank) {
                    case 0 -> CycloneScene.AT.offset(i % 4, 0, -i / 4);
                    case 1 -> new BlockPos(-12 - i / 4, -60, i % 4);
                    case 2 -> new BlockPos(12 + i / 4, -60, i % 4);
                    default -> new BlockPos(i % 4, -60, 12 + i / 4);
                };
                if (pos.equals(CycloneScene.AT)) continue;
                var machine = CycloneScene.place(level, pos);
                CycloneScene.feed(machine, true);
                mills.add(machine);
            }
        }
        int normalOutput = 0;
        if (t >= 310) {
            var normal = (MaceratorBlockEntity) level.getBlockEntity(ORDINARY);
            var storage = normal.getEnergyStorageInternal();
            if (t % 10 == 0) storage.setStored(storage.getCapacity());
            normalOutput = normal.getOutputItem().getCount();
        }
        int working = 0, output = 0;
        long syncs = 0;
        for (var machine : mills) {
            if (t >= 0 && t % 10 == 0) CycloneScene.power(machine, true);
            if (machine.isWorking()) working++;
            output += machine.getOutputItem().getCount();
            syncs += machine.acousticSyncCount();
        }
        probe = new Probe(t, first.getRotorSpeed(), working, first.isHolding(), output, normalOutput, syncs);
    }

    private static void check(boolean ok, String reason) {
        if (!ok) failures.add(reason);
    }

    private static boolean watch() {
        var now = probe;
        if (now == null) return false;
        menu |= CycloneScene.menuOpen();
        if (!disabled && now.tick >= 535) {
            FcsClientConfig.DYNAMIC_MACERATOR.set(false);
            disabled = true;
        }
        if (!restored && now.tick >= 590) {
            FcsClientConfig.DYNAMIC_MACERATOR.set(true);
            restored = true;
        }
        if (index < SAMPLES.length && now.tick >= SAMPLES[index]) {
            var phase = PHASES[index++];
            var layers = new ArrayList<String>();
            for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
                var layer = CycloneScene.layer(sound);
                if (!layer.isEmpty() && sound.isLooping() && sound.getVolume() > .005f) layers.add(layer);
            }
            String diag = MachineSoundManager.describe();
            LOG.info("[cyclone_mixed] phase={} server={} loops={} {}", phase, now, layers, diag);
            int expected = phase.equals("load") ? 64 : 1;
            boolean hold = phase.equals("half_hold"), legacy = phase.equals("legacy");
            check(value(diag, "targets") > 0 && value(diag, "targets") <= MachineSoundManager.MAX_LOOPS, phase + " target budget");
            check(now.work == (hold ? 0 : expected) && now.held == hold, phase + " server");
            if (!legacy) {
                check(value(diag, "cyActive") == expected && value(diag, "cyWork") == now.work, phase + " counts");
                check(value(diag, "cyHold") == (hold ? 1 : 0), phase + " hold status");
                check(Math.abs(value(diag, "cySpeed") - (hold ? .5 : 1)) < .06, phase + " speed");
            }
            switch (phase) {
                case "half_hold" -> check(layers.contains("rotor") && !layers.contains("grind")
                    && Math.abs(now.speed - .5) < .02, "half-speed hold");
                case "full" -> check(layers.contains("rotor") && layers.contains("grind"), "full recovery");
                case "pair", "returned" -> check(layers.contains("rotor") && layers.contains("grind")
                    && (layers.contains("near") || layers.contains("group")), phase + " coexistence");
                case "wall" -> check(value(diag, "depth") == 1 && value(diag, "blocked") > .5, "wall");
                case "far" -> check(layers.contains("ambient") && !layers.contains("rotor") && !layers.contains("grind"), "far bed");
                case "legacy" -> check(layers.size() == 2 && layers.stream().allMatch("machine.loop.macerator"::equals), "legacy pair");
                case "load" -> {
                    check(now.advancedOutput > 0 && now.normalOutput > 0, "recipe output");
                    check(layers.contains("rotor") && layers.size() <= MachineSoundManager.MAX_LOOPS, "bulk loops");
                }
                default -> { }
            }
        }
        return now.tick >= 885;
    }
}
