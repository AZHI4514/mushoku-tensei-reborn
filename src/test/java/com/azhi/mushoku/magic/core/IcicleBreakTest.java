package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IcicleBreakTest {
    @Test void sevenLargeIciclesConvergeInOneFlight() {
        assertEquals(32, IcicleBreak.RANGE);
        assertEquals(7, IcicleBreak.SHARDS);
        assertEquals(2, IcicleBreak.SPEED);
        assertEquals(14, IcicleBreak.DAMAGE);
        assertEquals(3, IcicleBreak.POWER);
        assertEquals(10, IcicleBreak.SHATTER_TICKS);
        for (int i = 0; i < 7; i++)
            assertTrue(IcicleBreak.length(i) >= 3, "Undersized icicle " + i);
        for (double distance : new double[]{.01, 3.5, 16, 32}) {
            assertEquals(0, IcicleBreak.spread(distance, 0));
            assertEquals(0, IcicleBreak.spread(distance, 1));
            assertEquals(Math.min(1.65, .145 * distance), IcicleBreak.spread(distance, .5));
            for (int i = 1; i < 16; i++) {
                double t = i / 16.0;
                double width = IcicleBreak.spread(distance, t);
                assertTrue(width > 0 && Math.hypot(distance * t, width) <= distance);
            }
        }
    }

    @Test void debrisStartsAtContactFallsAndShrinksWithoutFrameRateDependence() {
        for (int i = 0; i < 48; i++) {
            var start = IcicleBreak.fragment(i, 0);
            assertTrue(start.x() == 0 && start.y() == 0 && start.z() == 0 && start.scale() == 1);
            var mid = IcicleBreak.fragment(i, 5);
            var end = IcicleBreak.fragment(i, 10);
            assertEquals(.75, mid.scale());
            assertEquals(.5, end.scale());
            assertTrue(2 * mid.y() > end.y());
            assertEquals(2 * mid.x(), end.x(), 1e-9);
            assertEquals(2 * mid.z(), end.z(), 1e-9);
            assertEquals(end, IcicleBreak.fragment(i, 50));
        }
    }
}
