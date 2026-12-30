// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopLayoutTest {
    private final WorkshopLayout layout = new WorkshopLayout();
    private final Set<BlockPos> positions = new HashSet<>();

    @Test void slidingDetectionWindowKeepsTheSameRunningSection() {
        BlockPos live = new BlockPos(34, -60, -1);
        row(0, 64, -60);
        long expected = owner(live);
        for (int start = 1; start <= 28; start++) {
            positions.remove(new BlockPos(start - 1, -60, -1));
            positions.add(new BlockPos(start + 64, -60, -1));
            assertEquals(expected, owner(live));
        }
    }

    private long owner(BlockPos p) {
        return layout.update(positions).stream().filter(b -> b.members().contains(p)).findFirst().orElseThrow().id();
    }

    private void row(int start, int end, int y) {
        for (int x = start; x <= end; x++) positions.add(new BlockPos(x, y, -1));
    }

    @Test void twoRoomsAndTwoFloorsAcrossCellBoundaries() {
        for (int floor : new int[]{-60, -53}) {
            row(-20, -5, floor);
            row(5, 20, floor);
        }
        var banks = layout.update(positions);
        assertEquals(4, banks.size());
        for (var bank : banks) assertEquals(16, bank.members().size());
        assertSame(banks, layout.update(new HashSet<>(positions)));
    }

    @Test void longLinesStayLocal() {
        row(-50, 50, 0);
        var banks = layout.update(positions);
        assertTrue(banks.size() >= 6);
        var visited = new HashSet<BlockPos>();
        for (var b : banks) {
            assertTrue(b.members().size() <= 17);
            for (var p : b.members()) assertTrue(visited.add(p));
        }
        assertEquals(positions, visited);
    }

    @Test void splitMergeAndIdentityWhenSeedDisappears() {
        row(-8, 8, -60);
        long id = layout.update(positions).getFirst().id();
        positions.remove(new BlockPos(-8, -60, -1));
        assertEquals(id, layout.update(positions).getFirst().id());
        positions.removeIf(p -> p.getX() >= -4 && p.getX() <= 1);
        var split = layout.update(positions);
        assertEquals(2, split.size());
        assertEquals(id, split.getLast().id());
        assertNotEquals(id, split.getFirst().id());
        row(-4, 1, -60);
        var merged = layout.update(positions);
        assertEquals(1, merged.size());
        assertEquals(id, merged.getFirst().id());
        assertTrue(layout.update(Set.of()).isEmpty());
        assertNotEquals(id, layout.update(positions).getFirst().id());
    }

    @Test void addingAndRemovingAWallSplitsAndRejoinsAnUnchangedMachineSet() {
        row(-6, -1, -60);
        row(1, 4, -60);
        var walls = new HashSet<BlockPos>();
        var original = layout.update(positions, walls::contains);
        assertEquals(1, original.size());
        long id = original.getFirst().id();
        walls.add(new BlockPos(0, -60, -1));
        var split = layout.update(positions, walls::contains);
        assertEquals(2, split.size());
        assertEquals(id, split.getFirst().id());
        assertEquals(6, split.getFirst().members().size());
        assertNotEquals(id, split.getLast().id());
        assertSame(split, layout.update(positions, walls::contains));
        walls.clear();
        var merged = layout.update(positions, walls::contains);
        assertEquals(1, merged.size());
        assertEquals(id, merged.getFirst().id());
    }

    @Test void floorWithinRiseLimitAndDiagonalWallCornersBlockLinks() {
        row(-4, 4, -60);
        row(-4, 4, -58);
        assertEquals(2, layout.update(positions, p -> p.getY() == -59).size());
        assertEquals(1, layout.update(positions, p -> false).size());
        positions.clear();
        positions.add(new BlockPos(-1, 1, 0));
        positions.add(new BlockPos(0, 1, -1));
        assertEquals(2, layout.update(positions, p -> p.equals(new BlockPos(0, 1, 0))).size());
        assertEquals(1, layout.update(positions, p -> false).size());
    }

    @Test void denseBankNeverProbesMachinesAndNeverRebuildsAtRest() {
        for (int y = 0; y < 2; y++) for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) positions.add(new BlockPos(x, y, z));
        Predicate<BlockPos> unexpected = p -> fail("world lookup inside solid bank at " + p);
        var dense = layout.update(positions, unexpected);
        assertEquals(1, dense.size());
        assertEquals(512, dense.getFirst().members().size());
        assertSame(dense, layout.update(positions, unexpected));
    }

    @Test void sparseBanksBoundReadsAndEventuallyObserveEveryGap() {
        int pairs = WorkshopBarriers.NEW_CELLS / 5 + 20;
        for (int i = 0; i < pairs; i++) {
            positions.add(new BlockPos(0, 0, i * 8));
            positions.add(new BlockPos(6, 0, i * 8));
        }
        var sampled = new HashSet<BlockPos>();
        var walls = new HashSet<BlockPos>();
        Predicate<BlockPos> probe = p -> {
            assertFalse(positions.contains(p));
            assertTrue(sampled.add(p), "duplicate lookup in one scan");
            return walls.contains(p);
        };
        var banks = layout.update(positions, probe);
        assertTrue(sampled.size() <= WorkshopBarriers.NEW_CELLS);
        for (int scan = 0; scan < 10 && banks.size() != pairs; scan++) {
            sampled.clear();
            banks = layout.update(positions, probe);
            assertTrue(sampled.size() <= WorkshopBarriers.POLL + WorkshopBarriers.NEW_CELLS);
        }
        assertEquals(pairs, banks.size());
        sampled.clear();
        assertSame(banks, layout.update(positions, probe));
        assertTrue(sampled.size() <= WorkshopBarriers.POLL);
        walls.add(new BlockPos(3, 0, 0));
        for (int scan = 0; scan < 10 && banks.size() == pairs; scan++) {
            sampled.clear();
            banks = layout.update(positions, probe);
        }
        assertEquals(pairs + 1, banks.size());
    }
}
