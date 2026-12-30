// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import static com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorkshopDistrictTest {
    record Stem(Layer layer, float gain, double distance, String bank) implements WorkshopDistrict.Stem {}
    private final WorkshopDistrict district = new WorkshopDistrict();
    private final Stem lead = new Stem(ROTOR,.42f,3,"mill");
    private final Stem neighbour = new Stem(HEATER,.23f,11,"heat");
    private final Stem bed = new Stem(AMBIENT,.20f,26,"distant");

    @Test void foregroundReservesSpaceButLeavesTheDistantBed() {
        for (int i=0;i<30;i++) district.observe(List.of(lead,neighbour,bed));
        assertEquals(lead.gain(),district.gain(lead));
        assertEquals(.66,district.gain(neighbour)/neighbour.gain(),.001);
        assertEquals(.90,district.gain(bed)/bed.gain(),.001);
        var shared = new Stem(GROUP,.20f,12,"mill");
        assertEquals(shared.gain(),district.gain(shared));
    }

    @Test void wallsAndDistanceCannotClaimTheForegroundByThemselves() {
        var muffled = new Stem(ROTOR,.05f,1,"behind");
        var far = new Stem(HEATER,.50f,15,"hall");
        district.observe(List.of(muffled,far,bed));
        assertEquals(0,district.focus());
        assertEquals(bed.gain(),district.gain(bed));
    }

    @Test void equidistantBanksCrossWithoutAttenuation() {
        var other = new Stem(PUMP,.41f,3,"next");
        for(int i=0;i<80;i++) district.observe(i%2==0?List.of(lead,other):List.of(other,lead));
        assertEquals(lead.gain(),district.gain(lead));
        assertEquals(other.gain(),district.gain(other));
    }

    @Test void sustainedDetailIsBoundedOverAnHourAndReleasesGradually() {
        var grinding = new Stem(GRIND,.52f,3,"mill");
        var mix=List.of(grinding,lead);
        district.observe(mix);
        assertTrue(district.gain(grinding)>.995*grinding.gain());
        for(int i=1;i<7200;i++) district.observe(mix);
        assertEquals(.84,district.gain(grinding)/grinding.gain(),.0001);
        assertEquals(lead.gain(),district.gain(lead));
        district.observe(List.of(bed));
        assertTrue(district.sustained()>.9 && district.sustained()<1);
        for(int i=0;i<160;i++) district.observe(List.of(bed));
        assertTrue(district.sustained()<.002);
        district.observe(List.of());
        assertEquals(0,district.focus());
        assertEquals(0,district.sustained());
    }

    @Test void repeatedEntryNeverBoostsAnAdmittedLayer() {
        for (Layer layer : Layer.values()) {
            var candidate = new Stem(layer,.3f,13,"next");
            district.observe(List.of(lead,candidate));
            assertTrue(district.gain(candidate)>0 && district.gain(candidate)<=candidate.gain());
        }
        district.reset();
        assertEquals(neighbour.gain(),district.gain(neighbour));
    }
}
