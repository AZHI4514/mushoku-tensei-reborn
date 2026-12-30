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
        assertEquals(24, FlameSlice.RANGE);
        assertEquals(1.25, FlameSlice.SPEED);
        assertEquals(5, FlameSlice.DAMAGE);
        assertEquals(0, EDGE.offset(0).length());
        assertTrue(EDGE.offset(-1).z() < -.5 && EDGE.offset(1).z() < -.5);
        assertEquals(1, FlameSlice.opening(FlameSlice.SPEED));
    }

    @Test void levelShotsStayAtEyeHeightAtAnyYaw() {
        for (double yaw : new double[]{-90, 0, 37, 90, 180, 270, 451.5}) {
            var edge = FlameSlice.aimed(yaw, 0);
            assertEquals(0, edge.forward().y(), 0.0);
            assertEquals(1, edge.forward().length(), 1e-12);
            assertEquals(1, edge.span().length(), 1e-12);
            assertEquals(0, edge.span().x() * edge.forward().x() + edge.span().z() * edge.forward().z(), 1e-12);
            for (int i = -8; i <= 8; i++) assertEquals(0, edge.offset(i / 8.0).y(), 1e-12);
        }
    }

    @Test void centreLineCanPassEitherSideOfAOneBlockOpening() {
        for (int yaw = 0; yaw < 360; yaw += 90) {
            var edge = FlameSlice.aimed(yaw, 0);
            for (int sign : new int[]{-1, 1}) {
                var seam = edge.forward().times(18).plus(edge.span().times(.5 * sign));
                var clear = seam.plus(edge.span().times(.01 * sign));
                var blocked = seam.plus(edge.span().times(-.01 * sign));
                assertSame(Hit.MISS, edge.block(clear.x(), 0, clear.z(), 24), "Centre line inside 1x1 gap");
                assertNotSame(Hit.MISS, edge.block(seam.x(), 0, seam.z(), 24), "Seam between solid blocks");
                assertNotSame(Hit.MISS, edge.block(blocked.x(), 0, blocked.z(), 24), "Centre line inside wall");
            }
        }
    }

    @Test void obliqueShotMustClearBothCornersOfTheOpening() {
        var edge = FlameSlice.aimed(-45, 0);
        // The centre moves along x = z. A unit block reaches that line when |x - z| <= 1.
        assertSame(Hit.MISS, edge.block(5.01, 0, 4, 24));
        assertSame(Hit.MISS, edge.block(4, 0, 5.01, 24));
        assertNotSame(Hit.MISS, edge.block(4.99, 0, 4, 24));
        assertNotSame(Hit.MISS, edge.block(4, 0, 4.99, 24));
    }

    @Test void pitchedCentreClearsTheJambEvenWhenTheWideBladeTouchesIt() {
        for (int sign : new int[]{-1, 1}) {
            var edge = FlameSlice.aimed(0, -45 * sign);
            assertEquals(sign * Math.sqrt(.5), edge.forward().y(), 1e-12);
            assertSame(Hit.MISS, edge.block(0, 5.01 * sign, 4, 10));
            assertNotSame(Hit.MISS, edge.block(0, 4.99 * sign, 4, 10));
            assertSame(Hit.MISS, edge.block(.51, 4 * sign, 4, 10));
            assertEquals((3.5 * Math.sqrt(2) - FlameSlice.THICKNESS) / 10,
                    edge.block(0, 4 * sign, 4, 10).time(), 1e-10);
            var vertical = FlameSlice.aimed(37, -90 * sign);
            assertSame(Hit.MISS, vertical.block(0, 4 * sign, .501, 10));
            assertSame(Hit.MISS, vertical.block(0, -4 * sign, 0, 10));
            assertEquals(.341, vertical.block(0, 4 * sign, 0, 10).time(), 1e-10);
        }
    }

    @Test void finalQuarterBlockClipsBothMotionAndDamage() {
        var sweep = EDGE.sweep(23.75);
        assertEquals(.25, FlameSlice.step(23.75));
        assertEquals(0, FlameSlice.step(24));
        assertNotSame(Hit.MISS, sweep.contact(-.1, 0, .25, .1, 1, .5));
        assertSame(Hit.MISS, sweep.contact(-.1, 0, .251, .1, 1, .5));
        assertSame(Hit.MISS, sweep.contact(-.1, 0, .8, .1, 1, .9));
    }

    @Test void fullWidthHitsAtOneHeightOnly() {
        var sweep = EDGE.sweep(5);
        assertNotSame(Hit.MISS, sweep.contact(1.91, -.1, .12, 1.97, .05, .17));
        assertSame(Hit.MISS, sweep.contact(1.91, .37, .12, 1.97, .40, .17));
        assertSame(Hit.MISS, sweep.contact(2.1, -.1, .12, 2.2, .05, .17));
        assertSame(Hit.MISS, sweep.contact(-.1, .3, .12, .1, .4, .17));
    }

    @Test void firstTickSpreadsFromEyeWithoutHittingBehindOrSkippingAnAdjacentFace() {
        var sweep = EDGE.sweep(0);
        assertSame(Hit.MISS, sweep.contact(-2, -.1, -.8, 2, .4, -.11));
        assertSame(Hit.MISS, sweep.contact(1.85, -.01, .08, 1.96, .01, .13));
        assertEquals((.28 - .09) / 1.25, sweep.contact(-.1, -.1, .28, .1, .1, .29).time(), 1e-8);
        assertTrue(sweep.contact(.94, -.01, .31, .95, .01, .32).u() > .8);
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
