// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.CompressorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Two 18,000 EU industrial diamonds and two ordinary sandstones. The supply never edits the accumulator. */
final class PressLabScene extends ProductionScene<PressLabScene.Probe> {
    private static final BlockPos HIGH = new BlockPos(0, -60, -5), LOW = HIGH.east(3);
    private AdvancedCompressorBlockEntity high;
    private CompressorBlockEntity low;
    private boolean wasPressing;
    private int completed;
    private long held;

    record Probe(long euIn, long stored, double mpa, int progress, boolean pump, boolean press,
                 int diamonds, int lowProgress, int sandstone, int highPackets, int lowPackets) {}

    private PressLabScene() { super("press_lab"); }

    static void run() {
        new PressLabScene().record(860, -10, 95, 185, 255, 365, 445, 485, 535, 625, 738, 843);
    }

    @Override void place(ServerLevel level) {
        level.setBlock(HIGH, mio_icif_blocks.COMPRESSOR_ADVANCED_ELC.get().defaultBlockState(), 3);
        level.setBlock(LOW, mio_icif_blocks.COMPRESSOR_ELC.get().defaultBlockState(), 3);
        high = (AdvancedCompressorBlockEntity) level.getBlockEntity(HIGH);
        low = (CompressorBlockEntity) level.getBlockEntity(LOW);
    }

    @Override Probe step(int t) {
        if (t == 0) {
            begin("strong_charge", t);
            input(high, AdvancedCompressorBlockEntity.INPUT_SLOT, new ItemStack(mio_icif_resources.COAL_CHUNK.get(), 2));
        }
        if (t == 205) begin("weak_stroke", t);
        if (t == 400) begin("stored", t);
        if (t == 500) begin("restore", t);
        if (t == 565) {
            begin("both", t);
            input(low, CompressorBlockEntity.INPUT_SLOT, new ItemStack(Items.SAND, 8));
        }
        boolean moving = high.getProgress() > 0;
        if (moving && !wasPressing) begin(t < 205 ? "strong_stroke" : "second_stroke", t);
        wasPressing = moving;
        var output = high.getOutputItem();
        int diamonds = output.is(mio_icif_normal.INDUSTRIAL_DIAMOND.get()) ? output.getCount() : 0;
        if (diamonds != completed) {
            completed = diamonds;
            begin(diamonds == 1 ? "weak_charge" : "ordinary", t);
        }
        var sand = low.getOutputItem();
        int sandstone = sand.is(Items.SANDSTONE) ? sand.getCount() : 0;
        if (t == 770) begin("quiet", t);
        long stored = high.getEnergyStorage().getAmount();
        long eu = supply(high, t < 0 || t >= 710 ? 0 : t < 205 ? 128 : t < 400 ? 16 : t < 500 ? 0 : 128);
        if (t >= 565 && t < 770) supply(low, 32);
        return new Probe(eu, stored, high.pressureMpa(), high.getProgress(), high.acousticPumping(),
            high.acousticPressing(), diamonds, low.getProgress(), sandstone, high.acousticSyncCount(), low.acousticSyncCount());
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        var level = Minecraft.getInstance().level;
        var advanced = (AdvancedCompressorBlockEntity) level.getBlockEntity(HIGH);
        var ordinary = (CompressorBlockEntity) level.getBlockEntity(LOW);
        boolean pump = phase.endsWith("_charge") || phase.equals("restore");
        boolean press = phase.endsWith("_stroke") || phase.equals("both");
        boolean normal = phase.equals("both") || phase.equals("ordinary");
        check(p.pump == pump && p.press == press && (p.progress > 0) == press && (p.lowProgress > 0) == normal,
            phase + " physical stroke");
        check(advanced != null && advanced.hasAcousticState() && advanced.acousticPressing() == press
            && advanced.acousticPumping() == pump && advanced.acousticStrokes() == p.diamonds
            && Math.abs(advanced.acousticPressure() - p.mpa / 32) < .10, phase + " hydraulic sync");
        check(ordinary != null && !ordinary.acousticPumping() && ordinary.acousticPressing() == normal
            && ordinary.acousticStrokes() == p.sandstone, phase + " ordinary sync");
        check(value(diag, "pressing") == (press ? 1 : 0) + (normal ? 1 : 0)
            && value(diag, "pumping") == (pump ? 1 : 0), phase + " mixer state");
        check(voices.containsKey("pump") == pump && voices.containsKey("press") == (press || normal),
            phase + " pump/press channels");
        if (!pump && !press && !normal) check(value(diag, "targets") == 0 && voices.isEmpty(), phase + " leaked loop");
        if (phase.startsWith("weak_")) check(p.euIn == 16, phase + " weak supply");
        if (phase.startsWith("strong_") || phase.equals("restore")) check(p.euIn == 128, phase + " strong supply");
        if (phase.equals("stored")) {
            if (held == 0) held = p.stored;
            check(p.euIn == 0 && p.stored > 0 && p.stored == held && p.diamonds == 1, "accumulator drift");
        }
        if (phase.equals("quiet")) {
            check(p.diamonds == 2 && p.sandstone == 2, "recipe settlement");
            check(value(diag, "strokes") == 4 && cues() == 4, "stroke cues");
        }
    }
}
