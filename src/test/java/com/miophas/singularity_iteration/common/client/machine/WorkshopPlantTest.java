// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.*;
import java.util.ArrayList;
import java.util.EnumMap;
import org.junit.jupiter.api.Test;

class WorkshopPlantTest {
    record Level(float gain, float pitch) {}
    private static EnumMap<Layer, Level> mix(Plant sample, int copies, double distance) {
        var levels = new EnumMap<Layer, Level>(Layer.class);
        var bank = new WorkshopMix(sample.kind());
        for (int i = 0; i < copies; i++) bank.add(sample);
        bank.emit(distance, WorkshopPath.CLEAR, (layer, gain, pitch) -> {
            assertTrue(Float.isFinite(gain) && gain >= 0 && gain <= 1);
            assertTrue(pitch >= .5 && pitch <= 2);
            if (gain > .008) levels.put(layer, new Level(gain, pitch));
        });
        return levels;
    }

    @Test void recoveryClosesTheExhaustWithoutLosingTheRotor() {
        var open = mix(new Plant(Kind.TURBINE, "steam", .55f, .93f, .6, 1), 1, 2);
        var closed = mix(new Plant(Kind.TURBINE, "steam", .55f, .93f, .6, 0), 1, 2);
        assertEquals(open.get(Layer.PROCESS), closed.get(Layer.PROCESS));
        assertTrue(open.get(Layer.EXHAUST).gain > .1);
        assertFalse(closed.containsKey(Layer.EXHAUST));
        assertTrue(mix(new Plant(Kind.TURBINE, "steam", .55f, 1, 0, 1), 1, 2).isEmpty());
    }

    @Test void condensationFollowsActualFlowAndKeepsTheFluidLoopAtTheMachine() {
        String event = "machine.loop.fluid";
        var idle = PlantSound.condensation(event, .105f, 0);
        var normal = PlantSound.condensation(event, .105f, .16);
        var fast = PlantSound.condensation(event, .105f, 1);
        assertTrue(mix(idle, 4, 2).isEmpty());
        assertTrue(mix(idle, 4, 25).isEmpty());
        assertEquals(event, normal.event());
        assertEquals(WorkshopHorizon.COOL, WorkshopHorizon.of(normal.kind(), normal.event()));
        assertEquals(WorkshopHorizon.STEAM, WorkshopHorizon.of(Kind.HYDRAULICS, event));
        var close = mix(normal, 1, 2).get(Layer.PROCESS);
        assertTrue(close.gain > .008 && close.gain < mix(fast, 1, 2).get(Layer.PROCESS).gain);
        assertTrue(close.pitch < mix(fast, 1, 2).get(Layer.PROCESS).pitch);
        var far = mix(normal, 1, 25);
        assertEquals(java.util.Set.of(Layer.AMBIENT), far.keySet());
        assertTrue(far.get(Layer.AMBIENT).gain < mix(fast, 1, 25).get(Layer.AMBIENT).gain);
    }

    @Test void exteriorExhaustHasHysteresisAndDoesNotAddALoop() {
        var partial = new WorkshopMix(Kind.TURBINE);
        var sample = new Plant(Kind.TURBINE, "steam", .55f, .93f, .6, .25);
        partial.add(sample);
        assertFalse(partial.venting(false));
        assertTrue(partial.venting(true));
        var open = new Plant(Kind.TURBINE, "steam", .55f, .93f, .6, 1);
        partial.add(open);
        assertTrue(partial.venting(false));
        assertEquals(java.util.Set.of(Layer.AMBIENT), mix(open, 1, 25).keySet());
        var recovered = new Plant(Kind.TURBINE, "steam", .55f, .93f, .6, 0);
        for (int i = 0; i < 40; i++) partial.add(recovered);
        assertFalse(partial.venting(true));
        assertFalse(new WorkshopMix(Kind.TURBINE).venting(true));
    }

    @Test void banksSaturateAndOnlyTheExteriorSurvives() {
        for (var k : new Kind[] { Kind.HOT, Kind.HYDRAULICS, Kind.GRID, Kind.DRIVE, Kind.LINE,
                Kind.SYNTHESIS, Kind.TOWER, Kind.TURBINE, Kind.BOILER, Kind.PLASMA, Kind.TERMINAL, Kind.MACHINE, Kind.CONDENSER }) {
            var p = new Plant(k, "example", .48f, 1, 1, 0);
            assertTrue(mix(p, 512, 2).get(Layer.PROCESS).gain <= 1.21 * mix(p, 1, 2).get(Layer.PROCESS).gain);
            assertEquals(java.util.Set.of(Layer.AMBIENT), mix(p, 32, 24).keySet());
            assertTrue(mix(p, 512, 33).isEmpty());
        }
    }

    @Test void idleMachinesAndUnchangedOperationsNeverStartALoop() {
        var crank = new Action(Layer.CRANK, 2);
        assertFalse(crank.active());
        assertTrue(crank.changed(new Action(Layer.CRANK, 0)));
        assertFalse(new Action(Layer.CRANK, 0).changed(crank));
        assertFalse(crank.changed(crank));
        assertFalse(crank.changed(new Action(Layer.INDEX, 1)));
        assertFalse(new Action(Layer.INDEX, 0).active());
        assertTrue(mix(new Plant(Kind.GRID, "transformer", .35f, 1, 0, 0), 64, 20).isEmpty());
    }

    record Loop(String event, int id) implements WorkshopBudget.Loop {
        public Object bank() { return id; }
        public Layer layer() { return Layer.PROCESS; }
        public Kind kind() { return Kind.HOT; }
        public double distance() { return id; }
        public double score() { return 1. / id; }
    }
    @Test void addingMoreMachineTypesDoesNotMultiplyCellReads() {
        int poll = 0, fresh = 0;
        for (int i = 2; i <= 65; i++) {
            var budget = WorkshopBarriers.Allowance.share(i, 2144, 64);
            assertTrue(budget.poll() >= 1 && budget.fresh() >= 1);
            poll += budget.poll();
            fresh += budget.fresh();
        }
        assertTrue(poll <= WorkshopBarriers.POLL && fresh <= WorkshopBarriers.NEW_CELLS);
        assertEquals(0, WorkshopBarriers.Allowance.share(1, 0, 0).poll());
        assertEquals(WorkshopBarriers.Allowance.FULL, WorkshopBarriers.Allowance.share(100, 100, 1));
    }

    @Test void capUsesTheRecordingNotTheGenericLayer() {
        var voices = new ArrayList<Loop>();
        for (int i = 1; i <= 12; i++) voices.add(new Loop("event" + ((i - 1) / 4), i));
        WorkshopBudget.rank(voices, 6, 2);
        assertEquals(6, voices.size());
        for (int i = 0; i < 3; i++) {
            String name = "event" + i;
            assertEquals(2, voices.stream().filter(v -> v.event.equals(name)).count());
        }
    }
}
