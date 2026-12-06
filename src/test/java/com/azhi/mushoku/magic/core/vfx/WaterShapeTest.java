package com.azhi.mushoku.magic.core.vfx;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaterShapeTest {
    private final Vector normal = new Vector(0,0,1);
    private final Vector direct = new Vector(0,0,-1);

    @Test void normalIncidenceIsContinuous() {
        var shape = WaterShape.onFace(direct,normal,15);
        var near = WaterShape.onFace(new Vector(1e-9,0,-1),normal,15);
        assertEquals(shape.rim(0,3).x(),near.rim(0,3).x(),1e-8);
        assertEquals(0,shape.rim(1,3).z());
    }

    @Test void downstreamLobeReverses() {
        for (int sign : new int[]{-1,1}) {
            var shape = WaterShape.onFace(new Vector(.8*sign,0,-.6),normal,2);
            assertTrue((shape.rim(0,3).length()-shape.rim(Math.PI,3).length())*sign > .2);
        }
    }

    @Test void spreadThenWetMarkFades() {
        assertTrue(WaterShape.radius(0)<WaterShape.radius(1.5));
        assertEquals(.35, WaterShape.radius(3), 1e-9);
        assertTrue(WaterShape.sheetAlpha(0)>WaterShape.sheetAlpha(5));
        assertEquals(0,WaterShape.sheetAlpha(8));
        assertTrue(WaterShape.wetAlpha(8)>WaterShape.wetAlpha(14));
        assertEquals(0,WaterShape.wetAlpha(20));
    }

    @Test void streamsMoveInwardAndMultiplyDuringChant() {
        assertTrue(WaterShape.streamCount(10) < WaterShape.streamCount(90));
        double first = WaterShape.streamPhase(0, 2);
        double next = WaterShape.streamPhase(0, 3);
        assertTrue(WaterShape.streamPoint(0, next).length() < WaterShape.streamPoint(0, first).length());
        assertEquals(0, WaterShape.streamPoint(0, 1).length());
        assertTrue(WaterShape.streamPhase(0, 16) > 1);
    }

    @Test void palmModelFormsDuringFinalTwentyTicks() {
        assertEquals(0, WaterShape.formationScale(79));
        assertTrue(WaterShape.formationScale(80) > 0);
        assertTrue(WaterShape.formationScale(99) > WaterShape.formationScale(80));
        assertEquals(1, WaterShape.formationScale(100));
    }

    @Test void trailFadesAndGapsWidenTowardsTail() {
        double previousGap = 0;
        for (int dash = 0; dash < WaterShape.TRAIL_DASHES; dash++) {
            double start = WaterShape.dashStart(dash), end = WaterShape.dashEnd(dash);
            double gap = WaterShape.dashStart(dash + 1) - end;
            assertTrue(start < end && end <= 0.8);
            assertTrue(gap > previousGap);
            assertTrue(WaterShape.trailWidth(start) > WaterShape.trailWidth(end));
            assertTrue(WaterShape.trailAlpha(start) > WaterShape.trailAlpha(end));
            previousGap = gap;
        }
    }

    @Test void deterministicDropsLeaveSurfaceAndFall() {
        for (Vector n : new Vector[]{normal,new Vector(0,1,0)}) {
            var shape = WaterShape.onFace(n.times(-1),n,345);
            for (int i=0;i<12;i++) {
                var v = shape.velocity(i);
                assertEquals(v,shape.velocity(i));
                assertTrue(v.z()*n.z()+v.y()*n.y()>0);
                assertTrue(WaterShape.droplet(v,20).y()<WaterShape.droplet(v,10).y());
            }
        }
    }

    @Test void sharedLimitsClipAndRecover() {
        assertEquals(300,ParticleBudget.available(301,0,0,true));
        assertEquals(0,ParticleBudget.available(5,300,50,false));
        assertEquals(1,ParticleBudget.available(4,180,1999,true));
        assertEquals(0,ParticleBudget.available(4,181,2000,true));
        assertEquals(4,ParticleBudget.available(4,181,1996,true));
        assertEquals(119,ParticleBudget.available(300,181,2000,false));
    }
}
