// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Two nearby remote anchors share their room response across all stems and cues.
 * A slot is reserved for its anchor for the duration of one scan. */
final class WorkshopRemote {
    static final int LIMIT = 2;
    static final class Entry {
        final WorkshopRoom room = new WorkshopRoom();
        final int slot;
        private BlockPos anchor;
        private int scan;
        private double split;
        Entry(int slot) { this.slot = slot; }
        double split() { return split; }
        double send(WorkshopPath path) {
            // The source already includes range and wall loss. Apply the path HF filter only once per send.
            return split * room.enclosure() * room.wet() * (1.30 - .68 * room.damping())
                * (1 - .32 * path.blocked()) / (1 + .24 * path.extraLayers() + .025 * path.detour());
        }
    }

    private final Entry[] entries = {new Entry(1), new Entry(2)};
    private int scan, probes;
    void begin() { scan++; probes = 0; }
    int probes() { return probes; }
    void clear() {
        begin();
        for (Entry e : entries) { e.anchor = null; e.room.clear(); }
    }

    Entry sample(BlockPos pos, double split, java.util.function.Consumer<WorkshopRoom> update) {
        Entry best = null;
        for (Entry e : entries) {
            if (pos.equals(e.anchor)) {
                if (e.scan == scan) return e;
                best = e;
                break;
            }
            if (e.scan != scan && (best == null || e.scan < best.scan)) best = e;
        }
        if (best == null) return null;
        boolean fresh = !pos.equals(best.anchor) || best.scan != scan - 1;
        if (split <= 0 && (fresh || best.split < .04)) return null;
        if (fresh) best.room.clear();
        best.split = fresh ? split : best.split + .55 * (split - best.split);
        best.anchor = pos.immutable();
        best.scan = scan;
        probes++;
        update.accept(best.room);
        return best;
    }

    // A clear centre ray can still cross a doorway. Require both jambs AND a lintel.
    // Test one-block apertures on the dominant horizontal axis, with a short fade at the sill.
    static double separation(WorkshopPath path, Vec3 ears, BlockPos source, Predicate<BlockPos> solid) {
        Vec3 v = source.getCenter().subtract(ears);
        if (v.lengthSqr() > 22 * 22) return 0;
        if (path.blocked() > 0 || path.opening() != null) return Math.min(1, 2 * path.blocked() + path.redirect());
        boolean alongX = Math.abs(v.x) > Math.abs(v.z);
        double length = alongX ? Math.abs(v.x) : Math.abs(v.z);
        if (length < 2 || Math.abs(v.y) > length) return 0;
        int dx = alongX ? 0 : 1, dz = alongX ? 1 : 0;
        for (int i = 1; i <= length - 1; i++) {
            Vec3 point = ears.add(v.scale(i / length));
            BlockPos p = BlockPos.containing(point.x, ears.y + (v.y + 1) * i / length, point.z);
            if (solid.test(p.offset(dx,0,dz)) && solid.test(p.offset(-dx,0,-dz))
                && solid.test(p.above()) && !solid.test(p)) return Math.min(1, i / 2.0);
        }
        return 0;
    }
}
