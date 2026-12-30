// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import static com.miophas.singularity_iteration.common.client.machine.WorkshopHorizon.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WorkshopHorizonTest {
    record Room(int id, Vec3 point, float gain, WorkshopHorizon horizon, WorkshopHorizon heldHorizon)
            implements WorkshopAmbience.Bed<Room> {
        public Layer layer() { return Layer.AMBIENT; }
        public Kind kind() { return Kind.MACHINE; }
        public Object bank() { return id; }
        public float pitch() { return 1; }
        public double distance() { return point.length(); }
        public double score() { return gain; }
        public Room blend(Vec3 p, float g, float r, WorkshopHorizon tone) {
            return new Room(id, p, g, tone, heldHorizon);
        }
    }
    private static Room west(float second, WorkshopHorizon previous, boolean reverse) {
        var rooms = new ArrayList<>(List.of(
            new Room(1, new Vec3(-12, 0, -22), .20f, MILL, previous),
            new Room(2, new Vec3(-11, 0, -22), second, STEAM, null),
            new Room(3, new Vec3(-10, 0, -22), second, STEAM, null),
            new Room(4, new Vec3(10, 0, -22), .14f, FIELD, null)));
        if (reverse) Collections.reverse(rooms);
        assertEquals(4, WorkshopAmbience.fold(rooms, Vec3.ZERO));
        assertEquals(2, rooms.size());
        assertEquals(FIELD, rooms.getLast().horizon);
        assertEquals(1, rooms.getFirst().id);
        return rooms.getFirst();
    }

    @Test void energySelectsTheTimbreIndependentOfTheDirectionAnchor() {
        assertEquals(STEAM, west(.16f, null, false).horizon);
        assertEquals(west(.16f, null, false), west(.16f, null, true));
        assertEquals(MILL, west(.16f, MILL, false).horizon);
        assertEquals(STEAM, west(.18f, MILL, false).horizon);
        assertEquals(MILL, west(.11f, STEAM, true).horizon);
        assertEquals(MILL, west(.11f, COOL, false).horizon);
    }

    @Test void fourRecordingsShareTwoSlotsBeforeAndAfterFolding() {
        var rooms = new ArrayList<>(List.of(
            new Room(1, new Vec3(21, 0, 16), .12f, COOL, null),
            new Room(2, new Vec3(20, 0, 16), .10f, FIELD, null),
            new Room(3, new Vec3(-22, 0, 15), .13f, MILL, null),
            new Room(4, new Vec3(-21, 0, 15), .12f, STEAM, null)));
        var unmerged = new ArrayList<>(rooms);
        WorkshopBudget.rank(unmerged, 6, 2);
        assertEquals(2, unmerged.size());
        WorkshopAmbience.fold(rooms, Vec3.ZERO);
        WorkshopBudget.rank(rooms, 6, 2);
        assertEquals(2, rooms.size());
        assertTrue(rooms.stream().allMatch(v -> v.event() == Layer.AMBIENT));
    }

    @Test void realRegistrationsOverrideFamilyOnlyWhereNecessary() {
        assertEquals(STEAM, of(Kind.DRIVE, "machine.loop.steam_turbine"));
        assertEquals(STEAM, of(Kind.TURBINE, "machine.loop.steam_turbine"));
        assertEquals(COOL, of(Kind.TOWER, "machine.loop.reactor"));
        assertEquals(COOL, of(Kind.GRID, "machine.loop.rtg"));
        assertEquals(FIELD, of(Kind.PLASMA, "machine.workshop.plasma"));
        assertEquals(FIELD, of(Kind.SYNTHESIS, "machine.loop.quantum_gen"));
        assertEquals(ORIGINAL, of(Kind.GRID, "machine.loop.transformer"));
        assertEquals(MILL, of(Kind.ROLL, ""));
        for (var kind : Kind.values()) assertNotNull(of(kind, ""));
    }

    record Cell(double distance, Vec3 center, Kind kind) implements WorkshopBudget.Bank {}
    @Test void anotherSideOfTheFactorySurvivesNearbyRowsWithoutAddingRays() {
        Vec3 ears = new Vec3(800, 55, -900);
        var banks = new ArrayList<Cell>();
        for (int d : new int[]{2, 5, 7, 9, 11}) banks.add(new Cell(d, ears.add(d, 0, 0), Kind.MILL));
        var west = new Cell(24, ears.add(-24, 0, 0), Kind.MILL);
        var east = new Cell(25, ears.add(25, 0, 0), Kind.MILL);
        banks.add(west);
        banks.add(east);
        var picked = WorkshopBudget.probes(banks, 6, ears);
        assertEquals(6, picked.size());
        assertTrue(picked.containsAll(List.of(west, east)));
        banks.set(2, new Cell(7, ears.add(7, 0, 0), Kind.TURBINE));
        var limited = WorkshopBudget.probes(banks, 4, ears);
        assertEquals(4, limited.size());
        assertTrue(limited.containsAll(List.of(banks.get(2), west)));
        assertTrue(WorkshopBudget.probes(banks, 0, ears).isEmpty());
        banks.set(6, new Cell(25, ears.add(-25, 0, 0), Kind.MILL));
        assertFalse(WorkshopBudget.probes(banks, 6, ears).contains(banks.get(6)));
        var north = new Cell(25, ears.add(0, 0, -25), Kind.MILL);
        var edge = new Cell(31.6, ears.add(31.6, 0, 0), Kind.MILL);
        banks.set(6, north);
        banks.add(edge);
        var distinct = WorkshopBudget.probes(banks, 6, ears);
        assertTrue(distinct.containsAll(List.of(west, north)));
        assertFalse(distinct.contains(edge));
    }
}
