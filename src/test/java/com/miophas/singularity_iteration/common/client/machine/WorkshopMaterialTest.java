// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static com.miophas.singularity_iteration.common.client.machine.WorkshopMaterial.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.HashSet;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class WorkshopMaterialTest {
    @Test void constructionProductsKeepTheirOwnMaterialDespiteDisguisesAndSharedSoundTypes() {
        assertSame(REINFORCED, si("block_construction_wall"));
        assertSame(ALLOY_GLASS, si("block_alloy_glass"));
        assertSame(FOAM_WALL, si("block_cf_wall"));
        assertSame(WET_FOAM, si("block_construction_foam"));
        assertNull(specialty(ResourceLocation.fromNamespaceAndPath("another_mod", "build/block_cf_wall")));
        assertSame(CONCRETE, specialty(ResourceLocation.fromNamespaceAndPath("minecraft", "white_concrete")));
        assertNull(specialty(ResourceLocation.fromNamespaceAndPath("minecraft", "white_concrete_powder")));
        assertSame(FENCE, specialty(ResourceLocation.fromNamespaceAndPath("minecraft", "iron_bars")));
    }

    @Test void detailAndBedAreRelativeToStoneAndAbsorptionIsIndependent() {
        assertEquals(1, STONE.detail());
        assertEquals(1, STONE.bed());
        assertTrue(WOOD.detail() > STONE.detail() && WOOD.bed() > STONE.bed());
        assertTrue(REINFORCED.detail() < CONCRETE.detail() && CONCRETE.detail() < STONE.detail());
        assertTrue(ALLOY_GLASS.detail() < GLASS.detail() && ALLOY_GLASS.hf() < GLASS.hf());
        assertTrue(FOAM_WALL.detail() < WET_FOAM.detail());
        assertTrue(WOOL.absorption() > FOAM_WALL.absorption());
        assertTrue(WOOL.absorption() > REINFORCED.absorption());
        assertTrue(FENCE.hf() > DOOR.hf() && DOOR.hf() > METAL.hf());
        var keys = new HashSet<String>();
        for (var m : WorkshopMaterial.values()) {
            assertTrue(keys.add(m.key()));
            assertTrue(m.detail() > 0 && m.bed() > 0);
            assertTrue(m.hf() >= 0 && m.hf() <= 1);
            assertTrue(m.absorption() >= 0 && m.absorption() <= 1);
        }
    }

    private WorkshopMaterial si(String block) {
        return specialty(ResourceLocation.fromNamespaceAndPath("mio_icif", "build/" + block));
    }
}
