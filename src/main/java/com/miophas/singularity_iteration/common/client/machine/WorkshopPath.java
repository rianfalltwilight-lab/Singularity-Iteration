// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Direct sound plus one bounded, revalidated route of up to two bends. Never flood-fill rooms or query the audio thread. */
record WorkshopPath(double blocked, int depth, Vec3 opening, double redirect,
                    WorkshopMaterial material, double detail, double bed, double hf, double body, double presence,
                    double gap, int bends, double detour) {
    WorkshopPath(double blocked, int depth, Vec3 opening, double redirect, WorkshopMaterial material,
                 double detail, double bed, double hf) {
        this(blocked, depth, opening, redirect, material, detail, bed, hf, detail, 1, 0, opening == null ? 0 : 1, 0);
    }

    // The mixer already applies detail, bed and distance. Tilt the relevant stems without
    // amplifying an occluded path above its dry energy. EFX applies the air band separately.
    double colour(WorkshopMix.Layer layer) {
        return switch (layer) {
            case ROTOR, CASING, HEATER, PUMP, SPINDLE, COMBUSTION -> Math.clamp(body / detail, .70, 1.24);
            case GRIND, SEPARATE, CUT, EXHAUST, FAN, ROLL, EXTRUDE -> .35 + .65 * presence;
            case PROCESS, NEAR, PRESS -> .66 + .34 * presence;
            default -> 1;
        };
    }

    static final WorkshopPath CLEAR = new WorkshopPath(0, 0, null, 0, WorkshopMaterial.OPEN, 1, 1, 1);
    private static final int SEARCH = 4;

    /** Retain the low, diffuse layer at the machine bank; only mechanical detail follows the opening. */
    Vec3 apparent(Vec3 source) {
        return opening == null ? source : source.lerp(opening, redirect);
    }

    double extraLayers() {
        return (Math.max(0, depth - 1) + .48 * gap) * blocked * (1 - redirect);
    }

    double transientGain() {
        return Math.min(1, detail * (1 - .75 * blocked) * Math.pow(.55, extraLayers()));
    }

    static WorkshopPath trace(Vec3 ears, BlockPos source, Function<BlockPos, VoxelShape> shape, Vec3 previous) {
        return trace(ears, source, shape, p -> WorkshopMaterial.STONE, previous);
    }

    static WorkshopPath trace(Vec3 ears, BlockPos source, Function<BlockPos, VoxelShape> shape,
                              Function<BlockPos, WorkshopMaterial> materials, Vec3 previous) {
        Vec3 target = source.getCenter();
        Vec3 delta = target.subtract(ears);
        Vec3 side = new Vec3(delta.z, 0, -delta.x).normalize().scale(.4);
        var ray = new Ray(source, shape, materials);
        // The centre establishes the door-search plane. All five paths contribute to
        // material response. Offset vertically at both ends to resolve slab gaps.
        ray.sample(ears, target);
        BlockPos first = ray.first;
        Direction face = ray.face;
        if (side.lengthSqr() < .01) side = new Vec3(0, 0, .4);
        ray.sample(ears, target.add(side));
        ray.sample(ears, target.subtract(side));
        Vec3 up = Math.abs(delta.normalize().y) > .9 ? new Vec3(.36, 0, 0) : new Vec3(0, .36, 0);
        ray.sample(ears.add(up), target.add(up));
        ray.sample(ears.subtract(up), target.subtract(up));
        int depth = ray.maxDepth;
        if (depth == 0) return ray.wet ? new WorkshopPath(0, 0, null, 0, WorkshopMaterial.WET_FOAM, .97, 1, .87) : CLEAR;
        double direct = delta.length();
        double cover = ray.coverage / 5;
        if (ray.hits < 5 || direct >= 22 || face == null || cover < .50)
            return ray.result(cover, depth, null, 0, 0, 0);

        // Try the cheapest clear entrance. A small hysteresis prevents equal doors swapping
        // every scan. Previous openings never bypass the collision checks.
        var route = new Route(ears, target, previous, ray);
        boolean vertical = face.getAxis().isVertical();
        Direction across = vertical ? Direction.EAST : face.getClockWise();
        if (!vertical) {
            for (int i = 1; i <= SEARCH; i++) {
                route.window(first.relative(across, -i));
                route.window(first.relative(across, i));
            }
        }
        // A one-cell ceiling obstruction is not evidence of a shaft. Require a real floor
        // around the obstruction before looking for a parallel vertical passage.
        if (!vertical || solid(shape, first.east()) && solid(shape, first.west())
                && solid(shape, first.north()) && solid(shape, first.south())) {
            for (int i = 1; i <= SEARCH; i++) {
                route.bypass(first, across, -i);
                route.bypass(first, across, i);
                if (vertical) {
                    route.bypass(first, Direction.NORTH, -i);
                    route.bypass(first, Direction.NORTH, i);
                }
            }
        }
        if (route.best == null) return ray.result(cover, depth, null, 0, 0, 0);
        double extra = Math.max(0, route.length - direct);
        double weight = Math.clamp((22 - direct) / 6, 0, 1);
        boolean corridor = route.bends == 2;
        double relief = (corridor ? .63 / (1 + .095 * extra) : .76 / (1 + .3 * extra)) * weight;
        double redirect = (corridor ? .89 : .95) * weight;
        return ray.result((1 - relief) * cover, depth, route.best, redirect, route.bends, extra);
    }

    private static boolean solid(Function<BlockPos,VoxelShape> shape, BlockPos p) {
        return shape.apply(p) == Shapes.block();
    }

    private static final class Route {
        private final Vec3 ears, target, previous;
        private final Ray ray;
        private double bestCost = Double.POSITIVE_INFINITY, length;
        private Vec3 best;
        private int bends, windows, paths;

        Route(Vec3 ears, Vec3 target, Vec3 previous, Ray ray) {
            this.ears = ears;
            this.target = target;
            this.previous = previous;
            this.ray = ray;
        }

        void window(BlockPos cell) {
            if (windows >= 4 || solid(ray.shape, cell)) return;
            Vec3 point = cell.getCenter();
            windows++;
            test(point, point, 1);
        }

        void bypass(BlockPos first, Direction axis, int offset) {
            if (paths >= 6 || solid(ray.shape, first.relative(axis, offset))) return;
            // Follow a lane of the voxel grid. A displaced listener need not stand
            // precisely on its centre line; both turns are snapped to that lane.
            var a = axis.getAxis();
            double lane = first.relative(axis, offset).getCenter().get(a);
            Vec3 entry = ears.with(a, lane);
            Vec3 exit = target.with(a, lane);
            if (entry.distanceToSqr(ears) < .16 || exit.distanceToSqr(target) < .16) return;
            if (solid(ray.shape, BlockPos.containing(entry)) || solid(ray.shape, BlockPos.containing(exit))) return;
            paths++;
            test(entry, exit, 2);
        }

        void test(Vec3 entry, Vec3 exit, int turns) {
            double travel = ears.distanceTo(entry) + entry.distanceTo(exit) + exit.distanceTo(target);
            double score = travel + (turns == 2 ? 1.25 : 0)
                - (previous != null && entry.distanceToSqr(previous) < .36 ? .55 : 0);
            if (score >= bestCost || travel > 30) return;
            if (ray.cast(ears, entry, 1) || ray.cast(exit, target, 1)
                || (turns == 2 && ray.cast(entry, exit, 1))) return;
            bestCost = score;
            length = travel;
            bends = turns;
            best = entry;
        }
    }

    private static final class Ray {
        private final BlockPos source;
        private final Function<BlockPos, VoxelShape> shape;
        private final Function<BlockPos, WorkshopMaterial> materials;
        private WorkshopMaterial material = WorkshopMaterial.OPEN;
        private double detail, bed, hf, body, presence, weight, airGap, sumGap;
        private double sumDetail, sumBed, sumHf, sumBody, sumPresence, coverage;
        private int maxDepth, hits;
        private boolean wet;
        private BlockPos first;
        private Direction face;
        private int depth, plane;

        Ray(BlockPos source, Function<BlockPos, VoxelShape> shape, Function<BlockPos, WorkshopMaterial> materials) {
            this.source = source;
            this.shape = shape;
            this.materials = materials;
        }

        void sample(Vec3 from, Vec3 to) {
            detail = bed = hf = body = presence = 1;
            weight = airGap = 0;
            if (!cast(from, to, 3)) return;
            hits++;
            maxDepth = Math.max(maxDepth, depth);
            coverage += weight;
            sumDetail += detail * weight;
            sumBed += bed * weight;
            sumBody += body * weight;
            sumPresence += presence * weight;
            sumHf += hf * weight;
            sumGap += airGap * weight;
        }

        WorkshopPath result(double blocked, int count, Vec3 opening, double redirect, int turns, double extra) {
            // The air space changes only the through-wall component. This is a bounded
            // artistic response to clear spacing, not a measured mass-air-mass resonance.
            double gap = sumGap / coverage;
            double direct = blocked * (1 - redirect);
            double turnHF = turns == 2 ? .76 / (1 + .026 * extra) : 1;
            double loss = turns == 2 ? 1 - .17 * redirect : 1;
            return new WorkshopPath(blocked, count, opening, redirect, material,
                (1 + (sumDetail / coverage - 1) * direct) * loss, 1 + (sumBed / coverage - 1) * blocked,
                Math.max(.06, (1 + (sumHf / coverage * Math.pow(.75, gap) - 1) * direct)
                    * (1 - redirect * (1 - turnHF))) * (wet ? .87 : 1),
                (1 + (sumBody / coverage - 1) * direct) * loss,
                1 + (sumPresence / coverage - 1) * direct, gap, turns, extra);
        }

        boolean cast(Vec3 from, Vec3 to, int limit) {
            depth = 0;
            return BlockGetter.traverseBlocks(from, to, this, (r, p) -> {
                if (p.equals(source)) return r.depth > 0;
                var collision = r.shape.apply(p);
                // Passable wet construction foam is a light spectral veil, never a wall or a doorway.
                if (collision == null) {
                    if (limit > 1) r.wet = true;
                    return null;
                }
                if (collision.isEmpty()) return null;
                var hit = collision.clip(from, to, p);
                if (hit == null) return null;
                if (r.depth == 0) {
                    r.first = p.immutable();
                    r.face = hit.getDirection();
                }
                // Crossing a lateral voxel seam while still in the same wall is not another layer.
                int coordinate = p.get(r.face.getAxis());
                if (r.depth == 0 || coordinate != r.plane) {
                    if (limit > 1) {
                        if (r.depth > 0) {
                            int air = Math.abs(coordinate - r.plane) - 1;
                            if (air > 0) r.airGap += 1 - Math.pow(.5, Math.min(air, 4));
                        }
                        var m = r.materials.apply(p);
                        if (m == WorkshopMaterial.OPEN) m = WorkshopMaterial.STONE;
                        if (r.material == WorkshopMaterial.OPEN) r.material = m;
                        double fill = WorkshopSection.crossing(collision, from, to, p, r.face.getAxis());
                        // Closed panels still form a continuous barrier. A sparse lattice leaks
                        // even where the centre ray touches a post.
                        double seal = switch (m) {
                            case LEAVES -> .20;
                            case FENCE -> .36;
                            default -> .55 + .45 * fill;
                        };
                        r.weight = Math.max(r.weight, seal);
                        r.detail *= 1 + (m.detail() - 1) * seal;
                        r.bed *= 1 + (m.bed() - 1) * seal;
                        r.hf *= 1 + (m.hf() - 1) * seal;
                        r.body *= 1 + (m.body() - 1) * seal;
                        r.presence *= 1 + (m.presence() - 1) * seal;
                    }
                    r.plane = coordinate;
                    r.depth++;
                }
                return r.depth >= limit ? Boolean.TRUE : null;
            }, r -> r.depth > 0);
        }
    }
}
