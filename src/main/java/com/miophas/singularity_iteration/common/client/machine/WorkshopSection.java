// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Project the solid length actually crossed onto the wall normal. No world or shape cache. */
final class WorkshopSection {
    private WorkshopSection() {}

    static double crossing(VoxelShape shape, Vec3 from, Vec3 to, BlockPos p, Direction.Axis normal) {
        if (shape == Shapes.block()) return 1;
        double x = from.x - p.getX(), y = from.y - p.getY(), z = from.z - p.getZ();
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        double[] length = {0};
        shape.forAllBoxes((x0,y0,z0,x1,y1,z1) -> {
            // Disjoint voxel boxes. Use half-open ownership when travelling along a shared plane.
            if (dx == 0 && (x < x0 || x >= x1) || dy == 0 && (y < y0 || y >= y1)
                    || dz == 0 && (z < z0 || z >= z1)) return;
            double enter = 0, exit = 1;
            if (dx != 0) {
                enter = Math.max(enter, ((dx > 0 ? x0 : x1) - x) / dx);
                exit = Math.min(exit, ((dx > 0 ? x1 : x0) - x) / dx);
            }
            if (dy != 0) {
                enter = Math.max(enter, ((dy > 0 ? y0 : y1) - y) / dy);
                exit = Math.min(exit, ((dy > 0 ? y1 : y0) - y) / dy);
            }
            if (dz != 0) {
                enter = Math.max(enter, ((dz > 0 ? z0 : z1) - z) / dz);
                exit = Math.min(exit, ((dz > 0 ? z1 : z0) - z) / dz);
            }
            length[0] += Math.max(0, exit - enter);
        });
        return Math.min(1, length[0] * Math.abs(normal.choose(dx,dy,dz)));
    }
}
