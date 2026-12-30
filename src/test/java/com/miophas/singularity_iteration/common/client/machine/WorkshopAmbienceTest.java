// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer;
import com.miophas.singularity_iteration.common.client.machine.WorkshopSource.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WorkshopAmbienceTest {
    record Source(Object bank, Layer layer, Vec3 point, float gain, float pitch) implements WorkshopAmbience.Bed<Source> {
        public Kind kind() { return Kind.CYCLONE; }
        public double distance() { return point.length(); }
        public double score() { return gain; }
        public WorkshopHorizon horizon() { return WorkshopHorizon.MILL; }
        public Source blend(Vec3 p, float g, float r, WorkshopHorizon horizon) { return new Source(bank, layer, p, g, r); }
    }
    private static Source bed(int x, float g, float p) {
        return new Source(x, Layer.AMBIENT, new Vec3(x, 0, -23), g, p);
    }

    @Test void twoBanksAndNearbyMotorsKeepTheirOwnSound() {
        var list = new ArrayList<>(List.of(bed(-10, .2f, 1), bed(10, .18f, 1),
            bed(1, .3f, 1), new Source(1, Layer.GRIND, Vec3.ZERO, .4f, 1)));
        var original = List.copyOf(list);
        assertEquals(2, WorkshopAmbience.fold(list, Vec3.ZERO));
        assertEquals(original, list);
    }

    @Test void aThirdQuieterRoomOnTheOtherSideIsStillLocalized() {
        var a = bed(-12, .20f, 1);
        var b = bed(-10, .18f, 1.1f);
        var c = bed(10, .12f, .8f);
        var list = new ArrayList<>(List.of(a, b, c));
        assertEquals(3, WorkshopAmbience.fold(list, Vec3.ZERO));
        assertEquals(2, list.size());
        assertSame(c, list.getLast());
        Source west = list.getFirst();
        assertEquals(a.bank, west.bank);
        assertEquals((-12 * .04 - 10 * .0324) / .0724, west.point.x, 1e-5);
        assertEquals((.04 + 1.1 * .0324) / .0724, west.pitch, 1e-5);
        assertTrue(west.gain > a.gain && west.gain < a.gain * Math.sqrt(1.5));
        var reverse = new ArrayList<>(List.of(c, b, a));
        WorkshopAmbience.fold(reverse, Vec3.ZERO);
        assertEquals(list, reverse);
    }

    @Test void translatedListenerAndCollinearBanksKeepTwoFiniteAnchors() {
        var voices = new ArrayList<Source>();
        for (int i = 1; i <= 6; i++) voices.add(bed(i, .08f, 1));
        var ears = new Vec3(-24, 0, -23);
        assertEquals(6, WorkshopAmbience.fold(voices, ears));
        assertEquals(2, voices.size());
        for (var v : voices) {
            assertTrue(v.gain >= .08f && v.gain <= .08 * Math.sqrt(1.5));
            assertEquals(1, v.pitch);
            assertTrue(v.point.x >= 1 && v.point.x <= 6);
        }
        voices.clear();
        assertEquals(0, WorkshopAmbience.fold(voices, ears));
        assertTrue(voices.isEmpty());
    }

    @Test void fourMovingRoomsNeverAllocateMoreThanTwoExteriorLoops() {
        var voices = new ArrayList<Source>();
        for (int tick = 0; tick < 7200; tick++) {
            voices.clear();
            for (int i = 0; i < 4; i++) voices.add(bed(7 * i - 10, .12f + .01f * i, .84f + .08f * i));
            if (tick % 2 == 0) Collections.reverse(voices);
            assertEquals(4, WorkshopAmbience.fold(voices, new Vec3(10 * Math.sin(.01 * tick), 1, 1)));
            WorkshopBudget.rank(voices, 6, 2);
            assertEquals(2, voices.size());
            for (var v : voices) {
                assertTrue(v.gain <= .15 * Math.sqrt(1.5));
                assertTrue(v.pitch >= .83 && v.pitch <= 1.09);
            }
        }
    }
}
