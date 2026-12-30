// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.LoggerFactory;

/** Precharged diesel, real step-down path, one real process and two metered loads on the secondary. */
final class PowerScene extends ProductionScene<PowerScene.Probe> {
    private static final BlockPos AT = new BlockPos(0, -60, -4);
    private ServerLevel world;
    private mio_icif_diesel_generator gen;
    private IndependentTransformerBlockEntity relay;
    private AdvancedMaceratorBlockEntity mill, a, b;
    private int products, before;
    private double last, generated, spent;
    private long metered;
    private boolean invalid;

    record Probe(int tick, long request, long draw, double eu, double output, double rpm, double balance,
        double band, boolean grinding, int products, int trips, long metered, int syncs, boolean invalid) {}
    private PowerScene() { super("power"); }
    static void run() {
        new PowerScene().record(1930, -12, 83, 258, 410, 589, 650, 992, 1230, 1330, 1530, 1910);
    }

    @Override void place(ServerLevel level) {
        world = level;
        level.setBlock(AT.west(2), mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState(), 3);
        gen = (mio_icif_diesel_generator) level.getBlockEntity(AT.west(2));
        gen.getEnergyStorage().generateEnergy(18000, false);
        last = gen.exactEnergy().toDouble();
        level.setBlock(AT, mio_icif_blocks.TRANSFORMER_MV_HV.get().defaultBlockState()
            .setValue(DirectionalBlock.FACING, Direction.WEST), 3);
        relay = (IndependentTransformerBlockEntity)level.getBlockEntity(AT);
        relay.setSavedMode(1);
        mill = CycloneScene.place(level, AT.east(2));
        a = CycloneScene.place(level, AT.east().north());
        b = CycloneScene.place(level, AT.east().south());
    }

    private void wire(boolean connected) {
        var state = connected ? mio_icif_blocks.SUPERCONDUCTING_CABLE.get().defaultBlockState() : Blocks.AIR.defaultBlockState();
        world.setBlock(AT.west(), state, 3);
        world.setBlock(AT.east(), state, 3);
    }

    private void fill() { gen.getFuelTank().fill(new FluidStack(mio_icif_fluids.DIESELOIL.get(), 1000), EXECUTE); }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> { begin("reserve", t); wire(true); CycloneScene.feed(mill, true); }
            case 100 -> { begin("start", t); fill(); }
            case 300 -> begin("heavy", t);
            case 470 -> begin("refill", t);
            case 620 -> { begin("cut", t); gen.getFuelTank().drain(Integer.MAX_VALUE, EXECUTE); }
            case 950 -> begin("starved", t);
            case 1060 -> { begin("return", t); fill(); }
            case 1280 -> { begin("open", t); wire(false); }
            case 1350 -> { begin("stop", t); gen.getFuelTank().drain(Integer.MAX_VALUE, EXECUTE); }
            case 1870 -> begin("quiet", t);
        }
        long each = t < 0 ? 0 : t < 300 ? 24 : t < 470 ? 101 : t < 620 ? 0 : t < 950 ? 100
            : t < 1060 ? 0 : t < 1280 ? 30 : 0;
        long draw = a.getEnergyStorage().useEnergy(each, false) + b.getEnergyStorage().useEnergy(each, false);
        metered += draw;
        products += mill.getItemHandler().extractItem(mill.outputSlot(), 64, false).getCount();
        double eu = gen.exactEnergy().toDouble();
        var engine = gen.getEngine();
        generated += engine.lastOutput();
        spent += last + engine.lastOutput() - eu;
        if ((t >= 1910 && mill.getRotorSpeed() != 0) || eu < 0 || eu > 1000000 || draw > 2*each || metered > spent + 4
                || Math.abs(18000 + generated - spent - eu) > 1 || gen.isRemoved() || relay.isRemoved()) invalid = true;
        last = eu;
        var sample = new Probe(t, each*2, draw, eu, engine.lastOutput(), engine.rpm(), gen.acousticEngine().discharge(),
            relay.throughputRatio(), mill.isWorking(), products, mill.acousticTripCount(), metered,
            gen.acousticEngine().syncCount(), invalid);
        if (t >= 0 && t % 5 == 0) LoggerFactory.getLogger("mio_icif/power").info("[power] trace={}", sample);
        return sample;
    }

    @Override void verify(String phase, Probe p, String diag, Map<String,Float> voices) {
        var mc = Minecraft.getInstance();
        var source = (mio_icif_diesel_generator)mc.level.getBlockEntity(AT.west(2));
        var relayClient = (IndependentTransformerBlockEntity)mc.level.getBlockEntity(AT);
        double trend = source.acousticEngine().discharge();
        boolean transformer = mc.getSoundManager().soundEngine.instanceToChannel.keySet().stream()
            .anyMatch(s -> s.getLocation().getPath().equals("machine.loop.transformer") && s.getVolume() > .005f);
        boolean fire = voices.containsKey("combustion");
        LoggerFactory.getLogger("mio_icif/power").info("[power] check={} trend={} relay={} transformer={}",
            phase, trend, relayClient.throughputRatio(), transformer);
        check(!p.invalid && p.band >= 0 && p.band <= 1, phase + " metering");
        check(fire == (p.output > 0), phase + " actual generation");
        switch (phase) {
            case "idle", "quiet" -> check(p.rpm < 8 && p.band == 0 && !transformer && voices.isEmpty()
                && !p.grinding && AcousticLabScene.value(diag, "targets") == 0
                && ("idle".equals(phase) || heardPath("machine.macerator.contactor") == 2), phase + " ghost power or missing trips");
            case "reserve" -> check(p.draw == p.request && p.eu < 18000 && p.output == 0 && p.grinding
                && transformer && !voices.containsKey("casing"), "stored power");
            case "start" -> check(p.output > 0 && p.products > 0 && p.grinding && transformer, "generation");
            case "heavy" -> check(p.draw == p.request && p.output > 100 && trend > .2 && transformer, "take load");
            case "refill" -> check(p.output > 0 && trend < -.12 && p.grinding, "top up");
            case "cut" -> check(p.output == 0 && p.eu > 100 && p.draw > 0 && transformer && p.grinding, "buffer bridge");
            case "starved" -> {
                before = p.products;
                check(!p.grinding && p.output == 0 && p.trips > 0 && !transformer, "interruption");
            }
            case "return" -> check(p.grinding && p.products > before && p.output > 0 && transformer, "recovery");
            case "open" -> check(p.output > 0 && !transformer && p.band == 0, "isolated source");
            case "stop" -> check(!p.grinding && p.output == 0 && !transformer && p.syncs < 190, "shutdown");
        }
    }
}
