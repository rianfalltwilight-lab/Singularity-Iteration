// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MetalFormerMode;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Compare two closed halls on the same clock and path. Both stay in the diffuse range throughout. */
final class ExteriorLabScene extends ProductionScene<ExteriorLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/exterior_lab");
    private static final BlockPos WEST = new BlockPos(-11, -60, -22), EAST = new BlockPos(11, -60, -22);
    private static final int PLATES = 22;
    private static final int[] SAMPLES = {80, 180, 280, 380, 470, 590, 730, 790, 930, 990, 1060, 1150, 1200, 1290};
    private mio_icif_steam_turbine turbine;
    private mio_icif_metal_former_advanced roller;
    private ServerPlayer listener;
    private int in, out, steam, vented, sample;
    private long drawn, delivered;
    private boolean invalid;

    record Probe(int tick, int flow, boolean roll, int plates, double eu, double spent, double x, boolean invalid) {}

    private ExteriorLabScene() { super("exterior_lab"); }

    static void run() { new ExteriorLabScene().record(1320, SAMPLES); }

    @Override void place(ServerLevel level) {
        listener = level.players().getFirst();
        for (var center : new BlockPos[]{WEST, EAST}) {
            for (int x = -5; x <= 5; x++) for (int z = -4; z <= 4; z++) for (int y = 0; y <= 5; y++)
                if (Math.abs(x) == 5 || Math.abs(z) == 4 || y == 5)
                    level.setBlock(center.offset(x, y, z), Blocks.STONE.defaultBlockState(), 3);
        }
        level.setBlock(WEST, mio_icif_blocks.STEAM_TURBINE.get().defaultBlockState(), 3);
        level.setBlock(EAST, mio_icif_blocks.METAL_FORMER_ADVANCED.get().defaultBlockState(), 3);
        turbine = (mio_icif_steam_turbine) level.getBlockEntity(WEST);
        roller = (mio_icif_metal_former_advanced) level.getBlockEntity(EAST);
        roller.setMode(MetalFormerMode.fromId(0));
        var layout = mio_icif_metal_former_advanced.getOrCreateLayout();
        in = layout.getInputSlots()[0];
        out = layout.getOutputSlots()[0];
    }

    private static int feed(int tick) {
        return tick >= 0 && tick < 200 || tick >= 400 && tick < 1220 ? 120 : 0;
    }

    private void walk(int tick) {
        if ((tick & 1) != 0) return;
        double x;
        if (tick >= 600 && tick <= 680) x = -(tick - 600) / 40.;
        else if (tick >= 800 && tick <= 880) x = (tick - 840) / 20.;
        else if (tick >= 1000 && tick <= 1040) x = (1040 - tick) / 20.;
        else return;
        listener.teleportTo(listener.serverLevel(), x + .5, -60, .5, 180, 0);
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> begin("steam", t);
            case 200 -> {
                begin("rolling", t);
                input(roller, in, new ItemStack(Items.COPPER_INGOT, PLATES));
            }
            case 400 -> begin("both", t);
            case 600 -> begin("west", t);
            case 800 -> begin("east", t);
            case 1000 -> begin("center", t);
            case 1080 -> begin("finished", t);
            case 1220 -> begin("quiet", t);
        }
        walk(t);
        // Account for the previous tick before supplying this one. The fixture buffers only generated EU.
        int flow = turbine.getLastVented();
        vented += flow;
        var tank = turbine.getFuelTank();
        drawn += turbine.getEnergyStorage().useEnergy(64, false);
        double eu = drawn + turbine.exactEnergy().toDouble();
        if (flow != feed(t - 1) || turbine.getLastCondensed() != 0 || steam != vented + tank.getFluidAmount()
                || Math.abs(eu - .5 * vented) > .001) invalid = true;
        if (feed(t) > 0) steam += tank.fill(new FluidStack(mio_icif_fluids.STEAM.get(), feed(t)), EXECUTE);
        var stock = roller.getItemHandler().getStackInSlot(in);
        var plates = roller.getItemHandler().getStackInSlot(out);
        if (!stock.isEmpty()) delivered += supply(roller, Math.min(128, drawn - delivered));
        double spent = delivered - roller.exactEnergy().toDouble();
        if (turbine.isRemoved() || roller.isRemoved() || delivered > drawn
                || !plates.isEmpty() && !plates.is(mio_icif_resources.COPPER_PLATE.get())
                || stock.getCount() + plates.getCount() != (t < 200 ? 0 : PLATES)) invalid = true;
        double x = listener.getX() - .5;
        if (t >= 0 && t % 5 == 0)
            LOG.info("[exterior_lab] trace tick={} flow={} roll={} plates={} eu={} spent={} x={}",
                t, flow, roller.isWorking() ? 1 : 0, plates.getCount(), eu, spent, x);
        return new Probe(t, flow, roller.isWorking(), plates.getCount(), eu, spent, x, invalid);
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        int t = SAMPLES[sample++];
        String at = phase + "@" + t;
        check(!p.invalid && p.tick >= t && p.tick <= t + 3, at + " timing or conservation");
        boolean west = feed(t - 1) > 0, east = t >= 200 && t < 1080;
        check(p.flow == feed(t - 1) && p.roll == east, at + " production");
        int expected = (west ? 1 : 0) + (east ? 1 : 0);
        int left = 0, right = 0;
        var loops = new TreeMap<String, Integer>();
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (!sound.isLooping() || sound.getVolume() <= .005f || !id.getNamespace().equals("mio_icif")
                    || !id.getPath().startsWith("machine.")) continue;
            String path = id.getPath();
            loops.merge(path, 1, Integer::sum);
            String wanted = sound.getX() < .5 ? "machine.workshop.horizon_vent" : "machine.workshop.horizon_mill";
            check(path.equals(wanted), at + " expected " + wanted + ", got " + path);
            if (sound.getX() < .5) left++;
            else right++;
            LOG.info("[exterior_lab] voice tick={} event={} x={} z={} gain={} pitch={}",
                p.tick, path, sound.getX(), sound.getZ(), sound.getVolume(), sound.getPitch());
        }
        LOG.info("[exterior_lab] check={} tick={} loops={} left={} right={}", phase, p.tick, loops, left, right);
        check(left == (west ? 1 : 0) && right == (east ? 1 : 0), at + " stereo beds");
        check(value(diag, "exterior") == expected && value(diag, "targets") == expected, at + " exterior count");
        if (t == 1290)
            check(p.plates == PLATES && p.eu == 61200 && Math.abs(p.spent - PLATES * 2000) < .001, at + " final balance");
    }
}
