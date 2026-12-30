// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_rt_generator;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Two enabled, precharged generators. The test loads only withdraw EU. The machines replace it. */
final class FieldLabScene extends ProductionScene<FieldLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/field_lab");
    private static final BlockPos WEST = new BlockPos(-11, -60, -22), EAST = new BlockPos(11, -60, -22);
    private static final int[] SAMPLES = {80, 175, 280, 375, 470, 535, 615, 665, 750};
    private mio_icif_rt_generator rtg;
    private mio_icif_QuantumGenerator quantum;
    private long rtgBefore, quantumBefore, coolEU, fieldEU;
    private boolean invalid;
    private int sample;

    record Probe(int tick, long cool, long field, long coolEU, long fieldEU, boolean invalid) {}

    private FieldLabScene() { super("field_lab"); }

    static void run() { new FieldLabScene().record(780, SAMPLES); }

    @Override void place(ServerLevel level) {
        // Match the stone enclosures, orientation and listening point of the steam and rolling comparison.
        for (var center : new BlockPos[]{WEST, EAST}) {
            for (int x = -5; x <= 5; x++) for (int z = -4; z <= 4; z++) for (int y = 0; y <= 5; y++)
                if (Math.abs(x) == 5 || Math.abs(z) == 4 || y == 5)
                    level.setBlock(center.offset(x, y, z), Blocks.STONE.defaultBlockState(), 3);
        }
        level.setBlock(WEST, mio_icif_blocks.RT_GENERATOR.get().defaultBlockState(), 3);
        level.setBlock(EAST, mio_icif_blocks.QUANTUM_GENERATOR.get().defaultBlockState(), 3);
        rtg = (mio_icif_rt_generator) level.getBlockEntity(WEST);
        quantum = (mio_icif_QuantumGenerator) level.getBlockEntity(EAST);
        var left = rtg.getEnergyStorage();
        var right = quantum.getEnergyStorage();
        left.generateEnergy(left.getCapacity(), false);
        right.generateEnergy(right.getCapacity(), false);
        rtgBefore = left.getAmount();
        quantumBefore = right.getAmount();
        for (int slot = 0; slot < 3; slot++)
            if (!rtg.getItemHandler().insertItem(slot, new ItemStack(mio_icif_resources.RTG_PELLET.get()), false).isEmpty())
                invalid = true;
    }

    private static int coolDemand(int t) { return t >= 0 && t < 200 || t >= 400 && t < 680 ? 2 : 0; }
    private static int fieldDemand(int t) { return t >= 200 && t < 560 ? 4096 : 0; }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> begin("cool", t);
            case 200 -> begin("field", t);
            case 400 -> begin("both", t);
            case 560 -> begin("west", t);
            case 680 -> begin("quiet", t);
        }
        var left = rtg.getEnergyStorage();
        var right = quantum.getEnergyStorage();
        // Measure storage deltas across the server tick. The RTG's displayed rate can exceed available room.
        long cool = left.getAmount() - rtgBefore, field = right.getAmount() - quantumBefore;
        coolEU += cool;
        fieldEU += field;
        if (rtg.isRemoved() || quantum.isRemoved() || !quantum.isActive()
                || left.getAmount() != left.getCapacity() || right.getAmount() != right.getCapacity()
                || cool != coolDemand(t - 1) || field != fieldDemand(t - 1)
                || (rtg.getLastEu() > 0) != (cool > 0) || quantum.getLastGenerated() != field)
            invalid = true;
        if (coolDemand(t) > 0 && left.useEnergy(coolDemand(t), false) != coolDemand(t)) invalid = true;
        if (fieldDemand(t) > 0 && right.useEnergy(fieldDemand(t), false) != fieldDemand(t)) invalid = true;
        rtgBefore = left.getAmount();
        quantumBefore = right.getAmount();
        if (t >= 0 && t % 5 == 0)
            LOG.info("[field_lab] trace tick={} cool={} field={} coolEU={} fieldEU={}", t, cool, field, coolEU, fieldEU);
        return new Probe(t, cool, field, coolEU, fieldEU, invalid);
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        int t = SAMPLES[sample++];
        String at = phase + "@" + t;
        check(!p.invalid && p.tick >= t && p.tick <= t + 3, at + " timing or energy accounting");
        boolean west = coolDemand(t - 1) > 0, east = fieldDemand(t - 1) > 0;
        check(p.cool == coolDemand(t - 1) && p.field == fieldDemand(t - 1), at + " production");
        int expected = (west ? 1 : 0) + (east ? 1 : 0);
        int left = 0, right = 0;
        var loops = new TreeMap<String, Integer>();
        var mc = Minecraft.getInstance();
        check(mc.level.getBlockEntity(WEST) instanceof mio_icif_rt_generator r
            && (r.acousticActivity() > 0) == west, at + " RTG sync");
        check(mc.level.getBlockEntity(EAST) instanceof mio_icif_QuantumGenerator q
            && (q.acousticActivity() > 0) == east, at + " quantum sync");
        for (var sound : mc.getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (!sound.isLooping() || sound.getVolume() <= .005f || !id.getNamespace().equals("mio_icif")
                    || !id.getPath().startsWith("machine.")) continue;
            String path = id.getPath();
            loops.merge(path, 1, Integer::sum);
            String wanted = sound.getX() < .5 ? "machine.workshop.horizon_cool" : "machine.workshop.horizon_field";
            check(path.equals(wanted), at + " expected " + wanted + ", got " + path);
            if (sound.getX() < .5) left++;
            else right++;
            LOG.info("[field_lab] voice tick={} event={} x={} z={} gain={} pitch={}",
                p.tick, path, sound.getX(), sound.getZ(), sound.getVolume(), sound.getPitch());
        }
        LOG.info("[field_lab] check={} tick={} loops={} left={} right={}", phase, p.tick, loops, left, right);
        check(left == (west ? 1 : 0) && right == (east ? 1 : 0), at + " stereo beds");
        check(value(diag, "exterior") == expected && value(diag, "targets") == expected, at + " exterior count");
        if (t == 750) check(p.coolEU == 960 && p.fieldEU == 1_474_560, at + " final energy");
    }
}
