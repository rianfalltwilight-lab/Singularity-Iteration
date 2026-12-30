// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WorkshopRemoteTest {
    private static final Vec3 EARS = new Vec3(.5,1.62,4.5);
    private static final BlockPos SOURCE = new BlockPos(0,0,-6);

    @Test void clearRayNeedsBothJambsAndLintel() {
        var clear = WorkshopPath.CLEAR;
        assertEquals(0, WorkshopRemote.separation(clear, EARS, SOURCE, p -> false));
        assertEquals(0, WorkshopRemote.separation(clear, EARS, SOURCE, p -> p.getZ()==0 && p.getX()!=0));
        assertEquals(0, WorkshopRemote.separation(clear, EARS, SOURCE, p -> p.getZ()==0 && p.getX()>0));
        assertEquals(1, WorkshopRemote.separation(clear, EARS, SOURCE,
            p -> p.getZ()==0 && (p.getX()!=0 || p.getY()>=2)));
        assertEquals(1, WorkshopRemote.separation(clear, new Vec3(4.5,1.62,.5), new BlockPos(-6,0,0),
            p -> p.getX()==0 && (p.getZ()!=0 || p.getY()>=2)));
    }

    @Test void blockedAndFarPathsAvoidExtraShapeLookups() {
        var path = new WorkshopPath(1,1,null,0,WorkshopMaterial.GLASS,1,1,.6);
        assertEquals(1, WorkshopRemote.separation(path,EARS,SOURCE,p -> fail()));
        assertEquals(0, WorkshopRemote.separation(path,EARS,SOURCE.north(25),p -> fail()));
    }

    @Test void budgetSharesStemsAndPreservesBothRoomsWhenOrderReverses() {
        var cache = new WorkshopRemote();
        cache.begin();
        var a = cache.sample(SOURCE,1,r -> {});
        var b = cache.sample(SOURCE.east(),1,r -> {});
        assertNotEquals(a.slot,b.slot);
        assertSame(a,cache.sample(SOURCE,1,r -> fail()));
        assertNull(cache.sample(SOURCE.west(),1,r -> fail()));
        assertEquals(2,cache.probes());
        cache.begin();
        assertSame(b,cache.sample(SOURCE.east(),1,r -> {}));
        assertSame(a,cache.sample(SOURCE,1,r -> {}));
    }

    @Test void crossingFadesOnceAndResetInvalidatesOldTail() {
        var cache = new WorkshopRemote();
        cache.begin();
        assertNull(cache.sample(SOURCE,0,r -> fail()));
        cache.sample(SOURCE,1,r -> {});
        double last = 1;
        for (int i=0;i<5;i++) {
            cache.begin();
            var e=cache.sample(SOURCE,0,r -> {});
            assertNotNull(e);
            assertTrue(e.split()<last);
            last=e.split();
        }
        assertEquals(Math.pow(.45,5),last,1e-9);
        cache.begin();
        assertNull(cache.sample(SOURCE,0,r -> fail()));
        cache.sample(SOURCE,1,r -> {});
        cache.clear();
        assertNull(cache.sample(SOURCE,0,r -> fail()));
    }

    @Test void hardRoomCarriesMoreReturnAndExtraLayersReduceIt() {
        var cache = new WorkshopRemote();
        cache.begin();
        var hard = cache.sample(SOURCE,1,r -> r.update(EARS,p -> WorkshopMaterial.STONE));
        var soft = cache.sample(SOURCE.east(),1,r -> r.update(EARS,p -> WorkshopMaterial.WOOL));
        var wall = new WorkshopPath(1,1,null,0,WorkshopMaterial.STONE,1,1,.5);
        var thick = new WorkshopPath(1,3,null,0,WorkshopMaterial.STONE,1,1,.2);
        assertTrue(hard.send(wall)>soft.send(wall));
        assertTrue(hard.send(thick)<hard.send(wall));
        cache.begin();
        cache.begin();
        var fresh=cache.sample(SOURCE,1,r -> r.update(EARS,p -> WorkshopMaterial.OPEN));
        assertEquals(0,fresh.send(wall));
    }
}
