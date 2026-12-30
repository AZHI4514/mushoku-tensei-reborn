package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.fire.FlameSlice.Hit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SonicBoomTest {
    @Test void pitchLocksTheFlightPlaneEvenAtThePoles() {
        for (double yaw : new double[]{0, 33, 90, 180, 258}) {
            for (double pitch : new double[]{-90, -47, 0, 15, 90}) {
                var e = SonicBoom.edge(yaw, pitch);
                assertEquals(-Math.sin(Math.toRadians(pitch)), e.forward().y(), 1e-10);
                assertEquals(1, e.forward().length(), 1e-10);
                assertEquals(1, e.normal().length(), 1e-10);
                assertEquals(0, e.span().y());
                assertEquals(4, e.offset(1).plus(e.offset(-1).times(-1)).length(), 1e-10);
                var sweep = e.sweep(2, SonicBoom.SPEED, SonicBoom.RANGE);
                var tip = e.forward().times(1.37).plus(e.offset(.875));
                assertNotSame(Hit.MISS, sweep.contact(tip.x(), tip.y(), tip.z(), tip.x(), tip.y(), tip.z()));
                var over = tip.plus(e.normal().times(.3));
                assertSame(Hit.MISS, sweep.contact(over.x(), over.y(), over.z(), over.x(), over.y(), over.z()));
            }
        }
    }

    @Test void lastStepStopsAtThirtyTwoIncludingVerticalAndObliqueShots() {
        assertEquals(16, SonicBoom.RANGE / SonicBoom.SPEED);
        for (double pitch : new double[]{-90, -65, 0, 35, 90}) {
            var e = SonicBoom.edge(18, pitch);
            var step = e.sweep(30, SonicBoom.SPEED, SonicBoom.RANGE);
            var on = e.forward().times(2);
            var off = e.forward().times(2.001);
            assertNotSame(Hit.MISS, step.contact(on.x(), on.y(), on.z(), on.x(), on.y(), on.z()));
            assertSame(Hit.MISS, step.contact(off.x(), off.y(), off.z(), off.x(), off.y(), off.z()));
        }
    }

    @Test void fanDoesNotHitBehindTheCasterAndTestsBetweenTicks() {
        var sweep = SonicBoom.edge(0, 0).sweep(0, SonicBoom.SPEED, SonicBoom.RANGE);
        assertSame(Hit.MISS, sweep.contact(-.5, -.1, -.5, .5, .1, -.2));
        assertSame(Hit.MISS, sweep.contact(1.8, -.05, .1, 2, .05, .2));
        assertNotSame(Hit.MISS, sweep.contact(-.11, -.01, .6, -.1, .01, .61));
    }
}
