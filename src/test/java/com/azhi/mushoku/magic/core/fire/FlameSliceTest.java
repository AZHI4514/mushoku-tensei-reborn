package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.fire.FlameSlice.Edge;
import com.azhi.mushoku.magic.core.fire.FlameSlice.Hit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlameSliceTest {
    private static final Edge EDGE = new Edge(new Vector(0, 0, 1), new Vector(1, 0, 0), new Vector(0, 1, 0));

    @Test void fixedSpanReachAndCurvedTips() {
        assertEquals(4, EDGE.offset(1).x() - EDGE.offset(-1).x(), 1e-9);
        assertEquals(10, FlameSlice.RANGE);
        assertEquals(10, FlameSlice.DAMAGE);
        assertEquals(0, EDGE.offset(0).length());
        assertTrue(EDGE.offset(-1).z() < -.5 && EDGE.offset(1).y() > .25);
        assertEquals(1, FlameSlice.opening(FlameSlice.SPEED));
    }

    @Test void diagonalEdgeIsNeitherASphereNorACentreRay() {
        var sweep = EDGE.sweep(5);
        assertNotSame(Hit.MISS, sweep.contact(1.91, .37, .12, 1.97, .40, .17));
        assertSame(Hit.MISS, sweep.contact(1.91, -.1, .12, 1.97, .05, .17));
        assertSame(Hit.MISS, sweep.contact(2.1, .37, .12, 2.2, .4, .17));
        assertSame(Hit.MISS, sweep.contact(-.1, .3, .12, .1, .4, .17));
    }

    @Test void firstTickSpreadsFromEyeWithoutHittingBehindOrSkippingAnAdjacentPane() {
        var sweep = EDGE.sweep(0);
        assertSame(Hit.MISS, sweep.contact(-2, -.1, -.8, 2, .4, -.11));
        assertSame(Hit.MISS, sweep.contact(1.85, .25, .08, 1.96, .39, .13));
        assertEquals((.28 - .09) / 1.25, sweep.contact(-.1, -.1, .28, .1, .1, .29).time(), 1e-8);
        assertTrue(sweep.contact(.94, .16, .31, .95, .2, .32).u() > .8);
    }

    @Test void clipsBetweenSectionEndpointsEvenWhenOneAxisIsParallel() {
        var hit = EDGE.sweep(2.5).contact(.122, -.01, .5, .124, .01, .501);
        assertTrue(hit.time() > .32 && hit.time() < .34);
        assertTrue(hit.u() > 0 && hit.u() < .125);
        var vertical = new Edge(new Vector(0, -1, 0), new Vector(0, 0, 1), new Vector(1, 0, 0));
        assertEquals(hit.time(), vertical.sweep(2.5).contact(-.01, -.501, .122, .01, -.5, .124).time(), 1e-10);
    }

    @Test void obliqueSweepsCoverEverySectionThroughoutTravel() {
        var diagonal = new Edge(new Vector(1, 2, -2).unit(), new Vector(2, -1, 0).unit(),
                new Vector(2, 4, 5).unit());
        for (double distance : new double[] {0, 2.5}) {
            var sweep = diagonal.sweep(distance);
            for (int i = -64; i <= 64; i++) {
                double u = i / 64.0;
                for (int n = 1; n <= 10; n++) {
                    double t = .1 * n;
                    Vector p = diagonal.offset(u).times(distance == 0 ? t : 1)
                            .plus(diagonal.forward().times(t * FlameSlice.SPEED));
                    var hit = sweep.contact(p.x(), p.y(), p.z(), p.x(), p.y(), p.z());
                    assertTrue(hit.time() >= 0 && hit.time() <= t, () -> "missed " + p + " at " + t);
                    assertTrue(Math.abs(hit.u()) <= 1.000001);
                }
            }
        }
    }

    @Test void allThreeModesWindUpAndCutWithAVisiblePalm() {
        for (int duration : new int[]{100, 40, 5}) {
            assertEquals(0, FlameSlice.pose(0, duration).lift());
            var raised = FlameSlice.pose(duration * .86, duration);
            var cut = FlameSlice.pose(duration, duration);
            assertTrue(raised.coil() > .8 && cut.coil() < 0 && cut.turn() < raised.turn());
            assertTrue(raised.sky() > 0 && cut.sky() < 0 && cut.reach() == 1);
            assertEquals(CastingPose.Pose.REST, CastingPose.Handoff.IDLE.followThrough(10, cut));
        }
    }
}
