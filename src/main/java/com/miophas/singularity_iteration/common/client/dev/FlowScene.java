// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_fluid;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.LoggerFactory;

final class FlowScene extends ProductionScene<FlowScene.Probe> {
    record Probe(int tick, int water, int lava, int pipe, int other, int delivered, int hot,
                 int drain, int outlet, int supplied, int removed, int packets, boolean invalid) {}
    private record Line(mio_icif_pipe_fluid pipe, mio_icif_tank_entity tank) {
        int store() { return tank.getFluidTank().getFluidAmount(); }
        int feed(int mb, boolean hot) {
            return pipe.getFluidHandlerCapability(Direction.SOUTH).fill(new FluidStack(hot ? Fluids.LAVA : Fluids.WATER, mb), EXECUTE);
        }
        int draw(int mb) { return tank.getFluidTank().drain(mb, EXECUTE).getAmount(); }
        int packets() { return pipe.acousticFlow() == null ? 0 : pipe.acousticFlow().syncCount(); }
    }
    private Line left, right;
    private int supplied, removed, cold, hot;
    private boolean invalid;
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("mio_icif/flow");
    private FlowScene() { super("flow"); }

    static void run() {
        new FlowScene().record(1390, -10, 140, 290, 450, 550, 661, 780, 946, 966, 1190, 1370);
    }

    private static Line line(ServerLevel level, int x) {
        var at = new BlockPos(x, -60, -3);
        level.setBlock(at.north(), mio_icif_blocks.BRONZE_TANK.get().defaultBlockState(), 3);
        level.setBlock(at, mio_icif_blocks.FLUID_PIPE_BRONZE.get().defaultBlockState(), 3);
        var p = (mio_icif_pipe_fluid)level.getBlockEntity(at);
        p.unblockDirection(Direction.NORTH);
        p.unblockDirection(Direction.SOUTH);
        return new Line(p, (mio_icif_tank_entity)level.getBlockEntity(at.north()));
    }
    @Override void place(ServerLevel level) {
        left = line(level, -4);
        right = line(level, 4);
    }

    @Override Probe step(int t) {
        switch (t) {
            case 0 -> begin("trickle", t);
            case 200 -> begin("rush", t);
            case 360 -> begin("full", t);
            case 480 -> begin("resume", t);
            case 600 -> begin("drain", t);
            case 720 -> begin("lava", t);
            case 920 -> begin("rest", t);
            case 1060 -> begin("cross", t);
            case 1260 -> begin("quiet", t);
        }
        int a = left.store(), b = right.store();
        int delivered = a - cold, warm = b - hot;
        if (t >= 0 && t < 400) supplied += left.feed(t < 200 ? 16 : 80, false);
        if (t >= 480 && t < 600) supplied += left.feed(80, false);
        if (t >= 720 && t < 920) supplied += right.feed(80, true);
        if (t >= 1060 && t < 1260) supplied += left.feed(48, false);
        int drain = t >= 480 && t < 720 ? left.draw(t < 600 ? 80 : 120) : 0;
        int outlet = t >= 1060 && t < 1260 ? right.draw(80) : 0;
        removed += drain + outlet;
        cold = left.store();
        hot = right.store();
        int pipe = left.pipe.getFluidAmount(), other = right.pipe.getFluidAmount();
        if (supplied != removed + cold + hot + pipe + other || delivered < 0 || warm < 0) invalid = true;
        var p = new Probe(t, cold, hot, pipe, other, delivered, warm, drain, outlet, supplied, removed,
            left.packets() + right.packets(), invalid);
        if (t % 5 == 0) LOG.info("[flow] trace={}", p);
        return p;
    }

    @Override void verify(String phase, Probe p, String diag, Map<String, Float> voices) {
        check(!p.invalid, "mass " + phase);
        var live = new java.util.TreeMap<String, Float>();
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (id.getNamespace().equals("mio_icif") && id.getPath().startsWith("machine.loop.") && sound.getVolume() > .005f)
                live.put(id.getPath().substring(13), sound.getPitch());
        }
        LOG.info("[flow] live={} at={}", live, phase);
        boolean pipe = live.containsKey("pipe_flow"), fill = live.containsKey("tank_fill"), drain = live.containsKey("tank_drain");
        boolean ok = switch (phase) {
            case "trickle", "rush" -> pipe && fill && p.delivered > 0;
            case "full" -> live.isEmpty() && p.water == 16000 && p.pipe > 0;
            case "resume" -> pipe && !fill && !drain && p.delivered == 80;
            case "drain" -> !pipe && drain && p.drain > 0;
            case "lava" -> pipe && fill && p.hot == 80 && right.pipe.acousticFlow().medium() == 2;
            // The liquid snapshot spans two scans before the engine fades the voice.
            // The settled sample must be silent. No pipe or drain during the release.
            case "rest" -> p.hot == 0 && p.lava == 16000 && !pipe && !drain
                && (p.tick < 960 ? live.size() == (fill ? 1 : 0) : live.isEmpty());
            case "cross" -> pipe && fill && drain && p.outlet > 0;
            case "quiet" -> live.isEmpty() && p.packets > 0 && p.packets < 40 && p.lava == 0;
            default -> live.isEmpty();
        };
        check(ok, phase + " " + live);
    }
}
