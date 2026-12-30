// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.processing.ProcessStatus.*;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One mill, four interruptions. Never edit its progress, status, rotor, output stack or sound state. */
final class DiagnosisScene extends ProductionScene<DiagnosisScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/diagnosis_lab");
    private final Set<SoundInstance> cues = Collections.newSetFromMap(new IdentityHashMap<>());
    private AdvancedMaceratorBlockEntity mill;
    private ServerPlayer player;
    private int collected, suppliedRods, holdTicks, powerCues, chuteCues, peak, peakCues;
    private int outage = -1, held = -1, blocked = -1, empty = -1, distant = -1, complete = -1;
    private long delivered;
    private boolean invalid;
    private volatile int clock;

    record Probe(int tick, double speed, boolean working, boolean holding, int input, int output,
                 int powder, int reason, int trips, long energy, long spent, int holdTicks) {}

    private DiagnosisScene() { super("diagnosis_lab"); }

    static void run() {
        var scene = new DiagnosisScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> scene.observe());
        scene.record(2660, 260, 410, 485, 700, 925, 995, 1110, 1260, 1330, 1440, 1590,
            1680, 1820, 1970, 2080, 2150, 2310, 2630);
    }

    @Override void place(ServerLevel level) {
        player = level.players().getFirst();
        mill = CycloneScene.place(level, CycloneScene.AT);
        mill.setHoldSpeed(false);
        for (int x = -10; x <= 10; x++) for (int y = -60; y <= -55; y++)
            if (Math.abs(x) > 1 || y >= -57) level.setBlock(new BlockPos(x, y, 8), Blocks.STONE.defaultBlockState(), 3);
    }

    private void gate(boolean open) {
        for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
            player.serverLevel().setBlock(new BlockPos(x, y, 8), (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
    }

    private void feed(int n) {
        if (!mill.getInputItem().isEmpty()) { invalid = true; return; }
        input(mill, AdvancedMaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.BLAZE_ROD, n));
        suppliedRods += n;
    }

    private void collect() {
        var output = mill.getItemHandler().extractItem(AdvancedMaceratorBlockEntity.OUTPUT_SLOT, 64, false);
        if (!output.is(Items.BLAZE_POWDER)) invalid = true;
        collected += output.getCount();
    }

    @Override Probe step(int t) {
        clock = t;
        switch (t) {
            case 0 -> { begin("start", t); feed(14); }
            case 240 -> begin("buffer", t);
            case 500 -> { begin("restore", t); collect(); mill.setHoldSpeed(true); }
            case 1020 -> { begin("refeed", t); mill.setHoldSpeed(false); feed(7); }
            case 1360 -> { begin("clear", t); collect(); }
            case 1600 -> begin("exit", t);
            case 1660 -> gate(false);
            case 1700 -> { begin("outside", t); feed(5); }
            case 1980 -> { begin("return", t); gate(true); }
            case 2110 -> begin("recover", t);
        }
        if (t >= 1600 && t <= 1700 && t % 2 == 0) move((t - 1600) * .20);
        if (t >= 1980 && t <= 2080 && t % 2 == 0) move((2080 - t) * .20);
        if (mill.isHolding()) holdTicks++;
        int reason = mill.processStatus();
        if (t > 240 && outage < 0 && reason == NO_POWER) { outage = t; begin("outage", t); }
        if (t > 500 && held < 0 && mill.isHolding()) { held = t; begin("hold", t); }
        if (t > 1020 && blocked < 0 && reason == OUTPUT_FULL) { blocked = t; begin("jam", t); }
        if (t > 1360 && empty < 0 && reason == NO_INPUT) { empty = t; begin("empty", t); }
        if (t > 1700 && distant < 0 && reason == NO_POWER) { distant = t; begin("distant", t); }
        if (t > 2110 && complete < 0 && reason == NO_INPUT) { complete = t; begin("complete", t); }
        if (t == 2620) begin("rest", t);
        // Feeder limits only. The first charge is six operations. The rest uses the normal MV input.
        if (t >= 0 && t < 240) delivered += supply(mill, 12);
        if (t >= 500 && t < 1600 || t >= 2110) delivered += supply(mill, 128);
        int input = mill.getInputItem().getCount();
        var stack = mill.getOutputItem();
        int output = stack.getCount();
        int powder = output + collected;
        if (mill.isRemoved() || !stack.isEmpty() && !stack.is(Items.BLAZE_POWDER)
                || (suppliedRods - input) * 5 != powder) invalid = true;
        long energy = mill.getEnergyStorage().getAmount();
        if (t % 5 == 0)
            LOG.info("[diagnosis_lab] trace tick={} speed={} work={} hold={} input={} output={} total={} eu={} reason={} trips={}",
                t, mill.getRotorSpeed(), mill.isWorking() ? 1 : 0, mill.isHolding() ? 1 : 0,
                input, output, powder, energy, reason, mill.acousticTripCount());
        return new Probe(t, mill.getRotorSpeed(), mill.isWorking(), mill.isHolding(), input, output, powder,
            reason, mill.acousticTripCount(), energy, delivered - energy, holdTicks);
    }

    private void move(double z) {
        player.teleportTo(player.serverLevel(), .5, -60, z + .5, 180, 0);
    }

    private void observe() {
        int loops = 0, active = 0;
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            String layer = CycloneScene.layer(s);
            if (layer.isEmpty() || s.getVolume() <= .005f) continue;
            if (s.isLooping()) { loops++; continue; }
            if (!layer.equals("chute") && !layer.equals("contactor")) continue;
            active++;
            if (cues.add(s)) {
                if (layer.equals("chute")) chuteCues++;
                else powerCues++;
                LOG.info("[diagnosis_lab] sound={} tick={} level={}", layer, clock, s.getVolume());
            }
        }
        peak = Math.max(peak, loops);
        peakCues = Math.max(peakCues, active);
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        boolean rotor = false, grind = false, bed = false;
        float pitch = 0;
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!s.isLooping() || s.getVolume() <= .005f) continue;
            switch (CycloneScene.layer(s)) {
                case "rotor" -> { rotor = true; pitch = s.getPitch(); }
                case "grind" -> grind = true;
                case "ambient" -> bed = true;
            }
        }
        LOG.info("[diagnosis_lab] check={} rotor={} grind={} bed={} pitch={} power={} chute={} peak={} peakCues={}",
            phase, rotor, grind, bed, pitch, powerCues, chuteCues, peak, peakCues);
        check(peak <= MachineSoundManager.MAX_LOOPS && peakCues <= 2, phase + " budget");
        if (p.tick == 260 || p.tick == 700 || p.tick == 1110 || p.tick == 1440 || p.tick == 2150)
            check(p.working && rotor && grind, phase + " missing work");
        if (p.tick == 410 || p.tick == 485)
            check(p.reason == NO_POWER && p.energy < 12 && p.input == 8 && p.powder == 30
                && rotor && !grind && powerCues == 1 && chuteCues == 0, "power edge");
        if (p.tick == 925 || p.tick == 995)
            check(p.holding && p.speed == 1 && p.output == 40 && !grind && rotor && p.trips == 1, "holding");
        if (p.tick == 1260 || p.tick == 1330)
            check(p.reason == OUTPUT_FULL && p.input == 3 && p.output == 60 && p.energy > 12
                && rotor && !grind && powerCues == 1 && chuteCues == 1, "blocked output");
        if (p.tick == 1590)
            check(p.reason == NO_INPUT && !p.holding && p.speed < .9 && !grind && rotor && p.trips == 2, "empty");
        if (p.tick == 1820 || p.tick == 1970)
            check(bed && !rotor && !grind && p.working == (p.tick == 1820), "exterior");
        if (p.tick == 2080) check(p.trips == 3 && p.reason == NO_POWER && rotor && !grind, "return");
        if (p.tick == 2630) {
            check(!invalid && p.powder == 130 && p.speed == 0 && !rotor && !bed && !grind, "settled");
            check(p.trips == 3 && powerCues == 1 && chuteCues == 1, "replayed or missing cue");
            check(p.spent == 26 * 480 + p.holdTicks, "energy balance");
        }
    }
}
