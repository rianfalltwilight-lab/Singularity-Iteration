// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;

/**
 * Cluster the physical layout, including idle mills. Watch the cells along links for wall edits.
 * Buckets narrow neighbour searches; neither a chunk nor a bucket boundary is a room boundary.
 */
final class WorkshopLayout {
    record Bank(long id, List<BlockPos> members) {}
    private record Match(int component, long id, int count) {}
    private record Extent(Vec3i min, Vec3i max) {
        Extent include(Vec3i p) {
            if (p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY()
                && p.getY() <= max.getY() && p.getZ() >= min.getZ() && p.getZ() <= max.getZ()) return this;
            return new Extent(new Vec3i(Math.min(min.getX(), p.getX()), Math.min(min.getY(), p.getY()), Math.min(min.getZ(), p.getZ())),
                new Vec3i(Math.max(max.getX(), p.getX()), Math.max(max.getY(), p.getY()), Math.max(max.getZ(), p.getZ())));
        }

        boolean fits(Extent other) {
            return Math.max(max.getX(), other.max.getX()) - Math.min(min.getX(), other.min.getX()) <= SPAN
                && Math.max(max.getZ(), other.max.getZ()) - Math.min(min.getZ(), other.min.getZ()) <= SPAN
                && Math.max(max.getY(), other.max.getY()) - Math.min(min.getY(), other.min.getY()) <= RISE;
        }
    }
    private static final int LINK = 6, SPAN = 16, RISE = 3;
    private final Map<BlockPos, Long> owners = new HashMap<>();
    private final WorkshopBarriers barriers = new WorkshopBarriers();
    private List<Bank> banks = List.of();
    private long serial;

    Long owner(BlockPos pos) { return owners.get(pos); }

    void clear() {
        owners.clear();
        barriers.clear();
        banks = List.of();
        serial = 0;
    }

    List<Bank> update(Set<BlockPos> positions) {
        return update(positions, p -> false);
    }

    List<Bank> update(Set<BlockPos> positions, ClientLevel level, WorkshopBarriers.Allowance budget) {
        return update(positions, p -> {
            var chunk = level.getChunkSource().getChunk(p.getX() >> 4, p.getZ() >> 4, false);
            if (chunk == null) return true;
            var state = chunk.getBlockState(p);
            if (state.isAir()) return false;
            // Door motion changes the sound path, not the identity of the rooms on its two sides.
            var block = state.getBlock();
            return block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof SlabBlock
                || block instanceof IronBarsBlock || state.isCollisionShapeFullBlock(level, p);
        }, budget);
    }

    List<Bank> update(Set<BlockPos> positions, Predicate<BlockPos> barrier) {
        return update(positions, barrier, WorkshopBarriers.Allowance.FULL);
    }

    List<Bank> update(Set<BlockPos> positions, Predicate<BlockPos> barrier, WorkshopBarriers.Allowance budget) {
        if (!barriers.refresh(positions, barrier, budget) && owners.keySet().equals(positions)) return banks;
        barriers.begin(budget);
        // Sort seeds once so that the partition of long lines is independent of hash iteration order.
        var sorted = new ArrayList<>(positions);
        sorted.sort(BlockPos::compareTo);
        Map<Long, Set<BlockPos>> grid = new HashMap<>();
        Map<Long, Extent> surviving = new HashMap<>();
        for (var p : sorted) {
            grid.computeIfAbsent(cell(p, 0, 0, 0), k -> new LinkedHashSet<>()).add(p);
            Long id = owners.get(p);
            if (id != null) surviving.compute(id, (key, box) -> box == null ? new Extent(p, p) : box.include(p));
        }
        List<List<BlockPos>> parts = new ArrayList<>();
        List<Match> matches = new ArrayList<>();
        for (var seed : sorted) {
            if (!grid.get(cell(seed, 0, 0, 0)).remove(seed)) continue;
            List<BlockPos> part = new ArrayList<>();
            part.add(seed);
            Map<Long, Integer> votes = new HashMap<>();
            Extent bounds = surviving.getOrDefault(owners.get(seed), new Extent(seed, seed));
            for (int i = 0; i < part.size(); i++) {
                var p = part.get(i);
                Long previous = owners.get(p);
                if (previous != null) votes.merge(previous, 1, Integer::sum);
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    var bucket = grid.get(cell(p, dx, dy, dz));
                    if (bucket == null || bucket.isEmpty()) continue;
                    for (var it = bucket.iterator(); it.hasNext();) {
                        var q = it.next();
                        if (q.getY() - seed.getY() > RISE || p.distSqr(q) > LINK * LINK) continue;
                        // Don't steal the first mill of an adjacent full segment as the scan sphere slides.
                        Extent room = surviving.getOrDefault(owners.get(q), new Extent(q, q));
                        if (!bounds.fits(room) || !barriers.connected(p, q, positions, barrier)) continue;
                        bounds = bounds.include(room.min).include(room.max);
                        it.remove();
                        part.add(q);
                    }
                }
            }
            for (var e : votes.entrySet()) matches.add(new Match(parts.size(), e.getKey(), e.getValue()));
            parts.add(part);
        }
        barriers.finish();
        // Preserve each former identity at most once, preferring its largest surviving overlap.
        matches.sort(Comparator.comparingInt(Match::count).reversed().thenComparingLong(Match::id));
        long[] ids = new long[parts.size()];
        Set<Long> used = new HashSet<>();
        for (var match : matches)
            if (ids[match.component] == 0 && used.add(match.id)) ids[match.component] = match.id;
        owners.clear();
        List<Bank> result = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            long id = ids[i] == 0 ? ++serial : ids[i];
            result.add(new Bank(id, List.copyOf(parts.get(i))));
            for (var pos : parts.get(i)) owners.put(pos, id);
        }
        return banks = List.copyOf(result);
    }

    private static long cell(BlockPos p, int dx, int dy, int dz) {
        return BlockPos.asLong((p.getX() >> 3) + dx, (p.getY() >> 3) + dy, (p.getZ() >> 3) + dz);
    }
}
