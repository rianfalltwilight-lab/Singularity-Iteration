// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class WorkshopMemoryTest {
    @Test void fixedSitesStableAcrossReordering() {
        int[] counts = new int[3], sites = new int[300];
        for (int i=0;i<sites.length;i++) {
            sites[i] = WorkshopMemory.shell(7,i,"HOT","machine.loop.electric_furnace");
            counts[sites[i]]++;
        }
        for (int i=299;i>=0;i--) assertEquals(sites[i],WorkshopMemory.shell(7,i,"HOT","machine.loop.electric_furnace"));
        for(int count:counts) assertTrue(count > 60 && count < 140);
    }
    @Test void onlyReviewedFamilies() {
        assertEquals("steam_boiler",WorkshopMemory.model("machine.loop.steam_boiler"));
        assertEquals("",WorkshopMemory.model("machine.workshop.jam"));
        assertEquals("",WorkshopMemory.model("machine.loop.unknown"));
    }
    @Test void sixHourTrimHasNoRunawayOrDrift() {
        var district = new WorkshopDistrict();
        record Part(String bank, String spectrumKey) implements WorkshopDistrict.Stem {
            public WorkshopMix.Layer layer() { return WorkshopMix.Layer.PROCESS; }
            public float gain() { return .38f; }
            public double distance() { return 9; }
        }
        var a = new Part("a","machine.loop.pipe_flow");
        var b = new Part("b","machine.loop.electric_furnace");
        var pair = java.util.List.of(a,b);
        float stable = 0;
        for(int i=0;i<43200;i++) {
            district.observe(pair);
            float v = district.gain(a);
            assertTrue(v > .24f && v <= a.gain());
            if(i==7200) stable = v;
            if(i>7200) assertEquals(stable,v,.00001f);
        }
    }
}
