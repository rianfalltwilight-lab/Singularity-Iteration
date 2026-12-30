// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static com.miophas.singularity_iteration.common.client.dev.AcousticLabScene.value;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.machine.processing.WorkshopSignal.Governed;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Controlled electrical loads on real generator sets. The fixture never changes the engine or plays sounds. */
final class EngineLabScene extends ProductionScene<EngineLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/engine_lab");
    private static final BlockPos AT = new BlockPos(0, -60, -5), LEFT = AT.west(4), RIGHT = AT.east(4);
    private ServerPlayer listener;
    private Governed diesel, basic, advanced;
    private boolean legacy;
    private int peak;
    private float coldPitch;

    record Probe(int tick, double z, long draw, long stored, int fuel, double rpm, double load, double output,
                 double coolant, double basicOutput, double advancedOutput, int syncs) {}

    private EngineLabScene() { super("engine_lab"); }

    static void run() {
        var scene = new EngineLabScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> scene.observe());
        scene.record(1860, -10, 110, 278, 385, 520, 735, 938, 995, 1150, 1315, 1450, 1625, 1845);
    }

    @Override void place(ServerLevel level) {
        listener = level.players().getFirst();
        diesel = install(level, AT, mio_icif_blocks.DIESEL_GENERATOR.get());
        basic = install(level, LEFT, mio_icif_blocks.SEMIFLUID_GENERATOR.get());
        advanced = install(level, RIGHT, mio_icif_blocks.ADVANCED_SEMIFLUID_GENERATOR.get());
        for (int x = -8; x <= 8; x++) for (int y = -60; y <= -56; y++)
            if (Math.abs(x) > 1 || y >= -57)
                level.setBlock(new BlockPos(x, y, 7), Blocks.STONE.defaultBlockState(), 3);
    }

    private static Governed install(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), 3);
        var machine = (Governed) level.getBlockEntity(pos);
        var store = machine.getEnergyStorage();
        // Match the listening test's 88% initial reserve. The governor then sees only real withdrawals.
        store.generateEnergy(store.getCapacity() * 88 / 100, false);
        return machine;
    }

    private static void fill(Governed machine) {
        machine.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 1000), EXECUTE);
    }

    private void gate(Block block) {
        for (int x = -1; x <= 1; x++) for (int y = -60; y <= -58; y++)
            listener.serverLevel().setBlock(new BlockPos(x, y, 7), block.defaultBlockState(), 3);
    }

    private void move(double distance) {
        listener.teleportTo(listener.serverLevel(), .5, -60, distance - 4.5, 180, 0);
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> { begin("cold", t); fill(diesel); }
            case 120 -> begin("heavy", t);
            case 300 -> begin("unload", t);
            case 395 -> begin("reload", t);
            case 545 -> begin("depart", t);
            case 605 -> gate(Blocks.STONE);
            case 645 -> begin("outside", t);
            case 775 -> { begin("return", t); gate(Blocks.AIR); }
            case 875 -> begin("home", t);
            case 965 -> { begin("cut", t); diesel.getFuelTank().drain(Integer.MAX_VALUE, EXECUTE); }
            case 1125 -> begin("rest", t);
            case 1200 -> { begin("refuel", t); fill(diesel); }
            case 1340 -> { begin("semifluid", t); fill(basic); }
            case 1480 -> { begin("advanced", t); fill(advanced); }
            case 1660 -> {
                begin("shutdown", t);
                for (var machine : new Governed[]{diesel, basic, advanced})
                    machine.getFuelTank().drain(Integer.MAX_VALUE, EXECUTE);
            }
            case 1840 -> begin("quiet", t);
        }
        if (t >= 545 && t <= 645 && t % 2 != 0) move(5 + (t - 545) / 5.);
        if (t >= 775 && t <= 875 && t % 2 != 0) move(25 - (t - 775) / 5.);
        long demand = t < 0 ? 0 : t < 120 ? 12 : t < 300 ? 115 : t < 395 ? 20 : t < 965 ? 90
            : t < 1200 ? 0 : t < 1660 ? 70 : 0;
        var store = diesel.getEnergyStorage();
        long draw = store.useEnergy(demand, false);
        if (t >= 1340 && t < 1660) basic.getEnergyStorage().useEnergy(20, false);
        if (t >= 1480 && t < 1660) advanced.getEnergyStorage().useEnergy(32, false);
        var g = diesel.getEngine();
        if (t >= 0 && t % 5 == 0)
            LOG.info("[engine_lab] trace tick={} rpm={} load={} output={} coolant={}",
                t, g.rpm(), g.load(), g.lastOutput(), g.coolant());
        return new Probe(t, listener.getZ(), draw, store.getAmount(), diesel.getFuelTank().getFluidAmount(),
            g.rpm(), g.load(), g.lastOutput(), g.coolant(), basic.getEngine().lastOutput(),
            advanced.getEngine().lastOutput(), diesel.acousticEngine().syncCount());
    }

    /** Observe actual OpenAL instances even between the scripted checkpoints. */
    private void observe() {
        int loops = 0;
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!sound.isLooping() || sound.getVolume() <= .005f) continue;
            String name = CycloneScene.layer(sound);
            if ("machine.loop.diesel".equals(name)) legacy = true;
            if (!name.isEmpty()) loops++;
        }
        peak = Math.max(peak, loops);
    }

    private void synced(BlockPos pos, boolean generating, String phase) {
        var be = Minecraft.getInstance().level.getBlockEntity(pos);
        check(be instanceof Governed g && g.acousticEngine().known()
            && (g.acousticEngine().output() > 0) == generating, phase + " sync at " + pos);
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        boolean stopped = phase.equals("idle") || phase.equals("rest") || phase.equals("quiet");
        boolean coast = phase.equals("cut");
        boolean outside = phase.equals("outside");
        boolean extra = phase.equals("semifluid") || phase.equals("advanced");
        boolean both = phase.equals("advanced");
        float pitch = 0;
        boolean ambient = false;
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            if (!sound.isLooping() || sound.getVolume() <= .005f) continue;
            switch (CycloneScene.layer(sound)) {
                case "ambient" -> ambient = true;
                case "machine.workshop.combustion" -> pitch = sound.getPitch();
            }
        }
        LOG.info("[engine_lab] check={} pitch={} ambient={} legacy={} peakLoops={}", phase, pitch, ambient, legacy, peak);
        check(!legacy && peak <= MachineSoundManager.MAX_LOOPS, phase + " duplicated or over budget");
        synced(AT, !stopped && !coast, phase);
        synced(LEFT, extra, phase);
        synced(RIGHT, both, phase);
        check((p.basicOutput > 0) == extra && (p.advancedOutput > 0) == both, phase + " auxiliaries");
        if (stopped) {
            check(p.output == 0 && p.rpm < 8 && value(diag, "targets") == 0 && voices.isEmpty() && !ambient,
                phase + " leaked loop");
            if (phase.equals("quiet")) check(p.syncs > 5 && p.syncs < 200, "diesel sync count");
            return;
        }
        if (coast) {
            check(p.output == 0 && p.fuel == 0 && p.rpm > 100 && voices.containsKey("casing")
                && !voices.containsKey("combustion"), "fuel cut did not separate shaft and ignition");
            return;
        }
        check(p.draw > 0 && p.output > 0 && p.fuel > 0 && p.fuel < 1000, phase + " fuel or output");
        if (outside) {
            check(Math.abs(p.z - 20.5) < .1 && ambient && voices.isEmpty() && value(diag, "targets") == 1,
                "expected one distant bed");
            return;
        }
        check(Math.abs(p.z - .5) < .1 && voices.containsKey("casing") && voices.containsKey("fan")
            && pitch > 0, phase + " missing engine layers");
        switch (phase) {
            case "cold" -> {
                coldPitch = pitch;
                check(p.coolant < 50 && p.load < .25 && p.rpm > 800, "cold idle");
            }
            case "heavy" -> check(p.output > 100 && p.rpm > 1600 && pitch > coldPitch * 1.2, "load response");
            case "unload" -> check(p.output < 40 && p.rpm < 1300, "load release");
            case "reload", "home" -> check(p.output > 75 && p.coolant > 70, phase + " warm load");
            case "refuel" -> check(p.output > 50, "restart");
        }
    }
}
