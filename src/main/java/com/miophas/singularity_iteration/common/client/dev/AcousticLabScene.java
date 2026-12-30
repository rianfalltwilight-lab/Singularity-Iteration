// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Integrated client fixture: isolated one-block panels, then complete rooms with no panel. */
final class AcousticLabScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/acoustic-lab");
    private static final int Y = -60;
    private record Shell(int x, int back, int front, int height) {}
    private static final Shell SHOP = new Shell(4, -12, 4, 5), HALL = new Shell(9, -13, 9, 10);
    private static final List<String> failures = new ArrayList<>();
    private static final boolean DRY = Boolean.getBoolean("si.acoustics.noEfx");
    private static long start;
    private static int phases, starts;
    private static double openRoom, openHf, ironDecay;
    private static volatile int output, producers;

    private AcousticLabScene() {}

    static void prepare() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            for (var category : SoundSource.values())
                options.getSoundSourceOptionInstance(category).set(category == SoundSource.MASTER ? .2
                    : category == SoundSource.BLOCKS ? 1.0 : 0.0);
            start = System.nanoTime();
        });
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            move(sp, 8);
            for (int i = 0; i < 4; i++) {
                level.setBlock(at(i), mio_icif_blocks.POWDER_ELC.get().defaultBlockState(), 3);
                var items = (IItemHandlerModifiable) mill(level, i).getItemHandler();
                items.setStackInSlot(MaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.IRON_ORE, 32));
            }
        });
    }

    static void run() {
        prepare();
        sample("idle", 65, false, null);
        CaptureDirector.server(1, sp -> supply(sp.serverLevel(), true));
        sample("open", 160, true, null);
        panel("wood", () -> Blocks.OAK_PLANKS);
        panel("stone", () -> Blocks.STONE);
        panel("glass", () -> Blocks.GLASS);
        panel("alloy_glass", mio_icif_blocks.BLOCK_ALLOY_GLASS::get);
        panel("reinforced", mio_icif_blocks.CONSTRUCTION_WALL::get);
        panel("foam_wall", mio_icif_blocks.CONSTRUCTION_FOAM_WALL::get);

        CaptureDirector.server(1, sp -> front(sp.serverLevel(), Blocks.AIR));
        room("shop_wood", SHOP, Blocks.OAK_PLANKS);
        room("shop_stone", SHOP, Blocks.STONE);
        CaptureDirector.server(1, sp -> shell(sp.serverLevel(), SHOP, Blocks.AIR));
        room("hall_iron", HALL, Blocks.IRON_BLOCK);
        CaptureDirector.server(1, sp -> supply(sp.serverLevel(), false));
        sample("hall_stop", 165, false, null);
        CaptureDirector.server(1, sp -> supply(sp.serverLevel(), true));
        sample("hall_restart", 180, true, null);
        room("hall_wool", HALL, Blocks.WHITE_WOOL);

        CaptureDirector.server(1, sp -> {
            shell(sp.serverLevel(), HALL, Blocks.AIR);
            supply(sp.serverLevel(), true);
        });
        for (int i = 1; i <= 34; i++) {
            double d = 8 + .5 * i;
            CaptureDirector.server(2, sp -> move(sp, d));
        }
        sample("outside", 160, true, null);
        CaptureDirector.server(1, sp -> {
            for (int i = 0; i < 4; i++) {
                int n = mill(sp.serverLevel(), i).getOutputItem().getCount();
                if (n > 0) producers++;
                output += n;
            }
            supply(sp.serverLevel(), false);
        });
        sample("quiet", 145, false, null);
        CaptureDirector.client(3, () -> {
            check(phases == 16, "missing phases");
            check(producers == 4 && output > 0, "missing recipe output");
            LOG.info("[acoustic_lab] RESULT {} ms={} phases={} producers={} output={} failures={}",
                failures.isEmpty() ? "PASS" : "FAIL", elapsed(), phases, producers, output, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static BlockPos at(int i) { return new BlockPos(i % 2, Y, -8 - i / 2); }
    static MaceratorBlockEntity mill(ServerLevel level, int i) {
        return (MaceratorBlockEntity) level.getBlockEntity(at(i));
    }

    private static void move(ServerPlayer sp, double distance) {
        sp.teleportTo(sp.serverLevel(), .5, Y, distance - 7.5, 180, 0);
    }

    @SuppressWarnings("deprecation")
    static void supply(ServerLevel level, boolean on) {
        for (int i = 0; i < 4; i++) {
            var storage = mill(level, i).getEnergyStorageInternal();
            storage.setStored(on ? storage.getCapacity() : 0);
        }
    }

    static void front(ServerLevel level, Block block) {
        for (int x = -9; x <= 9; x++) for (int h = 0; h < 6; h++)
            level.setBlock(new BlockPos(x, Y + h, -4), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void panel(String name, Supplier<Block> block) {
        CaptureDirector.server(1, sp -> {
            front(sp.serverLevel(), block.get());
            supply(sp.serverLevel(), true);
        });
        sample(name, 115, true, name);
    }

    private static void shell(ServerLevel level, Shell shape, Block block) {
        // Removing a shell restores solid support under the player and all machines in the same update.
        for (int x = -shape.x; x <= shape.x; x++) for (int z = shape.back; z <= shape.front; z++) {
            for (int h = -1; h <= shape.height; h++) {
                if (h == -1 || h == shape.height || Math.abs(x) == shape.x || z == shape.back || z == shape.front) {
                    Block surface = h == -1 && block == Blocks.AIR ? Blocks.GRASS_BLOCK : block;
                    level.setBlock(new BlockPos(x, Y + h, z), surface.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void room(String name, Shell shape, Block block) {
        CaptureDirector.server(1, sp -> {
            shell(sp.serverLevel(), shape, block);
            supply(sp.serverLevel(), true);
        });
        sample(name, 160, true, null);
    }

    static long elapsed() { return (System.nanoTime() - start) / 1_000_000; }

    private static void check(boolean ok, String reason) {
        if (!ok) failures.add(reason);
    }

    static String field(String diag, String key) {
        for (String token : diag.split(" "))
            if (token.startsWith(key + "=")) return token.substring(key.length() + 1);
        return "-1";
    }

    static double value(String diag, String key) { return Double.parseDouble(field(diag, key)); }

    private static void sample(String phase, int wait, boolean running, String panel) {
        CaptureDirector.client(0, () -> LOG.info("[acoustic_lab] begin={} ms={}", phase, elapsed()));
        CaptureDirector.client(wait, () -> {
            String diag = MachineSoundManager.describe();
            List<String> voices = new ArrayList<>();
            boolean loop = false, ambient = false;
            for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
                var id = sound.getLocation();
                if (!id.getNamespace().equals("mio_icif") || (!id.getPath().startsWith("machine.macerator.") && !CycloneScene.horizon(id.getPath()))) continue;
                String layer = CycloneScene.layer(sound);
                voices.add(String.format(Locale.ROOT, "%s:%.3f", layer, sound.getVolume()));
                if (sound.isLooping() && sound.getVolume() > .005f) {
                    loop = true;
                    if (layer.equals("ambient")) ambient = true;
                }
            }
            LOG.info("[acoustic_lab] phase={} ms={} voices={} {}", phase, elapsed(), voices, diag);
            phases++;
            check(value(diag, "running") == (running ? 4 : 0), phase + " machines");
            check(value(diag, "targets") >= 0 && value(diag, "targets") <= MachineSoundManager.MAX_LOOPS, phase + " budget");
            check(running ? loop : voices.isEmpty(), phase + " channels");
            if (!running) return;
            if (!DRY) check(field(diag, "efx").equals("on"), phase + " EFX");
            if (phase.equals("open")) {
                starts = (int)value(diag, "starts");
                openRoom = value(diag, "room");
                openHf = value(diag, "hf");
                check(starts > 0 && openRoom >= 0 && openHf > 0, phase + " reference");
            }
            if (phase.equals("hall_restart")) {
                check(value(diag, "starts") > starts, "missing restart");
                starts = (int)value(diag, "starts");
            }
            check(value(diag, "starts") == starts, phase + " false startup");
            check(field(diag, "material").equals(panel == null ? "open" : panel), phase + " material");
            check(value(diag, "depth") == (panel == null ? 0 : 1), phase + " wall depth");
            if (panel != null) {
                double hf = value(diag, "hf");
                check(hf >= 0 && hf < openHf && value(diag, "portal") == 0, phase + " filtering");
            }
            if (phase.startsWith("shop_") || phase.startsWith("hall_")) {
                double room = value(diag, "room"), decay = value(diag, "rt");
                check(room > openRoom && decay > 0, phase + " enclosure");
                if (phase.equals("hall_iron")) ironDecay = decay;
                if (phase.equals("hall_wool")) check(decay < ironDecay, "wool should reduce decay");
            }
            if (phase.equals("outside")) check(ambient && voices.size() == 1, "outside bed");
        });
    }
}
