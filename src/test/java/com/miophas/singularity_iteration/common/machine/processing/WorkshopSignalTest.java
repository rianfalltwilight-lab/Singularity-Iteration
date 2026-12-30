// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class WorkshopSignalTest {
    @Test void formerStopsWithoutWaitingForTheLampAndFlushesShortEdges() {
        var signal = new WorkshopSignal.Former(true);
        assertFalse(signal.update(0, false));
        assertTrue(signal.update(1, false));
        assertTrue(signal.update(50, true));
        assertFalse(signal.update(51, false));
        assertTrue(signal.update(55, false));
        assertFalse(signal.forming());
        for (int i = 56; i < 500; i++) assertFalse(signal.update(i, false));
    }

    private static CompoundTag write(WorkshopSignal source, StateIO.Pass pass) {
        var tag = new CompoundTag();
        source.state(new StateIO(pass, tag, null));
        return tag;
    }

    private static void receive(WorkshopSignal observer, CompoundTag tag) {
        observer.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
    }

    @Test void onlyObserversSeeTheSampleAndOldServersHaveNoMarker() {
        var press = new WorkshopSignal.Press();
        var client = new WorkshopSignal.Press();
        assertFalse(press.update(10, true, false, 10000, 20000));
        assertTrue(write(press, StateIO.Pass.SAVE).isEmpty());
        var tag = write(press, StateIO.Pass.SEND);
        assertEquals(1, tag.size());
        receive(client, tag);
        assertTrue(client.known() && client.pressing());
        assertEquals(.5, client.pressure());
        var legacy = new CompoundTag();
        legacy.putBoolean("is_working", true);
        receive(client, legacy);
        assertFalse(client.known() || client.pressing() || client.pumping());
        assertEquals(0, client.strokes());
    }

    @Test void optionalWireRoundTripsAndRejectsReplacedMachines() {
        var original = new WorkshopSignal.Press(true);
        original.update(0, true, false, 5000, 20000);
        original.completed(2);
        assertTrue(original.update(1, true, false, 5000, 20000));
        var packet = original.delta(new BlockPos(-300, -60, 72));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            WorkshopSignalPacket.CODEC.encode(buffer, packet);
            assertEquals(17, buffer.readableBytes());
            var wire = WorkshopSignalPacket.CODEC.decode(buffer);
            assertEquals(packet, wire);
            assertEquals(0, buffer.readableBytes());
            assertFalse(new WorkshopSignal.Press().receiveDelta(wire));
            assertFalse(new WorkshopSignal.Thermal().receiveDelta(wire));
            var client = new WorkshopSignal.Press(true);
            assertTrue(client.receiveDelta(wire));
            assertEquals(2, client.strokes());
            assertTrue(client.pressing());
            assertEquals(.25, client.pressure());
            assertFalse(client.receiveDelta(new WorkshopSignalPacket(wire.pos(), wire.kind(), -1)));
            assertEquals(2, client.strokes());
            assertTrue(write(client, StateIO.Pass.SAVE).isEmpty());
        } finally {
            buffer.release();
        }
    }

    @Test void chargingWithoutEnergyFlowIsSilentAndARealStrokeCanFinishUnpowered() {
        var press = new WorkshopSignal.Press();
        var client = new WorkshopSignal.Press();
        int updates = 0;
        for (int tick = 0; tick <= 600; tick++) {
            long stored = tick < 10 ? 1000 : tick < 30 ? 1100 : 800;
            if (tick == 40) press.completed(1);
            if (press.update(tick, tick >= 30 && tick < 40, tick < 30, stored, 20000)) {
                updates++;
                assertTrue(client.receiveDelta(press.delta(BlockPos.ZERO)));
            }
            if (tick == 9) assertFalse(client.pumping() || client.pressing());
            if (tick == 10 || tick == 14) assertTrue(client.pumping() && !client.pressing());
            if (tick == 15) assertFalse(client.pumping() || client.pressing());
            if (tick == 30) assertTrue(client.pressing() && !client.pumping());
            if (tick == 40) assertTrue(client.pressing());
        }
        assertEquals(6, updates);
        assertEquals(1, client.strokes());
        assertFalse(client.pressing() || client.pumping());
    }

    @Test void parallelBatchesAreCountedExactlyWithoutPerOperationPackets() {
        var press = new WorkshopSignal.Press();
        var client = new WorkshopSignal.Press();
        int updates = 0;
        for (int tick = 0; tick < 400; tick++) {
            if (tick < 200) press.completed(64);
            if (press.update(tick, false, false, 0, 1)) {
                updates++;
                assertTrue(client.receiveDelta(press.delta(BlockPos.ZERO)));
            }
            if (tick == 150) {
                var joining = new WorkshopSignal.Press();
                receive(joining, write(press, StateIO.Pass.SEND));
                assertEquals(151 * 64, joining.strokes());
            }
        }
        assertTrue(updates <= 22);
        assertEquals(200 * 64, client.strokes());
        assertEquals(0, client.pressure());
        assertFalse(client.pressing());
    }

    @Test void aReversedEdgeStillCorrectsObserversWhoEnteredDuringCoalescing() {
        var press = new WorkshopSignal.Press();
        var client = new WorkshopSignal.Press();
        assertFalse(press.update(0, false, false, 0, 1));
        assertTrue(press.update(1, false, false, 0, 1));
        assertFalse(press.update(2, true, false, 0, 1));
        receive(client, write(press, StateIO.Pass.SEND));
        assertTrue(client.pressing());
        for (int i = 3; i < 6; i++) assertFalse(press.update(i, false, false, 0, 1));
        assertTrue(press.update(6, false, false, 0, 1));
        assertTrue(client.receiveDelta(press.delta(BlockPos.ZERO)));
        assertFalse(client.pressing());
    }

    @Test void thermalRotorAndHeaterCanOverlapThenCoastWhileHeatHolds() {
        var centrifuge = new WorkshopSignal.Thermal();
        var client = new WorkshopSignal.Thermal();
        int updates = 0;
        long base = (1L << 35) - 350;
        int before = 0;
        for (int t = 0; t < 3000; t++) {
            long now = base + t;
            boolean processing = t >= 25 && t < 500;
            int heat = Math.max(0, Math.min(500, t + 1) * 4 - 2 * Math.max(0, t - 799));
            double speed = Math.clamp(Math.min((t - 24) * .005, 1 - (t - 499) * .0025), 0, 1);
            if (centrifuge.update(now, speed, processing, before, heat)) {
                updates++;
                assertTrue(client.receiveDelta(centrifuge.delta(BlockPos.ZERO)));
            }
            if (t > 0) {
                assertEquals(heat > before, client.heating());
                assertEquals(processing, client.processing());
                assertEquals(heat / 5000d, client.heat(now), .00001);
                assertEquals(speed, client.speed(now), .00001);
            }
            before = heat;
        }
        assertEquals(5, updates);
        assertTrue(write(centrifuge, StateIO.Pass.SAVE).isEmpty());
        receive(client, new CompoundTag());
        assertFalse(client.known());
        assertEquals(0, client.speed(base));
        assertEquals(0, client.heat(base));
    }

    @Test void aLongPauseAndAClockResetRebaseBothThermalReadings() {
        var centrifuge = new WorkshopSignal.Thermal();
        var client = new WorkshopSignal.Thermal();
        assertFalse(centrifuge.update(100, .3, true, 1100, 1104));
        assertTrue(centrifuge.update(101, .305, true, 1104, 1108));
        assertTrue(centrifuge.update(1000, .31, true, 1108, 1112));
        assertTrue(client.receiveDelta(centrifuge.delta(BlockPos.ZERO)));
        assertEquals(.31, client.speed(1000), .00001);
        assertEquals(1112d / 5000, client.heat(1000), .00001);
        assertTrue(centrifuge.update(3, .315, true, 1112, 1116));
        assertTrue(client.receiveDelta(centrifuge.delta(BlockPos.ZERO)));
        assertEquals(.315, client.speed(3), .00001);
        assertEquals(1116d / 5000, client.heat(3), .00001);
    }
}
