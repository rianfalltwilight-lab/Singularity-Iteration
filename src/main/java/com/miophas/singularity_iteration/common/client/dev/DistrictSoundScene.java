// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MetalFormerMode;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Five bays on one feeder. The only item transfer is a split of the former's finished copper plates. */
final class DistrictSoundScene extends ProductionScene<DistrictSoundScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/district_lab");
    private final AdvancedMaceratorBlockEntity[] mills = new AdvancedMaceratorBlockEntity[4];
    private mio_icif_diesel_generator engine;
    private mio_icif_metal_former_advanced former;
    private AdvancedCompressorBlockEntity press;
    private IndependentTransformerBlockEntity relay;
    private ServerPlayer player;
    private ItemStack plates = ItemStack.EMPTY;
    private int in, out, peak, peakBeds, rolled, emptyWest = -1, emptyEast = -1;
    private double previous, delivered, window;
    private boolean invalid, legacy;

    record Probe(int tick, double rpm, double sent, int west, int east, int powder, int mode, int plates,
                 int wire, boolean pressing, int dense, double spent, int fuel) {}

    private DistrictSoundScene() { super("district_lab"); }

    static void run() {
        var scene = new DistrictSoundScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> scene.observe());
        scene.record(2440, 80, 130, 292, 510, 675, 700, 845, 880, 995, 1140, 1325, 1420, 1510, 1610,
            1760, 2020, 2190, 2400);
    }

    @Override void place(ServerLevel level) {
        player = level.players().getFirst();
        var gen = new BlockPos(-12, -60, -5);
        level.setBlock(gen, mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState(), 3);
        engine = (mio_icif_diesel_generator) level.getBlockEntity(gen);
        engine.getEnergyStorage().generateEnergy(800000, false);
        previous = engine.exactEnergy().toDouble();
        for (int x = -11; x <= 12; x++) {
            var p = new BlockPos(x, -60, -5);
            if (x == -10) {
                level.setBlock(p, mio_icif_blocks.TRANSFORMER_MV_HV.get().defaultBlockState()
                    .setValue(DirectionalBlock.FACING, Direction.WEST), 3);
                relay = (IndependentTransformerBlockEntity) level.getBlockEntity(p);
            } else level.setBlock(p, mio_icif_blocks.SUPERCONDUCTING_CABLE.get().defaultBlockState(), 3);
        }
        int[] row = {-7, -6, 6, 7};
        for (int i = 0; i < row.length; i++) {
            mills[i] = CycloneScene.place(level, new BlockPos(row[i], -60, -4));
            mills[i].setHoldSpeed(false);
        }
        var center = new BlockPos(0, -60, -4);
        level.setBlock(center, mio_icif_blocks.METAL_FORMER_ADVANCED.get().defaultBlockState(), 3);
        level.setBlock(center.east(12), mio_icif_blocks.COMPRESSOR_ADVANCED_ELC.get().defaultBlockState(), 3);
        former = (mio_icif_metal_former_advanced) level.getBlockEntity(center);
        press = (AdvancedCompressorBlockEntity) level.getBlockEntity(center.east(12));
        var layout = mio_icif_metal_former_advanced.getOrCreateLayout();
        in = layout.getInputSlots()[0];
        out = layout.getOutputSlots()[0];
        former.setMode(MetalFormerMode.fromId(0));
        for (int y = -60; y <= -55; y++) {
            for (int x = -16; x <= 16; x++) {
                if (Math.abs(x) > 1 || y >= -57) level.setBlock(new BlockPos(x, y, 7), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(new BlockPos(x, y, -8), Blocks.STONE.defaultBlockState(), 3);
                if (Math.abs(x) == 3 || Math.abs(x) == 9 || Math.abs(x) == 16)
                    for (int z = -7; z <= -2; z++) if (z != -5 || y != -60)
                        level.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        move(-12, 0);
    }

    private void move(double x, double z) {
        player.teleportTo(player.serverLevel(), x + .5, -60, z + .5, 180, 0);
    }

    private void gate(boolean open) {
        for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
            player.serverLevel().setBlock(new BlockPos(x, y, 7), (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
    }

    private void route(int t) {
        if ((t & 1) != 0) return;
        if (t >= 100 && t <= 180) move(-12 + (t - 100) * .075, 0);
        if (t >= 300 && t <= 380) move(-6 + (t - 300) * .075, 0);
        if (t >= 520 && t <= 620) move(0, (t - 520) * .20);
        if (t >= 780 && t <= 880) move(0, (880 - t) * .20);
        if (t >= 880 && t <= 940) move((t - 880) * .10, 0);
        if (t >= 1180 && t <= 1260) move(6 + (t - 1180) * .075, 0);
        if (t >= 1580 && t <= 1680) move((1680 - t) * .12, 0);
        if (t >= 2200 && t <= 2380) move(0, (t - 2200) * .20);
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> {
                begin("power", t);
                engine.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 1000), EXECUTE);
            }
            case 100 -> { begin("roll", t); input(former, in, new ItemStack(Items.COPPER_INGOT, 30)); }
            case 140, 320 -> {
                boolean west = t == 140;
                begin(west ? "west" : "east", t);
                for (int i = west ? 0 : 2; i < (west ? 2 : 4); i++)
                    input(mills[i], 0, new ItemStack(Items.BLAZE_ROD, 12));
            }
            case 440 -> begin("junction", t);
            case 520 -> begin("exit", t);
            case 580, 2260 -> gate(false);
            case 620 -> begin("outside", t);
            case 780 -> { begin("return", t); gate(true); }
            case 1180 -> begin("approach", t);
            case 1340 -> {
                begin("press", t);
                plates = former.getItemHandler().extractItem(out, 30, false);
                rolled = plates.getCount();
                if (!plates.is(mio_icif_resources.COPPER_PLATE.get()) || rolled != 30) invalid = true;
                input(press, AdvancedCompressorBlockEntity.INPUT_SLOT, plates.split(18));
            }
            case 1580 -> begin("walk", t);
            case 1680 -> {
                begin("cut", t);
                former.setMode(MetalFormerMode.fromId(1));
                input(former, in, plates);
                plates = ItemStack.EMPTY;
            }
            case 2200 -> begin("leave", t);
            case 2380 -> begin("quiet", t);
        }
        route(t);
        int west = 0, east = 0, powder = 0;
        double buffers = relay.storedEnergy() + former.exactEnergy().toDouble() + press.exactEnergy().toDouble();
        for (int i = 0; i < mills.length; i++) {
            var mill = mills[i];
            if (mill.isWorking()) { if (i < 2) west++; else east++; }
            var stack = mill.getOutputItem();
            if (mill.isRemoved() || !stack.isEmpty() && !stack.is(Items.BLAZE_POWDER)) invalid = true;
            powder += stack.getCount();
            buffers += mill.exactEnergy().toDouble();
        }
        if (emptyWest < 0 && west == 0 && mills[0].getOutputItem().getCount() == 60) {
            emptyWest = t;
            begin("west_done", t);
        }
        if (emptyEast < 0 && east == 0 && mills[2].getOutputItem().getCount() == 60) {
            emptyEast = t;
            begin("east_done", t);
        }
        var formed = former.getItemHandler().getStackInSlot(out);
        int plate = rolled + (formed.is(mio_icif_resources.COPPER_PLATE.get()) ? formed.getCount() : 0);
        int wire = formed.is(mio_icif_blocks.WIRE_MV.get().asItem()) ? formed.getCount() : 0;
        var compressed = press.getOutputItem();
        int dense = compressed.is(mio_icif_resources.COPPER_DENSEPLATE.get()) ? compressed.getCount() : 0;
        int mode = former.isWorking() ? former.getMode().getId() + 1 : 0;
        var g = engine.getEngine();
        double stored = engine.exactEnergy().toDouble();
        double flow = previous + g.lastOutput() - stored;
        if (flow < -.001 || engine.isRemoved() || former.isRemoved() || press.isRemoved() || relay.isRemoved()) invalid = true;
        previous = stored;
        window += flow;
        delivered += flow;
        if (t % 5 == 0) {
            LOG.info("[district_lab] trace tick={} rpm={} sent={} west={} east={} mode={} press={} powder={} plates={} dense={} wire={} spent={}",
                t, g.rpm(), window / 5, west, east, mode, press.acousticPressing() ? 1 : 0, powder, plate, dense, wire, delivered - buffers);
            window = 0;
        }
        return new Probe(t, g.rpm(), flow, west, east, powder, mode, plate, wire, press.acousticPressing(),
            dense, delivered - buffers, engine.getFuelTank().getFluidAmount());
    }

    private void observe() {
        int loops = 0, beds = 0;
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!s.isLooping() || s.getVolume() <= .005f) continue;
            String layer = CycloneScene.layer(s);
            if (layer.startsWith("machine.loop.") && !layer.equals("machine.loop.transformer")) legacy = true;
            if (!layer.isEmpty()) loops++;
            if (layer.equals("ambient")) beds++;
        }
        peak = Math.max(peak, loops);
        peakBeds = Math.max(peakBeds, beds);
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        int beds = 0, grind = 0, rotor = 0;
        double min = 100, max = -100;
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!s.isLooping() || s.getVolume() <= .005f) continue;
            switch (CycloneScene.layer(s)) {
                case "ambient" -> { beds++; min = Math.min(min, s.getX()); max = Math.max(max, s.getX()); }
                case "grind" -> grind++;
                case "rotor" -> rotor++;
            }
        }
        LOG.info("[district_lab] check={} beds={} min={} max={} grind={} rotor={} peak={} peakBeds={} legacy={}",
            phase, beds, min, max, grind, rotor, peak, peakBeds, legacy);
        check(!legacy && peak <= MachineSoundManager.MAX_LOOPS && peakBeds <= MachineSoundManager.MAX_PER_SOUND, phase + " budget");
        if (p.tick == 80) check(p.rpm > 0 && voices.containsKey("combustion"), "diesel");
        if (p.tick == 292) check(p.west == 2 && p.east == 0 && grind > 0 && p.mode == 1, "west only");
        if (p.tick == 510) check(p.west == 2 && p.east == 2 && p.mode == 1 && voices.containsKey("roll")
            && value(diag, "banks") >= 4 && grind + rotor >= 2, "junction");
        if (p.tick == 675 || p.tick == 700) {
            check(p.west == 2 && p.east == 2 && p.mode == 1 && p.sent > 95, "exterior production");
            check(value(diag, "exterior") == 5 && beds == 2 && voices.isEmpty() && grind + rotor == 0
                && min < 0 && max > 0, "four banks into two bearings");
        }
        if (p.tick == 845) check(p.west == 0 && p.east == 2, "west ran dry");
        if (p.tick == 880) check(p.west == 0 && p.east == 2 && p.mode == 1 && grind == 1, "east only");
        if (p.tick == 995) check(p.east == 0 && grind == 0 && rotor > 0, "east ran dry");
        if (p.tick == 1140) check(p.east == 0 && grind == 0 && rotor > 0 && p.mode == 1, "coasting");
        if (p.tick == 1325) check(p.plates == 30 && p.mode == 0, "finished rolling");
        if (p.tick == 1420 || p.tick == 1510) check(p.pressing && voices.containsKey("press"), "live press");
        if (p.tick == 1610) check(p.dense == 2 && !p.pressing && cues() == 2, "press product");
        if (p.tick == 1760 || p.tick == 2020) check(p.mode == 2 && voices.containsKey("cut") && !voices.containsKey("roll"), "cut");
        if (p.tick == 2400) {
            check(!invalid && emptyWest > 320 && emptyEast > emptyWest && p.powder == 240, "independent mills");
            check(p.plates == 30 && p.dense == 2 && p.wire == 36 && p.fuel > 0, "copper products");
            check(Math.abs(p.spent - (48 * 480 + 42 * 2000 + 2 * 8000)) < .001, "energy accounting");
            check(value(diag, "targets") == 0 && beds == 0 && voices.isEmpty() && grind + rotor == 0, "out of range");
        }
    }
}
