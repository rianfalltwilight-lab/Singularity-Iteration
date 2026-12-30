// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.CycloneScene.*;

import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Same machine after a real coast to rest, then two physical banks on iron. */
final class CharacterScene {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/character");
    private static final int[] ticks = {280, 600, 840, 1180, 1540, 1690};
    private static final List<String> failures = new ArrayList<>();
    private record Probe(int tick, int active, int work, int hold, int product, int trips, double left, double right) {}
    private static volatile Probe probe;
    private static int samples, checks, gaps;
    private static Object handle;
    private static String first, second;
    private static float initial;
    private static long start;
    private static BlockPos at(int i) { return new BlockPos(i % 2 == 0 ? -4 : 4, -60, -3 - 2*(i/2)); }

    static void run() {
        prepare();
        CaptureDirector.server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, sp.getServer());
            sp.teleportTo(level, .5, -60, .5, 180, 0);
            var row = new AdvancedMaceratorBlockEntity[10];
            for (int i = 0; i < row.length; i++) row[i] = place(level, at(i));
            int[] clock = {-60}, product = {0};
            start = System.nanoTime();
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
                if (e.getServer() != level.getServer() || clock[0] > 1720) return;
                int t = clock[0]++;
                switch (t) {
                    case 0, 900 -> feed(row[0], true);
                    case 320 -> { feed(row[0], false); feed(row[1], true); }
                    case 880 -> { level.removeBlock(at(1), false); row[1] = null; }
                    case 1220 -> { row[1] = place(level, at(1)); feed(row[1], true); }
                    case 1250 -> { for (int i = 2; i < row.length; i++) feed(row[i], true); }
                    case 1600 -> { for (var machine : row) { machine.setHoldSpeed(true); feed(machine, false); } }
                    default -> { }
                }
                if (t == 0 || t == 320 || t == 720 || t == 880 || t == 900 || t == 1220 || t == 1250 || t == 1450 || t == 1600)
                    LOG.info("[character] tick={} ms={}", t, (System.nanoTime()-start)/1000000);
                int active = 0, work = 0, hold = 0, trips = 0;
                for (var machine : row) if (machine != null) {
                    if (t % 10 == 0) power(machine, true);
                    product[0] += machine.getItemHandler().extractItem(machine.outputSlot(), 64, false).getCount();
                    if (machine.getRotorSpeed() > 0) active++;
                    if (machine.isWorking()) work++;
                    if (machine.isHolding()) hold++;
                    trips += machine.acousticTripCount();
                }
                probe = new Probe(t, active, work, hold, product[0], trips, row[0].getRotorSpeed(),
                    row[1] == null ? 0 : row[1].getRotorSpeed());
            });
        });
        CaptureDirector.until(2200, CharacterScene::watch);
        CaptureDirector.client(2, () -> {
            boolean pass = samples == ticks.length && checks > 600 && gaps == 0 && failures.isEmpty();
            LOG.info("[character] RESULT {} samples={} checks={} gaps={} final={} failures={}",
                pass ? "PASS" : "FAIL", samples, checks, gaps, probe, failures);
            Minecraft.getInstance().stop();
        });
    }

    private static boolean watch() {
        Probe p = probe;
        if (p == null || p.tick < 0) return false;
        var channels = Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel;
        Object left = null;
        String a = "", b = "";
        int rotors = 0, grind = 0;
        float pitch = 0, right = 0;
        for (var sound : channels.keySet()) {
            if (sound.getVolume() < .005f) continue;
            if (layer(sound).equals("rotor")) {
                rotors++;
                if (sound.getX() < .5) {
                    left = channels.get(sound);
                    a = sound.getLocation().getPath();
                    pitch = sound.getPitch();
                } else {
                    b = sound.getLocation().getPath();
                    right = sound.getPitch();
                }
            }
            if (layer(sound).equals("grind")) grind++;
        }
        if (p.tick >= 1030) {
            if (handle == null) handle = left;
            if (left == null || left != handle || menuOpen()) gaps++;
            checks++;
        }
        if (samples < ticks.length && p.tick >= ticks[samples]) {
            LOG.info("[character] sample={} server={} A={} B={} pitch={} right={} rotors={} grind={}", samples, p, a, b, pitch, right, rotors, grind);
            if (p.trips != 0 || p.product == 0 || menuOpen()) failures.add("state " + samples);
            if (samples == 0) { first = a; initial = pitch; }
            if (samples == 2) second = b;
            if (samples == 0 || samples == 2 || samples == 3) {
                if (p.work != 1 || p.active != 1 || rotors != 1 || grind != 1) failures.add("solo " + samples);
            }
            if (samples == 1 && (p.left >= .4 || p.right != 1 || rotors != 2 || grind != 1)) failures.add("coast");
            if (samples == 2 && (p.left != 0 || !b.startsWith("machine.macerator.rotor_") || b.equals(first))) failures.add("contrast");
            if (samples == 3 && (!a.equals(first) || Math.abs(pitch - initial) > .02 || p.left != 1)) failures.add("restart");
            if (samples >= 4 && (p.active != 10 || rotors != 2 || !a.equals(first) || !b.equals(second)
                || (samples == 4 ? p.work != 10 || grind != 2 : p.hold != 10 || grind != 0))) failures.add("bank " + samples);
            samples++;
        }
        return p.tick >= 1720;
    }
}
