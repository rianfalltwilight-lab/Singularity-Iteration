// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import static org.junit.jupiter.api.Assertions.*;
import static com.miophas.singularity_iteration.common.client.machine.WorkshopMix.Layer.*;
import org.junit.jupiter.api.Test;

class WorkshopCadenceTest {
    private static WorkshopMotion.Frame bank(long... ids) {
        var f=new WorkshopMotion.Frame();
        for (long id:ids) f.add(id, new WorkshopSource.Mill(true));
        return f;
    }

    @Test void staggeredClocksAndIterationOrderGiveIdenticalMotion() {
        var a=new WorkshopMotion();
        var b=new WorkshopMotion();
        for (int t=0;t<14400;t+=10) {
            a.update(bank(153,271,399),t);
            b.update(bank(271,399,153),t+1950);
            assertEquals(a.pitch(NEAR,1),b.pitch(NEAR,1));
            assertEquals(a.gain(GROUP,.4f),b.gain(GROUP,.4f));
            assertEquals(a.texture(),b.texture(),1e-9);
        }
    }

    @Test void physicalBanksVaryIndependentlyWithinPitchAndGainBounds() {
        var a=new WorkshopMotion();
        var b=new WorkshopMotion();
        double aa=0,bb=0,ab=0;
        float previous=1;
        for (int t=0;t<72000;t+=10) {
            a.update(bank(123),t);
            b.update(bank(456),t);
            double x=a.texture(),y=b.texture();
            aa+=x*x;
            bb+=y*y;
            ab+=x*y;
            float pitch=a.pitch(NEAR,1);
            assertTrue(Math.abs(pitch-previous)<.001);
            assertTrue(Math.abs(pitch-1)<.004);
            assertTrue(Math.abs(a.gain(NEAR,1)-1)<.024);
            assertEquals(0,a.gain(NEAR,0));
            previous=pitch;
        }
        assertTrue(aa>100 && bb>100);
        assertTrue(Math.abs(ab/Math.sqrt(aa*bb))<.25);
    }

    @Test void emptyAndHeldRotorsNeverInventFeedOrShiftAlarmAndBed() {
        var a=new WorkshopMotion();
        var held=new WorkshopMotion.Frame();
        held.add(512,new WorkshopSource.Cyclone(1,false,true));
        for (int t=0;t<1300;t+=10) {
            a.update(held,t);
            assertEquals(0,a.texture(),1e-12);
            assertEquals(0,a.gain(GRIND,0));
        }
        a.update(bank(512),1300);
        assertTrue(a.response()>0);
        float alarm=a.pitch(JAM,1),bed=a.pitch(AMBIENT,1);
        for(int t=1310;t<2400;t+=10) {
            a.update(bank(512),t);
            assertEquals(alarm,a.pitch(JAM,1));
            assertEquals(bed,a.pitch(AMBIENT,1));
            assertEquals(1f,a.gain(AMBIENT,1));
            assertEquals(1f,a.gain(JAM,1));
        }
        a.update(bank(),2400);
        assertEquals(0,a.load());
        assertEquals(0,a.texture());
        assertEquals(0,a.response());
    }

    @Test void bankChangesGiveBriefOppositeResponsesAndNoDuplicateScan() {
        var a=new WorkshopMotion();
        a.update(bank(1),0);
        a.update(bank(1,2,3),10);
        double up=a.response();
        assertTrue(up>0);
        a.update(bank(1),10);
        assertEquals(up,a.response());
        for(int t=20;t<500;t+=10) a.update(bank(1,2,3),t);
        assertEquals(0,a.response(),1e-9);
        a.update(bank(1),500);
        assertTrue(a.response()<0);
        a.update(bank(1),600);
        assertEquals(0,a.texture());
        assertEquals(0,a.response());
    }

    @Test void completionAttenuationIsLocalBoundedAndRecoversAfterPause() {
        var fast=new WorkshopCadence();
        var slow=new WorkshopCadence();
        assertEquals(1f,fast.hit(0));
        float level=1;
        for(int i=1;i<=400;i++) {
            float next=fast.hit(i*5);
            assertTrue(next<=level && next>=.63f);
            assertEquals(1f,slow.hit(i*200));
            level=next;
        }
        assertEquals(.63f,level,1e-5);
        assertEquals(1f,fast.hit(2300));
        assertEquals(1f,fast.hit(0));
    }
}
