// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;
import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorkshopMaskingTest {
    private record Voice(String bank, String spectrumKey, double distance, Layer layer) implements WorkshopDistrict.Stem {
        public float gain() { return .36f; }
    }
    private final WorkshopDistrict mix = new WorkshopDistrict();
    private final Voice steam = new Voice("a","machine.loop.steam_boiler",12,Layer.PROCESS);
    private final Voice pipe = new Voice("b","machine.loop.pipe_flow",12,Layer.PROCESS);

    @Test void sameBankAndRoomBedNeverBuildPressure() {
        for (int i=0;i<240;i++) mix.observe(List.of(steam,new Voice("a","",12,Layer.ROTOR),new Voice("b","",12,Layer.AMBIENT)));
        assertEquals(0,mix.overlap());
    }
    @Test void denseContinuousSoundReleasesAndResets() {
        mix.observe(List.of(steam,pipe));
        assertTrue(mix.overlap() < .08);
        for(int i=0;i<7200;i++) mix.observe(List.of(pipe,steam));
        assertTrue(mix.overlap() > .98);
        assertTrue(mix.gain(pipe) < .8 * pipe.gain() && mix.gain(pipe) > .64 * pipe.gain());
        for(int i=0;i<60;i++) mix.observe(List.of(pipe));
        assertTrue(mix.overlap() < .001);
        mix.observe(List.of(pipe,steam));
        mix.observe(List.of());
        assertEquals(0,mix.overlap());
    }
    @Test void foregroundProtectedWithoutOrderDependence() {
        var near = new Voice("c","machine.loop.pipe_flow",2,Layer.PROCESS);
        var reverse = new WorkshopDistrict();
        for(int i=0;i<100;i++) {
            mix.observe(List.of(near,steam));
            reverse.observe(List.of(steam,near));
        }
        assertEquals(mix.gain(steam),reverse.gain(steam));
        assertTrue(mix.gain(near)>mix.gain(steam));
    }
}
