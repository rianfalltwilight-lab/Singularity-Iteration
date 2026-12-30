// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

class WorkshopPathTest {
    private static final BlockPos MILL = new BlockPos(2, -60, -8);
    private static final Vec3 EARS = new Vec3(2.5, -58.38, .5);
    private final Set<BlockPos> blocks = new HashSet<>(Set.of(MILL));

    private void wall(int z) {
        for (int x = -6; x < 10; x++) for (int y = -60; y <= -57; y++)
            blocks.add(new BlockPos(x, y, z));
    }

    private void open(int x, int z) {
        for (int y = -60; y <= -58; y++) blocks.remove(new BlockPos(x, y, z));
    }

    private WorkshopPath path(Vec3 listener, Vec3 previous) {
        return WorkshopPath.trace(listener, MILL, p -> blocks.contains(p) ? Shapes.block() : Shapes.empty(), previous);
    }

    @Test void layeredConstructionFiltersOnlyTheObstructedPart() {
        wall(-4);
        wall(-5);
        var path = WorkshopPath.trace(EARS, MILL, p -> blocks.contains(p) ? Shapes.block() : Shapes.empty(),
            p -> p.getZ() == -4 ? WorkshopMaterial.WOOD : WorkshopMaterial.REINFORCED, null);
        assertEquals(2, path.depth());
        assertEquals(WorkshopMaterial.WOOD, path.material());
        assertEquals(WorkshopMaterial.WOOD.hf() * WorkshopMaterial.REINFORCED.hf(), path.hf(), .001);
        assertTrue(path.detail() < 1 && path.bed() < 1);
        open(4, -4);
        open(3, -5);
        open(4, -5);
        var leak = WorkshopPath.trace(EARS, MILL, p -> blocks.contains(p) ? Shapes.block() : Shapes.empty(),
            p -> WorkshopMaterial.REINFORCED, null);
        assertTrue(leak.hf() > .9 && leak.detail() > .9);
    }

    @Test void wetFoamFiltersWithoutBecomingAFullPartition() {
        var wet = WorkshopPath.trace(EARS, MILL, p -> p.getZ() == -4 ? null : Shapes.empty(),
            p -> WorkshopMaterial.WET_FOAM, null);
        assertEquals(WorkshopMaterial.WET_FOAM, wet.material());
        assertEquals(0, wet.depth());
        assertTrue(wet.hf() < 1 && wet.hf() > WorkshopMaterial.FOAM_WALL.hf());
        assertEquals(0, wet.blocked());
    }

    @Test void singleDoubleAndTripleWallsKeepTheBedButRemoveRhythm() {
        assertEquals(WorkshopPath.CLEAR, path(EARS, null));
        wall(-4);
        var single = path(EARS, null);
        assertEquals(1, single.depth());
        assertEquals(1, single.blocked());
        assertNull(single.opening());
        assertEquals(MaceratorMix.at(8, 25, 1), MaceratorMix.at(8, 25, single));
        wall(-5);
        var two = path(EARS, null);
        assertEquals(2, two.depth());
        assertTrue(two.transientGain() < single.transientGain());
        var a = MaceratorMix.at(4, 8, single);
        var b = MaceratorMix.at(4, 8, two);
        assertTrue(b.ambient() > 0 && b.ambient() < a.ambient());
        assertTrue(b.near() / a.near() < b.ambient() / a.ambient());
        wall(-6);
        wall(-7);
        assertEquals(3, path(EARS, null).depth());
    }

    @Test void offsetOpeningMustConnectBothLegsAndCannotSurviveClosing() {
        wall(-4);
        open(4, -4);
        var leak = path(EARS, null);
        assertNotNull(leak.opening());
        assertTrue(leak.blocked() > .2 && leak.blocked() < .8);
        assertTrue(leak.apparent(MILL.getCenter()).x > 4);
        wall(-5);
        assertNull(path(EARS, leak.opening()).opening());
        // The return leg slopes left across the second layer.
        open(3, -5);
        open(4, -5);
        assertNotNull(path(EARS, null).opening());
        wall(-4);
        assertNull(path(EARS, leak.opening()).opening());
    }

    @Test void doorLeafUsesRealCollisionAndAWindowOutsideSearchDoesNotLeak() {
        wall(-4);
        open(7, -4);
        assertNull(path(EARS, null).opening());
        open(2, -4);
        assertEquals(WorkshopPath.CLEAR, path(EARS, null));
        var closed = WorkshopPath.trace(EARS, MILL, p -> blocks.contains(p) ? Shapes.block()
            : p.getZ() == -4 && p.getX() == 2 ? Shapes.box(0, 0, 0, 1, 1, .1875) : Shapes.empty(), null);
        // A closed 3/16 leaf intersects every sample, but its transmission differs from a full cube.
        // Sloping rays can cross a horizontal voxel boundary within the leaf.
        assertTrue(closed.blocked() >= .55 && closed.blocked() <= .55 + .45 * .1875 + 1e-8);
        assertEquals(1, closed.depth());
        assertEquals(0, closed.redirect());
        assertTrue(closed.hf() < 1);
        assertNull(closed.opening());
        var open = WorkshopPath.trace(EARS, MILL, p -> blocks.contains(p) ? Shapes.block()
            : p.getZ() == -4 && p.getX() == 2 ? Shapes.box(0, 0, 0, .1875, 1, 1) : Shapes.empty(), null);
        assertEquals(WorkshopPath.CLEAR, open);
    }

    @Test void farFieldSkipsDetoursAndNoOpenPathThroughCeiling() {
        wall(-4);
        open(4, -4);
        var outside = path(new Vec3(2.5, -58.38, 17.5), null);
        assertNull(outside.opening());
        assertEquals(1, outside.blocked());
        var far = MaceratorMix.at(4, 25, outside);
        assertEquals(0, far.near());
        assertEquals(0, far.group());
        assertTrue(far.ambient() > 0);
        blocks.add(MILL.above(2));
        assertNull(path(MILL.getCenter().add(0, 5, 0), null).opening());
    }
}
