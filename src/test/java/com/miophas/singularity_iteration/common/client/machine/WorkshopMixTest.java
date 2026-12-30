// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.*;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorkshopMixTest {
    @Test void confirmedTripsNeedAVisiblePredecessorButNotARunningLoop() {
        var end = new Former(Kind.CUT, false, true);
        var trip = new Former(Kind.CUT, false, true, 259);
        assertEquals(0, trip.tripSince(null));
        assertEquals(3, trip.tripSince(end));
        assertEquals(0, trip.tripSince(trip));
        assertEquals(0, trip.tripSince(new Former(Kind.ROLL, false, true)));
        assertEquals(0, trip.tripSince(new Former(Kind.CUT, false, false)));
        assertEquals(0, new Former(Kind.CUT, true, true, 259).tripSince(end));
        assertEquals(4, new Mill(true, 260).tripSince(new Mill(true)));
        var press = new Press(true, false, false, .3, 3);
        assertEquals(0, new Press(true, false, true, .4, 3, 260).tripSince(press));
        assertEquals(4, new Press(true, false, false, .3, 3, 260).tripSince(press));
        assertEquals(0, new Cyclone(0, false, false, 260).tripSince(new Cyclone(.4, true, false)));
    }

    record Voice(Kind kind, Layer layer, double score, double distance, float pitch) implements WorkshopBudget.Loop {}
    record Cell(Kind kind, double distance) implements WorkshopBudget.Bank {}

    private static List<Voice> render(WorkshopSource sample, int size, double distance) {
        var bank = new WorkshopMix(sample.kind());
        for (int i = 0; i < size; i++) bank.add(sample);
        List<Voice> voices = new ArrayList<>();
        bank.emit(distance, WorkshopPath.CLEAR, (layer, gain, pitch) -> {
            assertTrue(gain >= 0 && gain < 1 && pitch >= .5 && pitch <= 2);
            if (gain > .008f) voices.add(new Voice(sample.kind(), layer, gain, distance, pitch));
        });
        return voices;
    }

    private static List<Layer> layers(WorkshopSource machine) {
        return render(machine, 1, 4).stream().map(Voice::layer).toList();
    }

    @Test void aTripOnlyPlaysOnTheEdgeWhileTheRotorIsStillTurning() {
        var running = new Cyclone(.9, true, false);
        var trip = new Cyclone(.88, false, false, 260);
        assertEquals(4, trip.tripSince(running));
        assertEquals(0, trip.tripSince(trip));
        assertEquals(0, trip.tripSince(new Mill(true)));
        assertEquals(0, new Cyclone(.85, true, false, 260).tripSince(running));
        assertEquals(0, new Cyclone(0, false, false, 260).tripSince(running));
        assertEquals(0, trip.tripSince(new Cyclone(0, false, false)));
    }

    @Test void aStationaryAccumulatorMakesNoHydraulicNoise() {
        var stored = new Press(true, false, false, .6, 15);
        assertTrue(layers(stored).isEmpty());
        assertEquals(List.of(Layer.PUMP), layers(new Press(true, false, true, .61, 15)));
        assertEquals(List.of(Layer.PRESS), layers(new Press(true, true, false, .98, 15)));
        assertEquals(List.of(Layer.PRESS), layers(new Press(false, true, false, 0, 16)));
        assertFalse(stored.struckSince(null));
        assertFalse(stored.struckSince(stored));
        assertFalse(stored.struckSince(new Press(false, true, false, 0, 1)));
        assertFalse(stored.struckSince(new Press(true, true, false, .1, 80)));
        assertTrue(stored.struckSince(new Press(true, true, false, .1, 1)));
    }

    @Test void aHotRotorCanCoastWithoutDoingWork() {
        assertEquals(List.of(Layer.HEATER), layers(new Centrifuge(0, .25, true, false)));
        assertEquals(List.of(Layer.HEATER, Layer.SPINDLE, Layer.SEPARATE), layers(new Centrifuge(.6, .8, true, true)));
        assertEquals(List.of(Layer.SPINDLE), layers(new Centrifuge(.5, 1, false, false)));
        assertTrue(layers(new Centrifuge(0, .7, false, false)).isEmpty());
    }

    @Test void unpoweredFormersAreSilentAndModesAreDistinct() {
        for (Kind k : List.of(Kind.ROLL, Kind.CUT, Kind.EXTRUDE)) {
            var slow = render(new Former(k, true, false), 1, 5).getFirst();
            var fast = render(new Former(k, true, true), 1, 5).getFirst();
            assertEquals(Layer.valueOf(k.name()), slow.layer);
            assertTrue(slow.pitch < fast.pitch);
            assertTrue(layers(new Former(k, false, true)).isEmpty());
        }
    }

    private static EnumMap<Layer, Voice> engineVoices(WorkshopPath path, Engine... sources) {
        var mix = new WorkshopMix(Kind.ENGINE);
        for (Engine e : sources) mix.add(e);
        var result = new EnumMap<Layer, Voice>(Layer.class);
        mix.emit(5, path, (layer, gain, pitch) -> {
            assertTrue(gain >= 0 && gain < 1 && pitch >= .5 && pitch <= 2);
            if (gain > .008) result.put(layer, new Voice(Kind.ENGINE, layer, gain, 5, pitch));
        });
        return result;
    }

    @Test void coastingIsNotIdleAndAHotStationaryEngineIsSilent() {
        var hot = new Engine(1550, .75, .96, 0, 6);
        assertEquals(List.of(Layer.CASING, Layer.FAN), layers(hot));
        assertTrue(layers(new Engine(0, .75, 1, 0, 6)).isEmpty());
        assertEquals(List.of(Layer.CASING, Layer.COMBUSTION, Layer.FAN),
            layers(new Engine(990, .1, 1, .1, 6)));
        var power = new Engine(1630, .8, 1, .8, 6);
        Voice alone = engineVoices(WorkshopPath.CLEAR, power).get(Layer.COMBUSTION);
        Voice pair = engineVoices(WorkshopPath.CLEAR, power, new Engine(290, 0, 1, 0, 4)).get(Layer.COMBUSTION);
        assertEquals(alone.pitch, pair.pitch);
        assertTrue(pair.score < alone.score);
    }

    @Test void temperatureCadenceAndLoadAreIndependent() {
        var cold = engineVoices(WorkshopPath.CLEAR, new Engine(1350, .5, 0, .5, 6));
        var warm = engineVoices(WorkshopPath.CLEAR, new Engine(1350, .5, 1, .5, 6));
        var four = engineVoices(WorkshopPath.CLEAR, new Engine(1350, .5, 1, .5, 4));
        var full = engineVoices(WorkshopPath.CLEAR, new Engine(1800, 1, 1, 1, 6));
        assertTrue(cold.get(Layer.CASING).score > warm.get(Layer.CASING).score);
        assertTrue(cold.get(Layer.FAN).score < warm.get(Layer.FAN).score);
        assertEquals(warm.get(Layer.FAN), four.get(Layer.FAN));
        assertTrue(four.get(Layer.COMBUSTION).pitch < warm.get(Layer.COMBUSTION).pitch);
        assertTrue(full.get(Layer.COMBUSTION).score > warm.get(Layer.COMBUSTION).score);
        for (var layer : warm.keySet()) assertTrue(full.get(layer).pitch > warm.get(layer).pitch);
    }

    @Test void aStoneWallSoftensIgnitionMoreThanTheCasing() {
        var engine = new Engine(1750, .96, 1, .96, 6);
        var direct = engineVoices(WorkshopPath.CLEAR, engine);
        var wall = engineVoices(new WorkshopPath(1, 1, null, 0, WorkshopMaterial.STONE, 1, 1, .3), engine);
        assertTrue(wall.containsKey(Layer.AMBIENT));
        assertFalse(direct.containsKey(Layer.AMBIENT));
        assertTrue(wall.get(Layer.COMBUSTION).score / direct.get(Layer.COMBUSTION).score
            < wall.get(Layer.CASING).score / direct.get(Layer.CASING).score);
    }

    @Test void allFamiliesLeaveOnlyABoundedBedOutside() {
        for (WorkshopSource m : List.of(new Mill(true), new Cyclone(1, true, false),
                new Engine(1500, .7, .8, .7, 6),
                new Centrifuge(.5, 1, false, false), new Press(true, true, false, .9, 1),
                new Press(false, true, false, 0, 1), new Former(Kind.ROLL, true, false),
                new Former(Kind.EXTRUDE, true, false), new Former(Kind.CUT, true, true))) {
            var distant = render(m, 8, 25);
            assertEquals(1, distant.size());
            assertEquals(Layer.AMBIENT, distant.getFirst().layer);
            assertEquals(distant, render(m, 128, 25));
            assertTrue(render(m, 128, 32).isEmpty());
        }
    }

    @Test void anEntireRowOfMillsCannotHideAPressOrAnExterior() {
        var cells = new ArrayList<Cell>();
        for (int i = 1; i < 15; i++) cells.add(new Cell(Kind.MILL, i));
        cells.add(new Cell(Kind.HYDRAULIC, 16));
        cells.add(new Cell(Kind.MILL, 25));
        var choices = WorkshopBudget.probes(cells, 6);
        assertEquals(6, choices.size());
        assertTrue(choices.containsAll(cells.subList(14, 16)));
        var list = new ArrayList<Voice>();
        for (int i = 0; i < 4; i++) list.addAll(render(new Cyclone(1, true, false), 8, 3 + i));
        list.addAll(render(new Press(true, false, true, .5, 0), 1, 10));
        WorkshopBudget.rank(list, 6, 2);
        assertEquals(6, list.size());
        assertTrue(list.stream().anyMatch(t -> t.layer == Layer.PUMP));
    }

    @Test void oneHourOfMixedProductionAtTenTickScanIntervals() {
        // Accelerated control-path soak. No audio decoder, OpenAL device, network or game world here.
        for (int scan = 0; scan < 7200; scan++) {
            int phase = scan % 120;
            var voices = new ArrayList<Voice>();
            double distance = phase < 90 ? 5 : 25;
            voices.addAll(render(new Cyclone(1, phase < 60, phase >= 60), 32, distance));
            voices.addAll(render(new Press(true, phase % 4 != 0, phase % 4 == 0, .6, scan), 32, distance));
            voices.addAll(render(new Centrifuge(1, .86, phase % 7 == 0, true), 32, distance));
            voices.addAll(render(new Former(Kind.ROLL, true, false), 32, distance));
            voices.addAll(render(new Engine(1660, .87, 1, phase < 100 ? .87 : 0, 6), 32, distance));
            WorkshopBudget.rank(voices, 6, 2);
            assertTrue(voices.size() <= 6 && !voices.isEmpty());
            var kinds = EnumSet.noneOf(Kind.class);
            var counts = new EnumMap<Layer, Integer>(Layer.class);
            double sum = 0;
            for (Voice v : voices) {
                assertTrue(counts.merge(v.layer, 1, Integer::sum) <= 2);
                kinds.add(v.kind);
                sum += v.score * v.score;
            }
            if (distance == 5) assertEquals(5, kinds.size());
            else assertEquals(2, voices.size());
            float scale = WorkshopBudget.scale(sum);
            assertTrue(scale > 0 && scale <= 1 && sum * scale * scale <= .87 * .87 + .00001);
        }
    }
}
