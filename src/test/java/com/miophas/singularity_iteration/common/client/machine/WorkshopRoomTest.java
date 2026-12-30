// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static com.miophas.singularity_iteration.common.client.machine.WorkshopMaterial.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.HashSet;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WorkshopRoomTest {
    private static final Vec3 EARS = new Vec3(.5, -58.38, .5);
    private static final Function<BlockPos, WorkshopMaterial> FLOOR = p -> p.getY() <= -61 ? STONE : OPEN;

    private static Function<BlockPos, WorkshopMaterial> room(int radius, int back, int ceiling, WorkshopMaterial m) {
        return p -> {
            if (Math.abs(p.getX()) > radius || p.getZ() < -back || p.getZ() > radius) return OPEN;
            if (Math.abs(p.getX()) == radius || p.getZ() == -back || p.getZ() == radius
                || p.getY() == ceiling) return m;
            return FLOOR.apply(p);
        };
    }

    @Test void bareFloorNeverCreatesAnIndoorTailAndOpenSpaceUsesBoundedDistinctCells() {
        var r = new WorkshopRoom();
        var visited = new HashSet<BlockPos>();
        r.update(EARS, p -> {
            assertTrue(visited.add(p.immutable()));
            assertTrue(p.getY() >= -59);
            return FLOOR.apply(p);
        });
        assertEquals(168, visited.size());
        assertEquals("open", r.key());
        assertEquals(0, r.enclosure());
        assertEquals(.10, r.wet(), 1e-6);
        r.clear();
        r.update(EARS, room(4, 11, 100, STONE));
        assertEquals("open", r.key());
        assertTrue(r.enclosure() < .2);
        r.clear();
        r.update(EARS, p -> p.getY() == -55 ? STONE : OPEN);
        assertEquals("open", r.key());
    }

    @Test void largerHardRoomsRingLongerAndWoolAbsorbsReflections() {
        var small = new WorkshopRoom();
        var hall = new WorkshopRoom();
        var treated = new WorkshopRoom();
        small.update(EARS, room(4, 11, -55, STONE));
        hall.update(EARS, room(9, 13, -50, STONE));
        treated.update(EARS, room(9, 13, -50, WOOL));
        assertEquals("small", small.key());
        assertEquals("hall", hall.key());
        assertEquals("treated", treated.key());
        assertEquals(1, hall.enclosure(), 1e-6);
        assertTrue(hall.decay() > small.decay() && hall.wet() > small.wet());
        assertTrue(treated.decay() < hall.decay() && treated.wet() < hall.wet());
        assertTrue(treated.damping() > hall.damping());
    }

    @Test void stationaryEditsAndListenerMotionBothChangeTheMixSmoothly() {
        var r = new WorkshopRoom();
        var hall = room(9, 13, -50, GLASS);
        r.update(EARS, FLOOR);
        r.update(EARS, hall);
        double entered = r.wet();
        assertTrue(entered > .10 && entered < .70);
        for (int i = 0; i < 10; i++) r.update(EARS, hall);
        assertEquals("hall", r.key());
        double inside = r.wet();
        assertTrue(inside > entered);
        var outside = EARS.add(-32, 0, 0);
        r.update(outside, hall);
        assertTrue(r.wet() < inside && r.wet() > .10);
        for (int i = 0; i < 12; i++) r.update(outside, hall);
        assertEquals("open", r.key());
        assertEquals(.10, r.wet(), .001);
        r.clear();
        assertEquals(.15, r.decay(), 1e-6);
        assertEquals(0, r.enclosure());
        r.update(EARS, hall);
        assertEquals("hall", r.key());
    }

    private WorkshopRoom furnished(int ceiling, int top, WorkshopMaterial shell) {
        var hall = room(10, 10, ceiling, shell);
        var r = new WorkshopRoom();
        var visited = new HashSet<BlockPos>();
        r.update(EARS, p -> {
            assertTrue(visited.add(p.immutable()));
            if (Math.max(Math.abs(p.getX()), Math.abs(p.getZ())) == 3 && p.getY() <= top) return METAL;
            return hall.apply(p);
        });
        assertTrue(visited.size() <= WorkshopRoom.MAX_SAMPLES);
        return r;
    }

    @Test void standingEquipmentShortensTailWithoutLoweringTheRoof() {
        var empty = furnished(-48, -61, STONE);
        var low = furnished(-48, -60, STONE);
        var full = furnished(-48, -59, STONE);
        assertEquals(0, empty.fill());
        assertTrue(low.fill() > 0 && low.fill() < full.fill());
        assertEquals(1, full.fill());
        assertEquals(empty.height(), full.height());
        assertTrue(empty.decay() > low.decay() && low.decay() > full.decay());
        assertTrue(empty.wet() > full.wet() && empty.diffusion() < full.diffusion());
        assertTrue(full.reflectionDelay() < empty.reflectionDelay());
    }

    @Test void rigidPartitionAtBothLevelsIsNotCountedAsClutter() {
        var partition = furnished(-48, -56, STONE);
        assertEquals(0, partition.fill());
        assertTrue(partition.decay() < furnished(-48, -61, STONE).decay());
    }

    @Test void roofHeightControlsFirstReturnIndependentlyOfMaterial() {
        var shortRoom = furnished(-56, -61, STONE);
        var tall = furnished(-48, -61, STONE);
        var timber = furnished(-48, -61, WOOD);
        assertTrue(shortRoom.reflectionDelay() < tall.reflectionDelay());
        assertEquals(tall.reflectionDelay(), timber.reflectionDelay());
        assertTrue(tall.decay() > timber.decay() && timber.damping() > tall.damping());
    }

    @Test void resetRemovesDensityAndAllEffectParametersStayInRange() {
        for (var m : WorkshopMaterial.values()) {
            var r = furnished(-48, -59, m);
            assertTrue(r.diffusion() >= 0 && r.diffusion() <= 1);
            assertTrue(r.reflectionDelay() > 0 && r.reflectionDelay() <= .3);
            assertTrue(r.damping() >= 0 && r.damping() <= 1);
            r.clear();
            assertEquals(0, r.fill());
            assertEquals(0, r.height());
            assertEquals(.006, r.reflectionDelay());
        }
    }
}
