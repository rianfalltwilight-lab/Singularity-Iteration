// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * One listener estimate per scan, independent of machine count. Paired horizontal rays distinguish low clutter
 * from full-height walls. Short foot-level probes include single-block machines. Five overhead samples keep a beam, a courtyard or the floor from faking a room.
 * All samples are refreshed on the next scan, including when the listener stands still.
 */
final class WorkshopRoom {
    private static final int SIDE = 16, DIAGONAL = 11, HEIGHT = 12;
    static final int MAX_SAMPLES = 8 * (SIDE + DIAGONAL) - 8 + 5 * HEIGHT + 8 * 6;
    private double enclosure, decay = .15, wet = .10, damping = .35;
    private double size, absorption, fill, height;
    double fill() { return fill; }
    double height() { return height; }
    double reflectionDelay() { return .006 + .021 * size + .009 * height - .004 * fill; }
    double diffusion() { return .65 + .30 * fill + .05 * absorption; }
    private boolean initialized;

    void clear() {
        initialized = false;
        enclosure = size = absorption = height = fill = 0;
        decay = .15;
        wet = .10;
        damping = .35;
    }

    double enclosure() { return enclosure; }
    double decay() { return decay; }
    double wet() { return wet; }
    double damping() { return damping; }

    String key() {
        if (enclosure < .4) return "open";
        if (absorption > .50) return "treated";
        return size >= .5 ? "hall" : "small";
    }

    void update(ClientLevel level, Vec3 ears) {
        update(ears, p -> {
            var material = WorkshopMaterial.at(level, p);
            if (material == WorkshopMaterial.OPEN || material == WorkshopMaterial.WET_FOAM) return material;
            var chunk = level.getChunkSource().getChunk(p.getX() >> 4, p.getZ() >> 4, false);
            if (chunk == null) return WorkshopMaterial.OPEN;
            var shape = chunk.getBlockState(p).getCollisionShape(level, p);
            if (shape == net.minecraft.world.phys.shapes.Shapes.block()) return material;
            // Test the actual cross-section at ear height, including opened door leaves.
            Vec3 a, b;
            if (p.getX() != (int)Math.floor(ears.x) && p.getZ() != (int)Math.floor(ears.z)
                || Math.abs(p.getX() - (int)Math.floor(ears.x)) > 1
                || Math.abs(p.getZ() - (int)Math.floor(ears.z)) > 1
                || p.getY() <= (int)Math.floor(ears.y)) {
                a = ears.add(0, p.getY() - Math.floor(ears.y), 0);
                b = new Vec3(p.getX()+.5, a.y, p.getZ()+.5);
            } else {
                a = new Vec3(p.getX()+.5, ears.y, p.getZ()+.5);
                b = p.getCenter();
            }
            return shape.clip(a, b.add(b.subtract(a).normalize()), p) == null ? WorkshopMaterial.OPEN : material;
        });
    }

    // The sample position is scratch storage and must not escape the callback.
    void update(Vec3 ears, Function<BlockPos, WorkshopMaterial> material) {
        BlockPos origin = BlockPos.containing(ears);
        var sample = new BlockPos.MutableBlockPos();
        double roof = 0, rise = 0, absorbed = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (Math.abs(dx) + Math.abs(dz) > 1) continue;
            for (int step = 1; step <= HEIGHT; step++) {
                sample.set(origin.getX() + dx, origin.getY() + step, origin.getZ() + dz);
                var m = material.apply(sample);
                if (m == WorkshopMaterial.OPEN) continue;
                double weight = coverage(m);
                roof += weight;
                rise += weight * step;
                absorbed += weight * m.absorption();
                break;
            }
        }
        double overhead = rise / Math.max(1, roof);
        double sides = 0, distance = 0, clutter = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int axes = Math.abs(dx) + Math.abs(dz);
            if (axes == 0) continue;
            int limit = axes == 1 ? SIDE : DIAGONAL;
            int near = limit + 1;
            WorkshopMaterial face = WorkshopMaterial.OPEN;
            for (int i = 1; i <= limit; i++) {
                sample.set(origin.getX()+dx*i, origin.getY(), origin.getZ()+dz*i);
                face = material.apply(sample);
                if (face != WorkshopMaterial.OPEN) { near = i; break; }
            }
            int boundary = near;
            var lower = face;
            // Start beyond the overhead cross. Never look over an adjacent wall or through a low roof.
            if (overhead > 2 && near >= 2 && near <= limit) {
                for (int i = 2; i <= limit; i++) {
                    sample.set(origin.getX()+dx*i, origin.getY()+2, origin.getZ()+dz*i);
                    var upper = material.apply(sample);
                    if (upper == WorkshopMaterial.OPEN) continue;
                    if (i >= near + 2) {
                        boundary = i;
                        face = upper;
                    }
                    break;
                }
            }
            if (boundary > limit) continue;
            double weight = coverage(face);
            sides += weight;
            distance += weight * boundary * (axes == 1 ? 1 : Math.sqrt(2));
            absorbed += weight * face.absorption();
            double obstruction = boundary > near ? coverage(lower) : 0;
            if (roof > 0 && obstruction < 1) {
                for (int i = 1; i <= Math.min(6, near - 2); i++) {
                    sample.set(origin.getX()+dx*i, origin.getY()-1, origin.getZ()+dz*i);
                    var low = material.apply(sample);
                    if (low == WorkshopMaterial.OPEN) continue;
                    obstruction = Math.max(obstruction, .62 * coverage(low));
                    break;
                }
            }
            clutter += weight * obstruction;
        }
        double closed = sides / 8 * (.14 + .86 * roof / 5);
        double width = Math.clamp((distance / Math.max(1, sides) - 3) / 8, 0, 1);
        double tall = Math.clamp((overhead - 2) / 9, 0, 1);
        double span = .60 * width + .24 * tall + .16 * width * tall;
        double density = clutter / 8;
        double loss = absorbed / Math.max(1, sides + roof);
        // Target values are artistic room controls, not a measurement of physical RT60.
        double alpha = initialized ? .43 : 1;
        initialized = true;
        enclosure += alpha * (closed - enclosure);
        height += alpha * (tall - height);
        fill += alpha * (density - fill);
        size += alpha * (span - size);
        absorption += alpha * (loss - absorption);
        decay += alpha * (.15 + closed * (.46 + 1.86 * span) * (1 - .90 * loss) * (1 - .64 * density) - decay);
        wet += alpha * (.10 + closed * (.36 + .62 * span) * (1 - .93 * loss) * (1 - .52 * density) - wet);
        damping += alpha * (.15 + .86 * loss + .25 * density + .20 * (1 - closed) - damping);
        damping = Math.clamp(damping, 0, 1);
    }

    private static double coverage(WorkshopMaterial m) {
        return switch (m) {
            case FENCE, LEAVES -> .20;
            case FABRIC -> .12;
            case WET_FOAM -> .35;
            case DOOR -> .70;
            default -> 1;
        };
    }
}
