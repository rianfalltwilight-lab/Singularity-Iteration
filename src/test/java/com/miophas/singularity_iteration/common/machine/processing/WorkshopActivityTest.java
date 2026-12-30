// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class WorkshopActivityTest {
    @Test void onlyCommittedMovesOpenOneContinuousMotorEnvelope() {
        for (byte kind : new byte[]{ WorkshopActivity.SORTER, WorkshopActivity.BUFFER, WorkshopActivity.DISTRIBUTOR,
            WorkshopActivity.FLUID, WorkshopActivity.WEIGHTED_FLUID, WorkshopActivity.REGULATOR }) {
            var server = new WorkshopActivity(kind);
            var client = new WorkshopActivity(kind);
            WorkshopActivity.Source listener = () -> client;
            int packets = 0;
            for (int tick = 0; tick < 240; tick++) {
                server.moved(tick >= 40 && tick <= 100 && tick % 10 == 0 ? 3 : 0);
                if (server.update(tick, false)) {
                    packets++;
                    listener.acceptAcousticSample(server.delta(BlockPos.ZERO));
                }
                assertEquals(tick >= 41 && tick < 112 ? 1d : 0d, listener.acousticActivity());
            }
            assertEquals(2, packets);
        }
    }

    @Test void meteredValveIsContinuousAcrossOneSecondTransfers() {
        var valve = new WorkshopActivity(WorkshopActivity.REGULATOR);
        int packets = 0;
        for (int tick = 0; tick < 150; tick++) {
            if (tick % 20 == 0) valve.moved(tick < 100 ? 25 : 0, 20);
            if (valve.update(tick, false)) packets++;
            assertEquals(tick < 100 ? 1 : 0, valve.sample());
        }
        assertEquals(2, packets);
    }

    @Test void aNewObserverGetsBrewStateButNeitherTheSaveNorAReplacementKeepsIt() {
        var brew = new WorkshopActivity(WorkshopActivity.BARREL);
        var client = new WorkshopActivity(WorkshopActivity.BARREL);
        WorkshopActivity.Source listener = () -> client;
        assertFalse(brew.update(1, true));
        var tag = new CompoundTag();
        brew.state(new StateIO(StateIO.Pass.SAVE, tag, null));
        assertTrue(tag.isEmpty());
        brew.state(new StateIO(StateIO.Pass.SEND, tag, null));
        client.state(new StateIO(StateIO.Pass.RECEIVE, tag, null));
        assertEquals(1d, listener.acousticActivity());
        assertTrue(brew.update(2, true));
        assertFalse(brew.update(3, false));
        assertTrue(brew.update(7, false));
        listener.acceptAcousticSample(brew.delta(BlockPos.ZERO));
        assertEquals(0d, listener.acousticActivity());
        listener.acceptAcousticSample(new WorkshopSignalPacket(BlockPos.ZERO, WorkshopActivity.SORTER, 1));
        listener.acceptAcousticSample(new WorkshopSignalPacket(BlockPos.ZERO, WorkshopActivity.BARREL, 2));
        assertEquals(0d, listener.acousticActivity());
    }

    @Test void burstWritesSendTheFinalCounterEvenWhenTheLibrarySizeDidNotChange() {
        var server = new WorkshopActivity.PatternWrites();
        var client = new WorkshopActivity.PatternWrites();
        assertFalse(server.update(1));
        server.committed();
        assertFalse(server.update(2));
        assertTrue(server.update(3));
        assertTrue(client.receiveDelta(server.delta(BlockPos.ZERO)));
        assertEquals(1, client.operations());
        for (int i = 4; i < 8; i++) {
            server.committed();
            assertFalse(server.update(i));
        }
        assertTrue(server.update(8));
        assertTrue(client.receiveDelta(server.delta(BlockPos.ZERO)));
        assertEquals(5, client.operations());
        for (int i = 9; i < 100; i++) assertFalse(server.update(i));
    }
}
