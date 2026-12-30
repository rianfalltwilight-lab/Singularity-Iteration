// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MetalFormerMode;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Quartz heats from cold, separates and coasts. Each former then cuts the plates it rolled itself. */
final class ProcessLabScene extends ProductionScene<ProcessLabScene.Probe> {
    private static final BlockPos CENTER = new BlockPos(0, -60, -5);
    private static final String[] LAYERS = {"roll", "cut", "extrude"};
    private static final int FIRST = 1200, BETWEEN = 350;
    private mio_icif_centrifuge_elc centrifuge;
    private mio_icif_metal_former basic;
    private mio_icif_metal_former_advanced fast;
    private int fastIn, fastOut;

    record Probe(int heat, double speed, boolean processing, int progress, int lithium, int packets,
                 int mode, boolean basic, boolean advanced, int basicOutput, int advancedOutput) {}

    private ProcessLabScene() { super("process_lab"); }

    static void run() {
        new ProcessLabScene().record(2300, -10, 90, 240, 400, 670, 820, 930, 1030, 1180,
            1270, 1370, 1470, 1535, 1620, 1720, 1820, 1885, 1970, 2070, 2170, 2275);
    }

    @Override void place(ServerLevel level) {
        level.setBlock(CENTER, mio_icif_blocks.CENTRIFUGE_ELC.get().defaultBlockState(), 3);
        level.setBlock(CENTER.west(2), mio_icif_blocks.METAL_FORMER.get().defaultBlockState(), 3);
        level.setBlock(CENTER.east(2), mio_icif_blocks.METAL_FORMER_ADVANCED.get().defaultBlockState(), 3);
        centrifuge = (mio_icif_centrifuge_elc) level.getBlockEntity(CENTER);
        basic = (mio_icif_metal_former) level.getBlockEntity(CENTER.west(2));
        fast = (mio_icif_metal_former_advanced) level.getBlockEntity(CENTER.east(2));
        var layout = mio_icif_metal_former_advanced.getOrCreateLayout();
        fastIn = layout.getInputSlots()[0];
        fastOut = layout.getOutputSlots()[0];
    }

    @Override Probe step(int t) {
        if (t == 0) {
            begin("preheat", t);
            input(centrifuge, mio_icif_centrifuge_elc.INPUT_SLOT, new ItemStack(Items.QUARTZ));
        }
        if (t >= 0 && t < 735) supply(centrifuge, 128);
        // Quartz needs 500 HU at 4 HU/t, then 500 paid processing ticks at the actual rotor speed.
        if (t == 125) begin("spin", t);
        if (t == 325) begin("separate", t);
        if (t == 730) begin("coast", t);
        if (t == 1130) begin("rest", t);
        int mode = t < FIRST ? -1 : (t - FIRST) / BETWEEN;
        if (mode >= 0 && mode < LAYERS.length) {
            int elapsed = (t - FIRST) % BETWEEN;
            String layer = LAYERS[mode];
            // One standard operation and five accelerated ones take the same 200 ticks. Offset by 100
            // ticks so every mode has a basic solo, a pair and an advanced solo.
            if (elapsed == 0) {
                begin(layer + "_basic", t);
                var selected = MetalFormerMode.fromId(mode);
                basic.setMode(mio_icif_metal_former.MetalFormerMode.valueOf(selected.name()));
                fast.setMode(selected);
                input(basic, mio_icif_metal_former.INPUT_SLOT, mode == 1
                    ? basic.getItemHandler().extractItem(mio_icif_metal_former.OUTPUT_SLOT, 1, false)
                    : new ItemStack(Items.COPPER_INGOT));
            }
            if (elapsed == 100) {
                begin(layer + "_both", t);
                input(fast, fastIn, mode == 1 ? fast.getItemHandler().extractItem(fastOut, 5, false)
                    : new ItemStack(Items.COPPER_INGOT, 5));
            }
            if (elapsed == 200) begin(layer + "_advanced", t);
            if (elapsed == 300) begin(layer + "_done", t);
            if (elapsed < 220) supply(basic, 32);
            if (elapsed >= 100 && elapsed < 320) supply(fast, 128);
        }
        if (t == 2250) begin("quiet", t);
        var lithium = centrifuge.getOutputItem(0);
        var expected = mode == 0 ? mio_icif_resources.COPPER_PLATE.get() : mio_icif_blocks.WIRE_MV.get().asItem();
        var normal = basic.getItemHandler().getStackInSlot(mio_icif_metal_former.OUTPUT_SLOT);
        var quick = fast.getItemHandler().getStackInSlot(fastOut);
        return new Probe(centrifuge.getHeatStorage(), centrifuge.getRotorSpeed(), centrifuge.isWorking(),
            centrifuge.getProgress(), lithium.is(mio_icif_resources.LITHIUM_DUST_SMALL.get()) ? lithium.getCount() : 0,
            centrifuge.acousticSyncCount(), basic.getMode().name().equals(fast.getMode().name()) ? fast.getMode().getId() : -1,
            basic.isWorking(), fast.isWorking(), normal.is(expected) ? normal.getCount() : 0,
            quick.is(expected) ? quick.getCount() : 0);
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        boolean work = phase.equals("spin") || phase.equals("separate");
        boolean heat = phase.equals("preheat") || work;
        boolean rotor = work || phase.equals("coast");
        var client = (mio_icif_centrifuge_elc) Minecraft.getInstance().level.getBlockEntity(CENTER);
        check(client != null && client.hasAcousticState() && client.acousticHeating() == heat
            && client.acousticProcessing() == work && Math.abs(client.acousticSpeed() - p.speed) < .07
            && Math.abs(client.acousticHeat() - p.heat / 5000.) < .04, phase + " thermal sync");
        check(p.processing == work && (p.speed > 0) == rotor, phase + " rotor");
        check(value(diag, "heating") == (heat ? 1 : 0) && value(diag, "separating") == (work ? 1 : 0),
            phase + " thermal mix");
        check(voices.containsKey("heater") == heat && voices.containsKey("spindle") == rotor
            && voices.containsKey("separate") == work, phase + " thermal channels");
        switch (phase) {
            case "preheat" -> check(p.heat > 0 && p.heat < 500 && p.progress == 0, "premature separation");
            case "spin" -> check(p.speed < 1 && p.progress > 0, "spin-up");
            case "separate" -> check(p.speed == 1 && p.progress > 0, "full speed");
            case "coast" -> check(p.speed < 1 && p.lithium == 1 && p.heat < 2900, "coast/output");
            case "rest", "quiet", "idle" -> check(voices.isEmpty() && value(diag, "targets") == 0, phase + " leak");
            default -> { }
        }
        boolean both = phase.endsWith("_both");
        boolean standard = both || phase.endsWith("_basic");
        boolean advanced = both || phase.endsWith("_advanced");
        check(p.basic == standard && p.advanced == advanced, phase + " formers");
        if (standard || advanced) {
            check(value(diag, "forming") == (both ? 2 : 1), phase + " forming mix");
            check(p.mode >= 0 && p.mode < LAYERS.length && phase.startsWith(LAYERS[p.mode] + "_")
                && voices.size() == 1 && voices.containsKey(LAYERS[p.mode]), phase + " wrong channel");
        }
        // Both cutting and extrusion make three copper cables per operation in the same output slots.
        if (phase.endsWith("_done") || phase.equals("quiet")) {
            check(value(diag, "forming") == 0 && voices.isEmpty(), phase + " delayed forming sound");
            int n = phase.equals("roll_done") ? 1 : phase.equals("cut_done") ? 3 : 6;
            check(p.basicOutput == n && p.advancedOutput == 5 * n && p.lithium == 1, phase + " missing product");
        }
    }
}
