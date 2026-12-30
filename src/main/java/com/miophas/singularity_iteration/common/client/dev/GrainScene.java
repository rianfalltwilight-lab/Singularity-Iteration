// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.CycloneScene.*;

import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Continuous hot swaps with actual recipes. Never set speed, work or sound state. */
final class GrainScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/grain");
    private static final String[] names = {"coal","iron","copper","crystal","dense","generic","iron"};
    private static final int[] families = {1,2,3,4,5,0,2};
    private static final List<String> failures = new ArrayList<>();
    private static final BlockPos POS = new BlockPos(0, -60, -4);
    private record Probe(int tick, int slot, double speed, boolean work, int output, int updates, int trips) {}
    private static volatile Probe probe;
    private static Object handle;
    private static int samples, gaps, checks;
    private static long start;

    static void run() {
        prepare();
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            sp.teleportTo(level, .5, -60, .5, 180, 0);
            var machine = place(level, POS);
            var inventory = (IItemHandlerModifiable) machine.getItemHandler();
            var items = List.of(Items.COAL_ORE, Items.IRON_ORE, Items.COPPER_ORE, Items.QUARTZ_BLOCK,
                Items.DIAMOND_ORE, Items.STONE, Items.IRON_ORE);
            machine.setHoldSpeed(true);
            int[] clock = {-60};
            start = System.nanoTime();
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
                if (e.getServer() != level.getServer() || clock[0] > 1100) return;
                int t = clock[0]++;
                int i = Math.max(0, (t - 200) / 120);
                if (t == 0 || t >= 320 && (t - 200) % 120 == 0) {
                    inventory.setStackInSlot(AdvancedMaceratorBlockEntity.OUTPUT_SLOT, ItemStack.EMPTY);
                    inventory.setStackInSlot(AdvancedMaceratorBlockEntity.INPUT_SLOT,
                        i < items.size() ? new ItemStack(items.get(i), 32) : ItemStack.EMPTY);
                    LOG.info("[grain] begin={} tick={} ms={}", i, t, (System.nanoTime()-start)/1000000);
                }
                if (t >= 0 && t % 10 == 0) power(machine, true);
                probe = new Probe(t, i, machine.getRotorSpeed(), machine.isWorking(), machine.getOutputItem().getCount(),
                    machine.acousticSyncCount(), machine.acousticTripCount());
            });
        });
        CaptureDirector.until(1500, GrainScene::watch);
        CaptureDirector.client(2, () -> {
            boolean pass = samples == 8 && checks > 750 && gaps == 0 && failures.isEmpty();
            LOG.info("[grain] RESULT {} samples={} checks={} gaps={} final={} failures={}",
                pass ? "PASS" : "FAIL", samples, checks, gaps, probe, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static boolean watch() {
        Probe p = probe;
        if (p == null || p.tick < 200) return false;
        var mc = Minecraft.getInstance();
        var channels = mc.getSoundManager().soundEngine.instanceToChannel;
        Object rotor = null;
        var layers = new ArrayList<String>();
        for (var sound : channels.keySet()) {
            if (layer(sound).equals("rotor")) rotor = channels.get(sound);
            if (layer(sound).equals("grind") && sound.getVolume() > .005f)
                layers.add(sound.getLocation().getPath());
        }
        if (handle == null) handle = rotor;
        if (rotor == null || handle != rotor || menuOpen()) gaps++;
        checks++;
        if (samples == p.slot && p.tick >= (samples == 7 ? 1090 : 300 + samples * 120)) {
            var client = (AdvancedMaceratorBlockEntity)mc.level.getBlockEntity(POS);
            int code = client.acousticMaterial();
            LOG.info("[grain] sample={} server={} code={} layers={}", samples, p, code, layers);
            if (p.trips != 0 || p.speed != 1 || p.updates > 12) failures.add("state " + samples);
            if (samples == 7) {
                if (code != 0 || p.work || !layers.isEmpty()) failures.add("hold");
            } else {
                String name = "machine.macerator.grind" + (families[samples] == 0 ? "" : "_" + names[samples]);
                if (!p.work || p.output == 0 || (code & 7) != families[samples] || !layers.equals(List.of(name)))
                    failures.add(names[samples]);
            }
            samples++;
        }
        return p.tick >= 1100;
    }
}
