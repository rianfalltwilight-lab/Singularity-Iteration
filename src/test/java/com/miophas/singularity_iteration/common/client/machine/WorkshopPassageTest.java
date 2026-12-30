// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

class WorkshopPassageTest {
    private final Set<BlockPos> blocks = new HashSet<>();
    private static final Vec3 EARS = new Vec3(.5,1.62,5.5);
    private static final BlockPos MOTOR = new BlockPos(0,0,-5);

    private void rooms() {
        for (int y=0;y<4;y++) {
            for (int x=-2;x<=2;x++) for(int z=-1;z<=0;z++) blocks.add(new BlockPos(x,y,z));
            for(int z=-7;z<=7;z++) for (int x : new int[]{-3,3}) blocks.add(new BlockPos(x,y,z));
        }
    }
    private void door(int x,int z,boolean open) {
        for(int y=0;y<2;y++) {
            var p=new BlockPos(x,y,z);
            if (open) blocks.remove(p); else blocks.add(p);
        }
    }
    private WorkshopPath test(Vec3 previous) {
        return WorkshopPath.trace(EARS,MOTOR,p->blocks.contains(p)?Shapes.block():Shapes.empty(),previous);
    }

    @Test void twoDoorsAndMiddlePassageMustAllBeOpen() {
        rooms();
        var closed=test(null);
        assertNull(closed.opening());
        door(-3,5,true);
        assertNull(test(null).opening());
        door(-3,-5,true);
        var left=test(null);
        assertEquals(2,left.bends());
        assertEquals(-3.5,left.opening().x);
        assertEquals(8,left.detour(),.001);
        assertTrue(left.hf()>closed.hf() && left.hf()<1);
        assertTrue(left.apparent(MOTOR.getCenter()).x < -1);
        door(-4,0,false);
        assertNull(test(left.opening()).opening());
        door(-4,0,true);
        assertEquals(left,test(null));
        door(-3,5,false);
        assertNull(test(left.opening()).opening());
    }

    @Test void equallyLongRoutesKeepPreviousEntranceUntilClosed() {
        rooms();
        door(3,5,true); door(3,-5,true);
        var right=test(null);
        assertEquals(4.5,right.opening().x);
        door(-3,5,true); door(-3,-5,true);
        assertEquals(right.opening(),test(right.opening()).opening());
        door(3,-5,false);
        assertEquals(-3.5,test(right.opening()).opening().x);
    }

    @Test void straightHoleWinsOverExistingCorridor() {
        rooms();
        door(3,5,true); door(3,-5,true);
        var right=test(null);
        door(0,0,true); door(0,-1,true);
        assertEquals(WorkshopPath.CLEAR,test(right.opening()));
    }

    @Test void parallelShaftNeedsOpenLandingAtBothEnds() {
        for (int x=-4;x<=4;x++) for (int z=-4;z<=4;z++) blocks.add(new BlockPos(x,3,z));
        var source = new BlockPos(0,0,0);
        Vec3 top = new Vec3(.5,6.5,.5);
        var hole = new BlockPos(2,3,0);
        blocks.remove(hole);
        var shaft = WorkshopPath.trace(top,source,p->blocks.contains(p)?Shapes.block():Shapes.empty(),null);
        assertEquals(2,shaft.bends());
        assertEquals(2.5,shaft.opening().x);
        blocks.add(new BlockPos(2,1,0));
        var shut = WorkshopPath.trace(top,source,p->blocks.contains(p)?Shapes.block():Shapes.empty(),shaft.opening());
        assertNull(shut.opening());
    }

    @Test void spacingHasDiminishingReturnsWithoutInventingAnotherWall() {
        double last=0;
        for (int gap=0;gap<=3;gap++) {
            int second=-1-gap;
            var wall=WorkshopPath.trace(EARS,MOTOR,p->p.getZ()==0||p.getZ()==second?Shapes.block():Shapes.empty(),null);
            assertEquals(2,wall.depth());
            assertEquals(1-Math.pow(.5,gap),wall.gap(),1e-6);
            assertTrue(wall.extraLayers()>last && wall.extraLayers()<1.5);
            last=wall.extraLayers();
        }
    }

    @Test void boundedSearchDoesNotChaseRemoteOpenings() {
        rooms();
        var probes=new AtomicInteger();
        var path=WorkshopPath.trace(EARS,MOTOR,p->{
            probes.incrementAndGet();
            return blocks.contains(p)?Shapes.block():Shapes.empty();
        },null);
        assertNull(path.opening());
        assertTrue(probes.get()<200);
    }
}
