// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import static com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_POWER;
import static com.miophas.singularity_iteration.common.processing.ProcessStatus.OUTPUT_FULL;

import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.CompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.SingleInputMachineBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Three real recipes, two audible blockages and a power trip delivered while wearing earmuffs. */
final class FamilyLabScene extends ProductionScene<FamilyLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/family_lab");
    private static final BlockPos PRESS = new BlockPos(0, -60, -4), MILL = PRESS.west(3), HYDRAULIC = PRESS.east(3);
    private static final int[] SAMPLES = {48, 95, 126, 170, 215, 270, 300, 335, 395, 417, 460, 490, 512, 555,
        590, 620, 670, 738, 805, 1010, 1065};
    private MaceratorBlockEntity mill, previousClientMill;
    private CompressorBlockEntity press;
    private AdvancedCompressorBlockEntity hydraulic;
    private ServerPlayer player;
    private int sample, collected, retiredTrips;
    private long charged;
    private boolean invalid;
    private ItemStack helmet;

    record Reading(int in, int out, int progress, long eu, boolean working, int status, int trips) {}
    record Probe(int tick, Reading mill, Reading press, Reading hydraulic, int powder, int retiredTrips, long spent, boolean invalid) {}

    private FamilyLabScene() { super("family_lab"); }

    static void run() { new FamilyLabScene().record(1080, SAMPLES); }

    @Override void place(ServerLevel level) {
        player = level.players().getFirst();
        helmet = player.getItemBySlot(EquipmentSlot.HEAD).copy();
        placeMill(level);
        level.setBlock(PRESS, mio_icif_blocks.COMPRESSOR_ELC.get().defaultBlockState(), 3);
        level.setBlock(HYDRAULIC, mio_icif_blocks.COMPRESSOR_ADVANCED_ELC.get().defaultBlockState(), 3);
        press = (CompressorBlockEntity) level.getBlockEntity(PRESS);
        hydraulic = (AdvancedCompressorBlockEntity) level.getBlockEntity(HYDRAULIC);
    }

    private void placeMill(ServerLevel level) {
        level.setBlock(MILL, mio_icif_blocks.POWDER_ELC.get().defaultBlockState(), 3);
        mill = (MaceratorBlockEntity) level.getBlockEntity(MILL);
    }

    private void charge(SingleInputMachineBlockEntity<?> machine, int eu) {
        long accepted = machine.getEnergyStorage().generateEnergy(eu, false);
        charged += accepted;
        if (accepted != eu) invalid = true;
    }

    private void obstruct(SingleInputMachineBlockEntity<?> machine, ItemStack stack) {
        if (!machine.isWorking() || machine.getProgress() <= 0 || !machine.getOutputItem().isEmpty()) invalid = true;
        else input(machine, machine.outputSlot(), stack);
    }

    private int take(SingleInputMachineBlockEntity<?> machine, Item item, int count) {
        var stack = machine.getItemHandler().extractItem(machine.outputSlot(), 64, false);
        if (!stack.is(item) || stack.getCount() != count) invalid = true;
        return stack.getCount();
    }

    private Reading read(SingleInputMachineBlockEntity<?> machine, Item output, int trips) {
        var stack = machine.getOutputItem();
        if (machine.isRemoved() || !stack.isEmpty() && !stack.is(output)) invalid = true;
        return new Reading(machine.getInputItem().getCount(), stack.getCount(), machine.getProgress(),
            machine.getEnergyStorage().getAmount(), machine.isWorking(), machine.processStatus(), trips);
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0, 570 -> {
                begin(t == 0 ? "mill" : "second_rod", t);
                if (!mill.getInputItem().isEmpty()) invalid = true;
                input(mill, mill.inputSlot(), new ItemStack(Items.BLAZE_ROD));
                charge(mill, t == 0 ? 600 : 120);
            }
            case 60 -> { begin("bin", t); obstruct(mill, new ItemStack(Items.BLAZE_POWDER, 60)); }
            case 140 -> { begin("empty_bin", t); take(mill, Items.BLAZE_POWDER, 60); }
            case 180 -> {
                begin("press", t);
                input(press, press.inputSlot(), new ItemStack(Items.SAND, 4));
                charge(press, 500);
            }
            case 230 -> { begin("jam", t); obstruct(press, new ItemStack(Items.SANDSTONE, 64)); }
            case 310 -> { begin("unjam", t); take(press, Items.SANDSTONE, 64); }
            case 405 -> {
                begin("hydraulic", t);
                input(hydraulic, hydraulic.inputSlot(), new ItemStack(Items.SAND, 8));
                charge(hydraulic, 500);
            }
            case 445 -> begin("wait", t);
            case 500 -> { begin("recharge", t); charge(hydraulic, 500); }
            case 600 -> {
                begin("earmuffs", t);
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(mio_icif_items_armors.SOUNDPROOF_EARMUFFS.get()));
            }
            case 700 -> { begin("uncovered", t); player.setItemSlot(EquipmentSlot.HEAD, helmet); }
            case 750 -> { begin("restore", t); charge(mill, 480); }
            case 1020 -> {
                begin("remove", t);
                collected = take(mill, Items.BLAZE_POWDER, 10);
                retiredTrips = mill.acousticTripCount();
                if (mill.isWorking() || !mill.getInputItem().isEmpty() || mill.getEnergyStorage().getAmount() != 0) invalid = true;
                player.serverLevel().removeBlock(MILL, false);
            }
            case 1024 -> { begin("replace", t); placeMill(player.serverLevel()); }
        }
        if (t >= 1020 && t < 1024) return new Probe(t, null, null, null, collected, retiredTrips, charged, invalid);
        var m = read(mill, Items.BLAZE_POWDER, mill.acousticTripCount());
        var p = read(press, Items.SANDSTONE, press.acousticTripCount());
        var h = read(hydraulic, Items.SANDSTONE, hydraulic.acousticTripCount());
        if (t >= 0 && t % 5 == 0)
            LOG.info("[family_lab] trace tick={} mill={} press={} hydraulic={} powder={} blocks={}", t,
                m.working ? 1 : 0, p.working ? 1 : 0, h.working ? 1 : 0,
                collected + (t >= 60 && t < 140 ? 0 : m.out), (t >= 230 && t < 310 ? 0 : p.out) + h.out);
        return new Probe(t, m, p, h, collected + (t >= 60 && t < 140 ? 0 : m.out), retiredTrips,
            charged - m.eu - p.eu - h.eu, invalid);
    }

    @Override void verify(String phase, Probe s, String diag, Map<String, Float> voices) {
        int t = SAMPLES[sample++];
        check(s.tick >= t && s.tick <= t + 3 && !s.invalid, phase + " fixture at " + t);
        var mc = Minecraft.getInstance();
        if (s.mill == null || !(mc.level.getBlockEntity(MILL) instanceof MaceratorBlockEntity m)
                || !(mc.level.getBlockEntity(PRESS) instanceof CompressorBlockEntity p)
                || !(mc.level.getBlockEntity(HYDRAULIC) instanceof AdvancedCompressorBlockEntity h)) {
            check(false, phase + " missing client or server machine");
            return;
        }
        boolean covered = t >= 600 && t < 700;
        int bin = t > 60 ? 1 : 0, jam = t > 230 ? 1 : 0;
        long millEvent = t >= 1024 || bin == 0 ? 0 : t > 630 ? (2L << 8) | NO_POWER : (1L << 8) | OUTPUT_FULL;
        long pressEvent = jam == 0 ? 0 : (1L << 8) | OUTPUT_FULL;
        LOG.info("[family_lab] check={} tick={} millPacket={} pressPacket={} hydraulicPacket={} muted={} bin={} jam={} release={} strokes={}",
            phase, s.tick, m.acousticTrip(), p.acousticTrip(), h.acousticTrip(), MachineSoundManager.muted(),
            heard("bin"), heard("jam"), heard("release"), cues());
        check(s.mill.trips == (millEvent >>> 8) && s.press.trips == jam && s.hydraulic.trips == 0, phase + " server trips");
        check(m.acousticTrip() == millEvent && p.acousticTrip() == pressEvent && h.acousticTrip() == 0, phase + " trip packets");
        check(heard("bin") == bin && heard("jam") == jam && heard("release") == 0, phase + " audible trips");
        check(MachineSoundManager.muted() == covered
            && mc.player.getItemBySlot(EquipmentSlot.HEAD).is(mio_icif_items_armors.SOUNDPROOF_EARMUFFS.get()) == covered,
            phase + " helmet");
        if (covered) check(voices.isEmpty() && value(diag, "targets") == 0, phase + " mute");
        switch (t) {
            case 48, 170, 590, 620, 805 -> check(s.mill.working && s.mill.progress > 0 && s.mill.in == 1, phase + " grinding");
            case 95, 126 -> check(!s.mill.working && s.mill.status == OUTPUT_FULL && s.mill.in == 1 && s.mill.out == 60
                && s.mill.progress == 60 && s.mill.eu == 480, "full bin held");
            case 215, 335 -> check(s.press.working && s.press.progress > 0 && voices.containsKey("press"), phase + " pressing");
            case 270, 300 -> check(!s.press.working && s.press.status == OUTPUT_FULL && s.press.in == 4 && s.press.out == 64
                && s.press.progress == 50 && s.press.eu == 250 && !voices.containsKey("press"), "press jam held");
            case 395 -> check(s.powder == 5 && s.mill.in == 0 && s.press.out == 1 && s.press.in == 0
                && s.spent == 1100 && cues() == 1, "ordinary jobs");
            case 417, 512 -> check(s.hydraulic.working && s.hydraulic.progress > 0 && s.hydraulic.eu > 0
                && s.hydraulic.eu < 500, "paid hydraulic stroke");
            case 460, 490 -> check(!s.hydraulic.working && s.hydraulic.progress == 0 && s.hydraulic.eu == 0
                && s.hydraulic.in == 4 && s.hydraulic.out == 1 && h.acousticStrokes() == 1 && cues() == 2, "empty accumulator");
            case 555 -> check(s.hydraulic.in == 0 && s.hydraulic.out == 2 && h.acousticStrokes() == 2
                && s.spent == 2100 && cues() == 3, "second stroke");
            case 670, 738 -> check(!s.mill.working && s.mill.status == NO_POWER && s.mill.progress == 60
                && s.mill.eu == 0 && s.mill.in == 1 && s.powder == 5, "silent power loss");
            case 1010 -> {
                previousClientMill = m;
                check(!s.mill.working && s.mill.in == 0 && s.powder == 10 && s.mill.eu == 0, "restored job");
            }
            case 1065 -> {
                check(previousClientMill != null && previousClientMill != m && s.retiredTrips == 2
                    && !s.mill.working && s.mill.in == 0 && s.mill.out == 0, "replacement baseline");
                check(s.powder == 10 && s.press.out == 1 && s.hydraulic.out == 2 && s.spent == 2700
                    && cues() == 3 && value(diag, "targets") == 0 && voices.isEmpty(), "final balance");
            }
            default -> check(false, "unverified sample " + t);
        }
    }
}
