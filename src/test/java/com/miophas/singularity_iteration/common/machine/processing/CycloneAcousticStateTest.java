// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class CycloneAcousticStateTest {
    private final CycloneAcousticState server = new CycloneAcousticState();
    private final CycloneAcousticState listener = new CycloneAcousticState();

    @Test void initialTagIsNotSaveDataAndAnOlderWorldHasNoMarker() {
        var save = new CompoundTag();
        server.state(new StateIO(StateIO.Pass.SAVE, save, null), 30, .6, true, false);
        assertTrue(save.isEmpty());
        var initial = new CompoundTag();
        server.state(new StateIO(StateIO.Pass.SEND, initial, null), 30, .6, true, false);
        assertEquals(1, initial.size());
        receive(initial);
        assertTrue(listener.known());
        assertTrue(listener.grinding());
        assertEquals(.6, listener.speedAt(28), 1e-6);
        assertEquals(.7, listener.speedAt(50), 1e-6);
        var legacy = new CompoundTag();
        legacy.putBoolean("is_working", true);
        assertFalse(listener.receiveDelta(legacy));
        receive(legacy);
        assertFalse(listener.known());
        assertFalse(listener.grinding());
        assertEquals(0, listener.speedAt(50));
    }

    private void receive(CompoundTag data) {
        listener.state(new StateIO(StateIO.Pass.RECEIVE, data, null), 0, 0, false, false);
    }

    @Test void accelerationHoldCoastAndRestUseOneUpdateEach() {
        int updates = 0;
        for (int tick = 1; tick <= 1500; tick++) {
            boolean grinding = tick <= 400, holding = tick > 400 && tick <= 800;
            double speed = tick <= 800 ? Math.min(1, tick / 200d) : Math.max(0, 1 - (tick - 800) / 400d);
            if (server.due(tick, speed, grinding, holding)) {
                assertTrue(listener.receiveDelta(server.delta()));
                updates++;
            }
            assertTrue(listener.known());
            assertEquals(grinding, listener.grinding());
            assertEquals(holding, listener.holding());
            assertEquals(speed, listener.speedAt(tick), 1e-6);
        }
        assertEquals(4, updates);
    }

    @Test void lastEdgeIsDeliveredEvenIfTheModeHasSwitchedBack() {
        assertTrue(server.due(200, .50, true, false));
        assertFalse(server.due(201, .50, false, true));
        // A player entering tracking range during a pending update gets the actual held rotor.
        var join = new CompoundTag();
        server.state(new StateIO(StateIO.Pass.SEND, join, null), 201, .50, false, true);
        receive(join);
        assertTrue(listener.holding());
        assertEquals(.50, listener.speedAt(400), 1e-6);
        assertFalse(server.due(202, .505, true, false));
        assertFalse(server.due(203, .510, true, false));
        assertFalse(server.due(204, .515, true, false));
        assertTrue(server.due(205, .520, true, false));
        assertTrue(listener.receiveDelta(server.delta()));
        assertTrue(listener.grinding());
        assertFalse(listener.holding());
        assertEquals(.520, listener.speedAt(205), 1e-6);
    }

    @Test void fastSwitchingIsBoundedAndTheFinalStopCannotBeLost() {
        int last = -100;
        for (int tick = 0; tick <= 125; tick++) {
            boolean on = tick < 111 && tick % 2 == 0;
            if (server.due(tick, on ? .005 : 0, on, false)) {
                assertTrue(tick - last >= 5);
                last = tick;
                assertTrue(listener.receiveDelta(server.delta()));
            }
        }
        assertTrue(last >= 111 && last <= 116);
        assertFalse(listener.grinding());
        assertEquals(0, listener.speedAt(125));
    }

    @Test void tickingGapsAndTimeResetRebaseTheTrajectory() {
        long start = 1L << 36;
        assertTrue(server.due(start, .37811, true, false));
        assertTrue(listener.receiveDelta(server.delta()));
        assertEquals(.37811, listener.speedAt(start), .00013);
        assertEquals(1, listener.speedAt(start + 500));
        assertTrue(server.due(start + 500, .38311, true, false));
        assertTrue(listener.receiveDelta(server.delta()));
        assertEquals(.38311, listener.speedAt(start + 500), .00013);
        assertTrue(server.due(1, .38, false, false));
        assertTrue(listener.receiveDelta(server.delta()));
        assertEquals(0, listener.speedAt(1000));
    }

    @Test void materialCoalescesAndClearsWithoutChangingRotorOrSave() {
        int hard = GrindingMaterial.encode(5, 25.2);
        assertTrue(server.due(20, 1, true, false, hard));
        assertTrue(listener.receiveDelta(server.delta()));
        assertEquals(hard, listener.material());
        assertFalse(server.due(21, 1, true, false, hard));
        assertTrue(server.due(60, 1, true, false, 106));
        assertTrue(listener.receiveDelta(server.delta()));
        assertEquals(106, listener.material());
        assertTrue(server.due(100, 1, false, true, hard));
        assertTrue(listener.receiveDelta(server.delta()));
        assertEquals(0, listener.material());
        assertEquals(1, listener.speedAt(101));
        CompoundTag tag = new CompoundTag();
        server.state(new StateIO(StateIO.Pass.SAVE, tag, null), 80, 1, true, false, hard);
        assertTrue(tag.isEmpty());
        server.state(new StateIO(StateIO.Pass.SEND, tag, null), 80, 1, true, false, hard);
        receive(tag);
        assertEquals(hard, listener.material());
        tag.remove("si_grain");
        receive(tag);
        assertEquals(0, listener.material());
    }

    @Test void effortIsBoundedAndUnknownIsNeutral() {
        assertEquals(1, GrindingMaterial.effort(GrindingMaterial.encode(1, 999)));
        assertEquals(-1, GrindingMaterial.effort(GrindingMaterial.encode(4, .01)));
        assertEquals(0, GrindingMaterial.encode(0, 12.7));
        assertEquals(0, GrindingMaterial.family(255));
        assertEquals(0, GrindingMaterial.effort(255));
    }
}
