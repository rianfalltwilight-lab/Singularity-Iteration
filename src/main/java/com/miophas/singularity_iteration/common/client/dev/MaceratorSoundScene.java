package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.level.GameRules;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Developer-only integrated client check in CaptureDirector's fresh superflat world.
 * Run with -I tools/hud-capture.init.gradle runHudCapture -PsiCaptureScene=macerator_sound.
 * Requires an audio device. Channel presence verifies dispatch, not perceived loudness.
 */
final class MaceratorSoundScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/macerator-sound");
    private static final String PREFIX = "machine.macerator.";
    private static final List<String> failures = new ArrayList<>();
    private static double openWall;
    private static double starts;
    private static boolean startupChannel, shutdownChannel;
    private static int reports;
    private static volatile int produced = -1;

    private MaceratorSoundScene() {}

    static void run() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.2);
            options.getSoundSourceOptionInstance(SoundSource.BLOCKS).set(1.0);
            options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0);
            options.getSoundSourceOptionInstance(SoundSource.WEATHER).set(0.0);
            options.getSoundSourceOptionInstance(SoundSource.AMBIENT).set(0.0);
        });
        CaptureDirector.server(40, sp -> {
            sp.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            move(sp, 2);
            for (int x = 4; x <= 11; x++)
                sp.serverLevel().setBlock(at(x), mio_icif_blocks.POWDER_ELC.get().defaultBlockState(), 3);
            wall(sp.serverLevel(), false);
        });
        sample(60, "idle", 0, s -> check(s.channels.isEmpty(), "idle channel"));
        CaptureDirector.server(1, sp -> feed(sp.serverLevel(), 8, true));
        sample(20, "starting", 1, s -> {});
        sample(55, "single", 1, s -> {
            check(s.has("near"), "no near channel");
            check(startupChannel, "no startup channel");
        });
        CaptureDirector.server(1, sp -> {
            for (int x = 4; x <= 11; x++) if (x != 8) feed(sp.serverLevel(), x, true);
        });
        sample(95, "row", 8, s -> {
            check(s.has("group"), "no group channel");
            starts = s.value("starts");
        });
        traverse(2, 8);
        sample(50, "open", 8, s -> {
            check(s.has("group"), "open group missing");
            openWall = s.value("blocked");
        });
        CaptureDirector.server(1, sp -> wall(sp.serverLevel(), true));
        sample(60, "closed", 8, s -> check(s.value("blocked") > openWall, "wall had no effect"));
        traverse(8, 28);
        sample(75, "outside", 8, s -> {
            check(s.has("ambient") && s.value("ambient") > 0, "ambient missing at 28 blocks");
            check(!s.has("near"), "near leak at 28 blocks");
            check(starts == s.value("starts"), "movement retriggered startup");
        });
        // Remove the initially closest machine from the running set without removing its block.
        CaptureDirector.server(1, sp -> feed(sp.serverLevel(), 8, false));
        sample(70, "seven", 7, s -> check(s.has("ambient"), "anchor loss killed the group"));
        traverse(28, 8);
        CaptureDirector.server(1, sp -> wall(sp.serverLevel(), false));
        traverse(8, 2);
        sample(65, "return", 7, s -> {
            check(starts == s.value("starts"), "return retriggered startup");
            check(s.has("near") || s.has("group"), "no sound on return");
        });
        CaptureDirector.server(1, sp -> {
            int output = 0;
            for (int x = 4; x <= 11; x++) {
                var machine = machine(sp.serverLevel(), x);
                output += machine.getOutputItem().getCount();
                feed(sp.serverLevel(), x, false);
            }
            produced = output;
        });
        sample(55, "stopping", 0, s -> {});
        sample(100, "quiet", 0, s -> {
            check(shutdownChannel, "no shutdown channel");
            check(s.channels.isEmpty(), "lingering sound");
            check(produced > 0, "no actual recipe output");
        });
        // End the listening pass before the deliberately abrupt mute and compatibility checks.
        CaptureDirector.server(1, sp -> {
            for (int x = 4; x <= 11; x++) if (x != 8) feed(sp.serverLevel(), x, true);
        });
        sample(85, "restart", 7, s -> {
            check(s.has("group"), "restart");
            starts = s.value("starts");
        });
        CaptureDirector.client(1, () -> blockVolume(0));
        sample(25, "muted", 7, s -> check(s.channels.isEmpty(), "blocks muted but still active"));
        CaptureDirector.client(1, () -> blockVolume(1));
        sample(50, "restored", 7, s -> {
            check(s.has("near") || s.has("group"), "no sound on volume restore");
            check(starts == s.value("starts"), "volume restore retriggered startup");
        });
        CaptureDirector.server(1, sp -> {
            refill(sp.serverLevel());
            var earmuffs = BuiltInRegistries.ITEM.get(ResourceLocation.parse("mio_icif:armor/item_soundproof_earmuffs"));
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(earmuffs));
        });
        sample(30, "earmuffs", 0, s -> check(MachineSoundManager.muted() && s.channels.isEmpty(), "earmuffs"));
        CaptureDirector.server(1, sp -> sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
        sample(40, "uncovered", 7, s -> check(s.has("group") && !s.has("startup"), "earmuff recovery"));
        CaptureDirector.client(1, () -> FcsClientConfig.DYNAMIC_MACERATOR.set(false));
        sample(40, "legacy", 0, s -> check(s.channels.isEmpty() && s.diagnostics.contains("machine.loop.macerator"), "original loop"));
        CaptureDirector.client(1, () -> FcsClientConfig.DYNAMIC_MACERATOR.set(true));
        sample(40, "dynamic", 7, s -> check(s.has("group") && !s.has("startup"), "dynamic recovery"));
        CaptureDirector.server(1, sp -> mixedLine(sp.serverLevel()));
        sample(80, "mixed", 7, s -> {
            check(s.has("group") && s.diagnostics.contains("machine.loop.macerator"), "advanced and ordinary coexist");
            check(s.value("targets") == MachineSoundManager.MAX_LOOPS, "six shared loop slots");
        });
        CaptureDirector.client(3, () -> {
            check(reports == 19, "incomplete samples: " + reports);
            LOG.info("[macerator_sound] RESULT {} output={} failures={}", failures.isEmpty() ? "PASS" : "FAIL", produced, failures);
            Minecraft.getInstance().stop();
        });
    }

    @SuppressWarnings("deprecation")
    private static void mixedLine(ServerLevel level) {
        for (int x : new int[]{6, 10}) {
            BlockPos at = new BlockPos(x, -60, 10);
            level.setBlock(at, mio_icif_blocks.POWDER_ADVANCED_ELC.get().defaultBlockState(), 3);
            var advanced = (AdvancedMaceratorBlockEntity) level.getBlockEntity(at);
            var storage = advanced.getEnergyStorageInternal();
            storage.setStored(storage.getCapacity());
            ((IItemHandlerModifiable) advanced.getItemHandler()).setStackInSlot(0, new ItemStack(Items.IRON_ORE, 32));
            var generator = at.south(2);
            level.setBlock(generator, mio_icif_blocks.THERMAL_GENERATOR.get().defaultBlockState(), 3);
            ((Container) level.getBlockEntity(generator)).setItem(0, new ItemStack(Items.COAL_BLOCK, 64));
        }
    }

    private static void traverse(int from, int to) {
        int steps = Math.abs(to - from) * 2;
        for (int i = 1; i <= steps; i++) {
            double d = from + (to - from) * (double)i / steps;
            CaptureDirector.server(2, sp -> move(sp, d));
        }
        CaptureDirector.server(1, sp -> refill(sp.serverLevel()));
    }

    private static void move(ServerPlayer sp, double distance) {
        sp.teleportTo(sp.serverLevel(), 8.5, -60, 8.5 - distance, 0, 5);
    }

    private static BlockPos at(int x) { return new BlockPos(x, -60, 8); }

    private static MaceratorBlockEntity machine(ServerLevel level, int x) {
        return (MaceratorBlockEntity) level.getBlockEntity(at(x));
    }

    @SuppressWarnings("deprecation")
    private static void refill(ServerLevel level) {
        for (int x = 4; x <= 11; x++) {
            var storage = machine(level, x).getEnergyStorageInternal();
            storage.setStored(storage.getCapacity());
        }
    }

    private static void feed(ServerLevel level, int x, boolean on) {
        var inventory = (IItemHandlerModifiable) machine(level, x).getItemHandler();
        inventory.setStackInSlot(MaceratorBlockEntity.INPUT_SLOT, on ? new ItemStack(Items.IRON_ORE, 32) : ItemStack.EMPTY);
        if (on) refill(level);
    }

    private static void wall(ServerLevel level, boolean closed) {
        for (int x = 2; x <= 14; x++) for (int y = -60; y < -56; y++) {
            boolean opening = x >= 6 && x <= 10 && y < -57;
            level.setBlock(new BlockPos(x, y, 4), (opening && !closed ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
        }
    }

    private static void blockVolume(double value) {
        Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.BLOCKS).set(value);
    }

    private static void check(boolean condition, String error) {
        if (!condition) failures.add(error);
    }

    private static Map<String, Integer> channels() {
        Map<String, Integer> result = new HashMap<>();
        var engine = Minecraft.getInstance().getSoundManager().soundEngine;
        for (var sound : engine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (!id.getNamespace().equals("mio_icif") || (!id.getPath().startsWith(PREFIX) && !CycloneScene.horizon(id.getPath()))) continue;
            result.merge(CycloneScene.layer(sound), 1, Integer::sum);
        }
        return result;
    }

    private record Snapshot(Map<String, Integer> channels, String diagnostics) {
        boolean has(String layer) { return channels.containsKey(layer); }

        double value(String key) {
            for (String word : diagnostics.split(" ")) {
                if (word.startsWith(key + "=")) return Double.parseDouble(word.substring(key.length() + 1));
            }
            throw new IllegalStateException("Missing " + key + " in " + diagnostics);
        }
    }

    private static void sample(int ticks, String phase, int expected, Consumer<Snapshot> verify) {
        CaptureDirector.until(ticks, () -> {
            var now = channels();
            if (phase.equals("starting")) startupChannel |= now.containsKey("startup");
            if (phase.equals("stopping")) shutdownChannel |= now.containsKey("shutdown");
            return false;
        });
        CaptureDirector.client(0, () -> {
            var s = new Snapshot(channels(), MachineSoundManager.describe());
            LOG.info("[macerator_sound] phase={} channels={} {}", phase, s.channels, s.diagnostics);
            check(s.value("running") == expected, phase + " running");
            check(s.value("targets") <= MachineSoundManager.MAX_LOOPS, phase + " loop budget");
            verify.accept(s);
            reports++;
        });
    }
}
