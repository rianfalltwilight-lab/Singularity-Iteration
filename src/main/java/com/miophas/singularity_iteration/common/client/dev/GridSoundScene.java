// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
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

/** Two batches on an isolated grid. Only initial reserve, fuel, feedstock, collection and listener route are scripted. */
final class GridSoundScene extends ProductionScene<GridSoundScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/grid_lab");
    private static final int FIRST = 8, SECOND = 11, SIZE = 8;
    private final AdvancedMaceratorBlockEntity[] mills = new AdvancedMaceratorBlockEntity[SIZE];
    private mio_icif_diesel_generator engine;
    private IndependentTransformerBlockEntity relay;
    private ServerPlayer listener;
    private double previous, generated, exported, window, idleRpm, highRpm;
    private int collected, peak, emptyAt = -1, doneAt = -1, stopAt = -1;
    private boolean legacy, invalid;
    private float idlePitch;

    record Probe(int tick, double rpm, double load, double generation, double sent, double stored,
                 int fuel, double relayEU, double millEU, int working, int powder,
                 double rotor, double totalMade, double totalSent) {}

    private GridSoundScene() { super("grid_lab"); }

    static void run() {
        var scene = new GridSoundScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> scene.observe());
        scene.record(2540, 145, 250, 460, 550, 760, 930, 1090, 1130, 1220, 1480, 1740, 2000, 2310, 2375, 2510);
    }

    @Override void place(ServerLevel level) {
        listener = level.players().getFirst();
        var gen = new BlockPos(-7, -60, -5);
        level.setBlock(gen, mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState(), 3);
        engine = (mio_icif_diesel_generator) level.getBlockEntity(gen);
        // Only the generator starts with a reserve. All downstream buffers begin empty.
        engine.getEnergyStorage().generateEnergy(978000, false);
        previous = engine.exactEnergy().toDouble();
        for (int x = -6; x <= 10; x++) {
            var at = new BlockPos(x, -60, -5);
            if (x == -2) {
                level.setBlock(at, mio_icif_blocks.TRANSFORMER_MV_HV.get().defaultBlockState()
                    .setValue(DirectionalBlock.FACING, Direction.WEST), 3);
                relay = (IndependentTransformerBlockEntity) level.getBlockEntity(at);
            } else level.setBlock(at, mio_icif_blocks.SUPERCONDUCTING_CABLE.get().defaultBlockState(), 3);
        }
        for (int i = 0; i < SIZE; i++) {
            mills[i] = CycloneScene.place(level, new BlockPos(i + 3, -60, -4));
            mills[i].setHoldSpeed(false);
        }
        for (int x = -14; x <= 15; x++) for (int y = -60; y <= -55; y++)
            if (Math.abs(x) > 1 || y >= -57)
                level.setBlock(new BlockPos(x, y, 7), Blocks.STONE.defaultBlockState(), 3);
        move(-6, 0);
    }

    private void move(double x, double z) {
        listener.teleportTo(listener.serverLevel(), x + .5, -60, z + .5, 180, 0);
    }

    private void gate(boolean open) {
        for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
            listener.serverLevel().setBlock(new BlockPos(x, y, 7), (open ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 3);
    }

    private void feed(int count) {
        for (var mill : mills) {
            if (!mill.getItemHandler().getStackInSlot(0).isEmpty()) { invalid = true; continue; }
            input(mill, 0, new ItemStack(Items.BLAZE_ROD, count));
        }
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> {
                begin("start", t);
                engine.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 1000), EXECUTE);
            }
            case 160 -> { begin("feed", t); feed(FIRST); }
            case 360 -> begin("full", t);
            case 470 -> begin("cross", t);
            case 680 -> begin("idle_load", t);
            case 815 -> {
                for (var mill : mills) {
                    var stack = mill.getItemHandler().extractItem(AdvancedMaceratorBlockEntity.OUTPUT_SLOT, 64, false);
                    if (!stack.is(Items.BLAZE_POWDER)) invalid = true;
                    collected += stack.getCount();
                }
            }
            case 820 -> { begin("refeed", t); feed(SECOND); }
            case 940 -> begin("depart", t);
            case 1010 -> gate(false);
            case 1040 -> begin("outside", t);
            case 1140 -> { begin("return", t); gate(true); }
            case 1240 -> begin("back", t);
            case 1550 -> begin("coast", t);
            case 1740 -> begin("charge", t);
        }
        if (t >= 470 && t <= 550 && t % 2 == 0) move(-6 + (t - 470) * .15, 0);
        if (t >= 860 && t <= 940 && t % 2 == 0) move(6 - (t - 860) * .075, 0);
        if (t >= 940 && t <= 1040 && t % 2 == 0) move(0, (t - 940) * .20);
        if (t >= 1140 && t <= 1240 && t % 2 == 0) move(0, 20 - (t - 1140) * .20);
        if (t >= 1550 && t <= 1710 && t % 2 == 0) move(-6 * (t - 1550) / 160., 0);

        int working = 0, powder = collected;
        double millEU = 0;
        for (var mill : mills) {
            if (mill.isWorking()) working++;
            var out = mill.getOutputItem();
            if (mill.isRemoved() || !out.isEmpty() && !out.is(Items.BLAZE_POWDER)) invalid = true;
            powder += out.getCount();
            millEU += mill.exactEnergy().toDouble();
        }
        if (t > 160 && emptyAt < 0 && powder == FIRST * SIZE * 5 && working == 0) {
            emptyAt = t;
            begin("empty", t);
        }
        if (t > 820 && doneAt < 0 && powder == (FIRST + SECOND) * SIZE * 5 && working == 0) {
            doneAt = t;
            begin("done", t);
        }
        var g = engine.getEngine();
        double stored = engine.exactEnergy().toDouble();
        if (doneAt > 0 && stopAt < 0 && stored >= engine.getEnergyStorage().getCapacity() * .98 && g.lastOutput() == 0) {
            stopAt = t;
            begin("standby", t);
        }
        // Both endpoints are server PRE ticks. Gross export equals generation minus reserve change.
        double sent = previous + g.lastOutput() - stored;
        previous = stored;
        if (sent < -.001 || engine.isRemoved() || relay.isRemoved()) invalid = true;
        generated += g.lastOutput();
        exported += sent;
        window += sent;
        if (t % 5 == 0) {
            LOG.info("[grid_lab] trace tick={} rpm={} generation={} sent={} mills={} powder={} reserve={} rotor={}",
                t, g.rpm(), g.lastOutput(), window / 5, working, powder, stored, mills[0].getRotorSpeed());
            window = 0;
        }
        return new Probe(t, g.rpm(), g.load(), g.lastOutput(), sent, stored, engine.getFuelTank().getFluidAmount(),
            relay.storedEnergy(), millEU, working, powder, mills[0].getRotorSpeed(), generated, exported);
    }

    private void observe() {
        int loops = 0;
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!sound.isLooping() || sound.getVolume() <= .005f) continue;
            String layer = CycloneScene.layer(sound);
            if (layer.equals("machine.loop.diesel") || layer.equals("machine.loop.macerator")) legacy = true;
            if (!layer.isEmpty()) loops++;
        }
        peak = Math.max(peak, loops);
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        int beds = 0;
        boolean grind = false, rotor = false;
        float pitch = 0;
        for (var s : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!s.isLooping() || s.getVolume() <= .005f) continue;
            switch (CycloneScene.layer(s)) {
                case "machine.workshop.combustion" -> pitch = s.getPitch();
                case "grind" -> grind = true;
                case "rotor" -> rotor = true;
                case "ambient" -> beds++;
            }
        }
        LOG.info("[grid_lab] check={} pitch={} grind={} rotor={} beds={} peak={} legacy={}", phase, pitch, grind, rotor, beds, peak, legacy);
        check(!legacy && peak <= MachineSoundManager.MAX_LOOPS, phase + " duplicate or overflow");
        if (p.tick == 145) {
            idleRpm = p.rpm;
            idlePitch = pitch;
            check(p.working == 0 && p.powder == 0 && idlePitch > 0 && p.millEU > 0, "initial charge");
        }
        if (p.tick == 460) {
            highRpm = p.rpm;
            check(p.working == SIZE && grind && p.powder > 0 && p.generation > 65, "full production");
            check(highRpm > idleRpm + 300 && pitch > idlePitch * 1.15, "load not audible at generator");
        }
        if (p.tick == 760)
            check(p.powder == FIRST * SIZE * 5 && p.working == 0 && !grind && rotor && p.rpm < highRpm - 250, "unload");
        if (p.tick == 930) check(p.working == SIZE && p.generation > 55 && grind, "restart under load");
        if (p.tick == 1130) check(beds == 2 && voices.isEmpty() && !grind && !rotor && p.working == SIZE, "two outside beds");
        if (p.tick == 2000 || p.tick == 2310)
            check(p.working == 0 && p.generation > 0 && pitch > 0 && !rotor && !grind
                && Math.abs(p.sent) < .001 && p.stored < 980000, "buffer refill");
        if (p.tick == 2375)
            check(stopAt > 0 && p.generation == 0 && p.rpm > 50 && pitch == 0 && voices.containsKey("casing"), "automatic coast");
        if (p.tick == 2510) {
            check(!invalid && emptyAt > 160 && emptyAt < 820 && doneAt > 820, "two complete batches");
            check(p.working == 0 && p.powder == SIZE * (FIRST + SECOND) * 5 && !rotor && !grind, "wrong total or residual mill");
            double work = SIZE * (FIRST + SECOND) * 480.; // Each rod takes 40 full-speed work ticks at 12 EU/t.
            check(Math.abs(p.totalSent - p.millEU - p.relayEU - work) < .001, "unaccounted energy");
            check(p.totalMade > work && p.fuel > 0 && p.fuel < 900 && p.stored >= 980000, "reserve cutoff");
            check(value(diag, "targets") == 0 && voices.isEmpty() && beds == 0, "automatic standby");
        }
    }
}
