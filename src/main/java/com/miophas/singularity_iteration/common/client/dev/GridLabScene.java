// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrades;
import com.miophas.singularity_iteration.common.machine.generator.KineticGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Two independent lines and a hand crank. A setting, a blocked stack and an unaccepted turn must all be silent. */
final class GridLabScene extends ProductionScene<GridLabScene.Probe> {
    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/grid_actions");
    private static final BlockPos GRID = new BlockPos(-3, -60, -4);
    private static final BlockPos BUFFER = new BlockPos(3, -60, -4);
    private static final BlockPos CRANK = new BlockPos(0, -60, -2);
    private final Set<SoundInstance> turns = Collections.newSetFromMap(new IdentityHashMap<>());
    private ServerPlayer player;
    private mio_icif_diesel_generator source;
    private IndependentTransformerBlockEntity relay;
    private AdvancedMaceratorBlockEntity sink;
    private mio_icif_item_buffer_elc buffer;
    private KineticGeneratorBlockEntity converter;
    private Container barrel;
    private double reserve, previous;
    private long drawn, handEU, handKU;
    private int loaded, delivered;
    private boolean connected, invalid;

    record Probe(int tick, double load, double sent, double totalSent, long drawn, double reserveEU,
                 int delivered, int moved, boolean motor, long handKU, long handEU, boolean invalid) {}

    private GridLabScene() { super("grid_actions"); }

    static void run() {
        var scene = new GridLabScene();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> scene.observeTurns());
        scene.record(740, 42, 130, 170, 234, 328, 405, 483, 577, 621, 651, 682, 728);
    }

    @Override void place(ServerLevel level) {
        player = level.players().getFirst();
        // Only the source is precharged. No diesel combustion can mask the transformer.
        level.setBlock(GRID.west(2), mio_icif_blocks.DIESEL_GENERATOR.get().defaultBlockState(), 3);
        source = (mio_icif_diesel_generator) level.getBlockEntity(GRID.west(2));
        source.getEnergyStorage().generateEnergy(200000, false);
        previous = reserve = source.exactEnergy().toDouble();
        level.setBlock(GRID, mio_icif_blocks.TRANSFORMER_MV_HV.get().defaultBlockState()
            .setValue(DirectionalBlock.FACING, Direction.WEST), 3);
        relay = (IndependentTransformerBlockEntity) level.getBlockEntity(GRID);
        relay.setSavedMode(0); // The step-up indicator is on even though no cable is attached.
        sink = CycloneScene.place(level, GRID.east(2));
        level.setBlock(BUFFER, mio_icif_blocks.ITEM_BUFFER_ELC.get().defaultBlockState(), 3);
        buffer = (mio_icif_item_buffer_elc) level.getBlockEntity(BUFFER);
        buffer.getItemHandler().setStackInSlot(mio_icif_item_buffer_elc.UPGRADE_SLOT_1,
            new ItemStack(mio_icif_upgrades.EJECTOR_UPGRADE.get()));
        load(60);
        level.setBlock(CRANK, mio_icif_blocks.MANUAL_KINETIC_GENERATOR.get().defaultBlockState(), 3);
    }

    private void wire(boolean close) {
        var level = player.serverLevel();
        var cable = close ? mio_icif_blocks.SUPERCONDUCTING_CABLE.get().defaultBlockState() : Blocks.AIR.defaultBlockState();
        if (close) relay.setSavedMode(1);
        level.setBlock(GRID.east(), cable, 3);
        level.setBlock(GRID.west(), cable, 3);
        if (!close) relay.setSavedMode(0);
        connected = close;
    }

    private void load(int count) {
        var rejected = buffer.getItemHandler().insertItem(0, new ItemStack(Items.COAL, count), false);
        if (!rejected.isEmpty()) invalid = true;
        loaded += count - rejected.getCount();
    }

    private void turn() {
        var level = player.serverLevel();
        var hit = new BlockHitResult(CRANK.getCenter(), Direction.SOUTH, CRANK, false);
        long before = converter == null ? 0 : converter.getKineticStorage().getKineticStored();
        level.getBlockState(CRANK).useWithoutItem(level, player, hit);
        if (converter != null) {
            long accepted = converter.getKineticStorage().getKineticStored() - before;
            if (accepted != 400) invalid = true;
            handKU += accepted;
        }
    }

    @Override Probe step(int t) {
        var level = player.serverLevel();
        switch (t) {
            case 0 -> { begin("blocked", t); turn(); }
            case 60 -> { begin("feed", t); wire(true); }
            case 180 -> {
                begin("both", t);
                level.setBlock(BUFFER.east(), Blocks.BARREL.defaultBlockState(), 3);
                barrel = (Container) level.getBlockEntity(BUFFER.east());
            }
            case 240 -> load(60);
            case 260 -> { begin("servo", t); wire(false); }
            case 300 -> load(50);
            case 350 -> begin("empty", t);
            case 420 -> { begin("resume", t); load(50); wire(true); }
            case 470 -> load(50);
            case 520 -> { begin("rest", t); wire(false); }
            case 585 -> {
                level.setBlock(CRANK.north(), mio_icif_blocks.KINETIC_GENERATOR.get().defaultBlockState()
                    .setValue(DirectionalBlock.FACING, Direction.SOUTH), 3);
                converter = (KineticGeneratorBlockEntity) level.getBlockEntity(CRANK.north());
            }
            case 600 -> { begin("crank", t); turn(); }
            case 630, 660 -> turn();
            case 690 -> begin("quiet", t);
        }

        // A metered test load at the far end. All delivered energy crosses both wires and the transformer.
        if (connected) drawn += sink.getEnergyStorage().useEnergy(96, false);
        if (converter != null) handEU += converter.getEnergyStorage().useEnergy(100, false);
        double remaining = source.exactEnergy().toDouble();
        double sent = previous - remaining;
        previous = remaining;
        int count = barrel == null ? 0 : barrel.countItem(Items.COAL);
        int moved = count - delivered;
        delivered = count;
        double ratio = relay.throughputRatio();
        boolean motor = buffer.acousticActivity() > 0;
        if (source.isRemoved() || relay.isRemoved() || sink.isRemoved() || buffer.isRemoved()
                || sent < -.001 || drawn > reserve - remaining + .001 || ratio < 0 || ratio > 1
                || moved < 0 || moved > 1 || delivered + buffer.getItemHandler().getStackInSlot(0).getCount() != loaded
                || handEU * 4 > handKU) invalid = true;
        if (t >= 0 && t % 5 == 0)
            LOG.info("[grid_actions] trace tick={} load={} sent={} drawn={} moved={} delivered={} motor={} ku={} eu={}",
                t, ratio, sent, drawn, moved, count, motor ? 1 : 0, handKU, handEU);
        return new Probe(t, ratio, sent, reserve - remaining, drawn, remaining, count, moved, motor, handKU, handEU, invalid);
    }

    private void observeTurns() {
        for (var sound : Minecraft.getInstance().getSoundManager().soundEngine.instanceToChannel.keySet())
            if (!sound.isLooping() && sound.getVolume() > .005f
                    && sound.getLocation().toString().equals("mio_icif:machine.workshop.crank") && turns.add(sound))
                LOG.info("[grid_actions] crank={} gain={}", turns.size(), sound.getVolume());
    }

    @Override void verify(String phase, Probe s, String diag, Map<String, Float> voices) {
        var mc = Minecraft.getInstance();
        Map<String, Integer> loops = new TreeMap<>();
        for (var sound : mc.getSoundManager().soundEngine.instanceToChannel.keySet()) {
            var id = sound.getLocation();
            if (sound.isLooping() && sound.getVolume() > .005f && id.getNamespace().equals("mio_icif")
                    && id.getPath().startsWith("machine."))
                loops.merge(id.getPath(), 1, Integer::sum);
        }
        LOG.info("[grid_actions] check={} tick={} loops={} turns={}", phase, s.tick, loops, turns.size());
        String at = phase + "@" + s.tick;
        boolean power = phase.equals("feed") || phase.equals("both") || phase.equals("resume");
        boolean shipping = phase.equals("servo") || phase.equals("both") || phase.equals("resume");
        check(!s.invalid && (s.load > 0) == power && (power ? s.drawn > 0 : s.sent == 0), at + " electrical transfer");
        check(s.motor == shipping && s.moved == (shipping ? 1 : 0), at + " item transfer");
        check(mc.level.getBlockEntity(GRID) instanceof IndependentTransformerBlockEntity grid
            && (grid.throughputRatio() > 0) == power, at + " client transformer");
        check(mc.level.getBlockEntity(BUFFER) instanceof mio_icif_item_buffer_elc store
            && (store.acousticActivity() > 0) == shipping, at + " client buffer");
        check(loops.getOrDefault("machine.loop.transformer", 0) == (power ? 1 : 0), at + " transformer loop");
        check(loops.getOrDefault("machine.workshop.belt", 0) == (shipping ? 1 : 0), at + " servo loop");
        if (!power && !shipping && !phase.equals("crank")) check(loops.isEmpty(), at + " ghost loop");
        int expected = s.tick < 600 ? 0 : s.tick < 630 ? 1 : s.tick < 660 ? 2 : 3;
        check(turns.size() == expected && s.handKU == 400 * expected && s.handEU == 100 * expected, at + " crank");
        if (phase.equals("quiet"))
            check(s.delivered == 270 && s.drawn > 0 && s.totalSent >= s.drawn && s.reserveEU > 0, at + " final totals");
    }
}
