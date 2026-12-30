// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class WorkshopBudgetTest {
    record Voice(Object bank, Kind kind, Layer layer, double score, double distance) implements WorkshopBudget.Loop {}

    private static void rank(List<Voice> voices, int slots) {
        WorkshopBudget.rank(voices, slots, 2);
        assertTrue(voices.size() <= slots);
        var counts = new EnumMap<Layer, Integer>(Layer.class);
        double previous = Double.NEGATIVE_INFINITY;
        for (var v : voices) {
            assertTrue(counts.merge(v.layer, 1, Integer::sum) <= 2, v.toString());
            assertTrue(v.distance >= previous, "ordinary loops merge in distance order");
            previous = v.distance;
        }
    }

    private static List<Voice> engines() {
        return new ArrayList<>(List.of(
            new Voice("west", Kind.ENGINE, Layer.COMBUSTION, .56, 2),
            new Voice("west", Kind.ENGINE, Layer.CASING, .45, 2),
            new Voice("west", Kind.ENGINE, Layer.FAN, .40, 2),
            new Voice("east", Kind.ENGINE, Layer.COMBUSTION, .43, 6),
            new Voice("east", Kind.ENGINE, Layer.CASING, .35, 6),
            new Voice("east", Kind.ENGINE, Layer.FAN, .32, 6),
            new Voice("annex", Kind.ENGINE, Layer.AMBIENT, .10, 26)));
    }

    @Test void twoNearEngineRoomsLeaveOneVoiceForADistantThird() {
        var voices = engines();
        rank(voices, 6);
        assertEquals(6, voices.size());
        assertEquals("annex", voices.getLast().bank);
        assertEquals(3, voices.stream().map(Voice::bank).distinct().count());
    }

    @Test void threeSlotsAfterOrdinaryLoopsStillCoverThreeRooms() {
        var voices = engines();
        rank(voices, 6);
        rank(voices, 3);
        assertEquals(List.of("west", "east", "annex"), voices.stream().map(Voice::bank).toList());
    }

    @Test void firstVoicesOfOtherProcessesBeatExtraEngineLayers() {
        var voices = engines();
        voices.add(new Voice("press", Kind.HYDRAULIC, Layer.PRESS, .29, 8));
        voices.add(new Voice("press", Kind.HYDRAULIC, Layer.PUMP, .21, 8));
        voices.add(new Voice("former", Kind.ROLL, Layer.ROLL, .18, 11));
        rank(voices, 6);
        assertEquals(6, voices.size());
        assertEquals(5, voices.stream().map(Voice::bank).distinct().count());
        rank(voices, 3);
        assertEquals(Set.of(Kind.ENGINE, Kind.HYDRAULIC, Kind.ROLL),
            voices.stream().map(Voice::kind).collect(Collectors.toSet()));
    }

    @Test void optionalLocalBedsCannotConsumeBothSoleExteriorVoices() {
        var voices = new ArrayList<>(List.of(
            new Voice("west", Kind.CYCLONE, Layer.GRIND, .63, 2),
            new Voice("west", Kind.CYCLONE, Layer.ROTOR, .60, 2),
            new Voice("west", Kind.CYCLONE, Layer.AMBIENT, .20, 2),
            new Voice("east", Kind.CYCLONE, Layer.GRIND, .55, 6),
            new Voice("east", Kind.CYCLONE, Layer.ROTOR, .52, 6),
            new Voice("east", Kind.CYCLONE, Layer.AMBIENT, .16, 6),
            new Voice("power", Kind.ENGINE, Layer.AMBIENT, .12, 24),
            new Voice("press", Kind.HYDRAULIC, Layer.AMBIENT, .09, 27)));
        rank(voices, 6);
        assertEquals(6, voices.size());
        assertEquals(List.of("power", "press"),
            voices.stream().filter(v -> v.layer == Layer.AMBIENT).map(Voice::bank).toList());
    }

    @Test void loudTransitionBedsLeaveRoomForExteriorOnlyBanks() {
        var voices = new ArrayList<>(List.of(
            new Voice("mill", Kind.MILL, Layer.AMBIENT, .377, 19),
            new Voice("mill", Kind.MILL, Layer.GROUP, .223, 19),
            new Voice("rotors", Kind.CYCLONE, Layer.AMBIENT, .270, 20),
            new Voice("rotors", Kind.CYCLONE, Layer.GRIND, .147, 20),
            new Voice("rotors", Kind.CYCLONE, Layer.ROTOR, .140, 20),
            new Voice("power", Kind.ENGINE, Layer.AMBIENT, .14, 24),
            new Voice("press", Kind.HYDRAULIC, Layer.AMBIENT, .09, 26)));
        rank(voices, 6);
        assertEquals(List.of("mill", "rotors", "rotors", "power", "press"),
            voices.stream().map(Voice::bank).toList());
    }

    @Test void isolatedBanksDoNotBypassTheSharedEventCap() {
        var voices = new ArrayList<>(List.of(
            new Voice("mill", Kind.MILL, Layer.AMBIENT, .11, 26),
            new Voice("power", Kind.ENGINE, Layer.AMBIENT, .14, 24),
            new Voice("press", Kind.HYDRAULIC, Layer.AMBIENT, .09, 27)));
        rank(voices, 6);
        assertEquals(2, voices.size());
    }

    @Test void startingAnotherLocalProcessDoesNotSilenceBothRoomTones() {
        var voices = new ArrayList<>(List.of(
            new Voice("mill", Kind.MILL, Layer.AMBIENT, .22, 8),
            new Voice("mill", Kind.MILL, Layer.GROUP, .07, 8),
            new Voice("mill", Kind.MILL, Layer.NEAR, .04, 8),
            new Voice("power", Kind.ENGINE, Layer.AMBIENT, .14, 8),
            new Voice("power", Kind.ENGINE, Layer.CASING, .06, 8),
            new Voice("power", Kind.ENGINE, Layer.FAN, .03, 8),
            new Voice("power", Kind.ENGINE, Layer.COMBUSTION, .03, 8),
            new Voice("heat", Kind.HOT, Layer.AMBIENT, .06, 13),
            new Voice("heat", Kind.HOT, Layer.PROCESS, .03, 13)));
        rank(voices,6);
        assertEquals(2,voices.stream().filter(v -> v.layer==Layer.AMBIENT).count());
        assertTrue(voices.stream().anyMatch(v -> v.layer==Layer.PROCESS));
    }

    @Test void oneExteriorBankReservesExactlyOneBedSlot() {
        var voices = new ArrayList<>(List.of(
            new Voice("mill", Kind.MILL, Layer.AMBIENT, .22, 8),
            new Voice("mill", Kind.MILL, Layer.GROUP, .07, 8),
            new Voice("power", Kind.ENGINE, Layer.AMBIENT, .14, 8),
            new Voice("power", Kind.ENGINE, Layer.CASING, .06, 8),
            new Voice("heat", Kind.HOT, Layer.AMBIENT, .03, 26)));
        rank(voices,3);
        assertEquals(List.of("mill","heat"),voices.stream().filter(v -> v.layer==Layer.AMBIENT)
            .map(Voice::bank).toList());
    }
}
