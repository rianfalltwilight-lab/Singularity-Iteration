// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import static com.miophas.singularity_iteration.common.client.machine.WorkshopMaterial.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

class WorkshopSectionTest {
    private static final Vec3 EARS = new Vec3(.5,.5,4.5);
    private static final BlockPos SOURCE = new BlockPos(0,0,-4);
    private static WorkshopPath wall(VoxelShape shape, WorkshopMaterial material) {
        return WorkshopPath.trace(EARS, SOURCE, p -> p.getZ()==0 ? shape : Shapes.empty(), p -> material, null);
    }

    @Test void shapeThicknessIgnoresGapsAndDirection() {
        var a = Shapes.box(0,0,0,1,1,.125);
        var b = Shapes.box(0,0,.75,1,1,1);
        var ribs = Shapes.or(a,b);
        assertEquals(.375, WorkshopSection.crossing(ribs,EARS,SOURCE.getCenter(),BlockPos.ZERO,Axis.Z),1e-8);
        assertEquals(.375, WorkshopSection.crossing(ribs,SOURCE.getCenter(),EARS,BlockPos.ZERO,Axis.Z),1e-8);
        assertEquals(0, WorkshopSection.crossing(Shapes.empty(),EARS,SOURCE.getCenter(),BlockPos.ZERO,Axis.Z));
    }

    @Test void partialPanelAndOpenLeaf() {
        var pane = wall(Shapes.box(0,0,.44,1,1,.56), GLASS);
        var solid = wall(Shapes.block(), GLASS);
        assertTrue(pane.hf()>solid.hf() && pane.blocked()<solid.blocked());
        assertEquals(WorkshopPath.CLEAR,wall(Shapes.box(0,0,0,.125,1,1),DOOR));
    }

    @Test void verticalSamplesSeeFloorAndCeilingEvenWhenCentreIsClear() {
        var low = wall(Shapes.box(0,0,0,1,.25,1),STONE);
        var high = wall(Shapes.box(0,.75,0,1,1,1),STONE);
        assertEquals(.2,low.blocked(),1e-6);
        assertEquals(low.blocked(),high.blocked(),1e-6);
        assertEquals(STONE,low.material());
        assertTrue(low.hf()>.4 && low.hf()<1);
    }

    @Test void stairRiserChangesTransmissionWhereTheTreadIsAbsent() {
        var step = Shapes.box(0,0,0,1,.25,1);
        var stair = Shapes.or(step,Shapes.box(0,.25,0,1,1,.5));
        assertTrue(wall(stair,STONE).blocked()>wall(step,STONE).blocked());
        assertTrue(wall(stair,STONE).blocked()<1);
    }

    @Test void bandsRemainDistinctAndBounded() {
        var wool = wall(Shapes.block(),WOOL);
        var rock = wall(Shapes.block(),STONE);
        assertTrue(wool.colour(Layer.FAN)<rock.colour(Layer.FAN));
        assertTrue(wool.colour(Layer.CASING)>rock.colour(Layer.CASING));
        assertTrue(wool.bed()>rock.bed() && wool.hf()<rock.hf());
        for (var m : WorkshopMaterial.values()) {
            var path = wall(Shapes.block(),m);
            for (Layer layer : Layer.values()) assertTrue(path.colour(layer)>0 && path.colour(layer)<=1.24);
            assertTrue(m.presence()>0 && m.presence()<=1 && m.body()>0);
        }
    }

    @Test void mixedLayersCommuteForTransmissionAndKeepFirstSurface() {
        var first = WorkshopPath.trace(EARS,SOURCE,p-> Math.abs(p.getZ())<=1 && p.getZ()>=0 ? Shapes.block():Shapes.empty(),
            p -> p.getZ()==1 ? WOOL : STONE,null);
        var second = WorkshopPath.trace(EARS,SOURCE,p-> Math.abs(p.getZ())<=1 && p.getZ()>=0 ? Shapes.block():Shapes.empty(),
            p -> p.getZ()==1 ? STONE : WOOL,null);
        assertEquals(WOOL,first.material());
        assertEquals(STONE,second.material());
        assertEquals(first.body(),second.body(),1e-8);
        assertEquals(first.hf(),second.hf(),1e-8);
    }

    @Test void otherNamespacesDoNotInheritVanillaOverrides() {
        assertSame(OBSIDIAN,specialty(ResourceLocation.fromNamespaceAndPath("minecraft","obsidian")));
        assertNull(specialty(ResourceLocation.fromNamespaceAndPath("sample","obsidian")));
        assertSame(METAL,specialty(ResourceLocation.fromNamespaceAndPath("minecraft","iron_door")));
    }
}
