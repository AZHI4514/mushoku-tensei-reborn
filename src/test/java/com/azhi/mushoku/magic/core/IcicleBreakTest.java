package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class IcicleBreakTest {
    @Test void twoDistinctConesStayWithinReachAndShareTheCentre() {
        assertEquals(32, IcicleBreak.RANGE);
        assertEquals(7, IcicleBreak.SHARDS);
        assertEquals(2, IcicleBreak.ROUNDS);
        assertEquals(10, IcicleBreak.INTERVAL);
        assertEquals(20, IcicleBreak.END);
        assertEquals(14, IcicleBreak.ROUNDS * IcicleBreak.DAMAGE);
        assertEquals(3, IcicleBreak.POWER);
        for (double distance : new double[]{.01, 3.5, 16, 32}) {
            var directions = new HashSet<IcicleBreak.Fan>();
            for (boolean last : new boolean[]{false, true}) {
                double x = 0, y = 0;
                for (int i = 0; i < 7; i++) {
                    var p = IcicleBreak.fan(i, distance, last);
                    assertTrue(p.forward() > 0 && p.forward() < distance);
                    var radius = Math.hypot(p.right(), p.up());
                    assertEquals(i == 0 ? 0 : Math.min(1.35, .115 * distance), radius, 1e-9);
                    assertTrue(Math.hypot(radius, p.forward()) < distance);
                    if (i > 0) assertTrue(directions.add(p));
                    x += p.right();
                    y += p.up();
                }
                assertEquals(0, x, 1e-9);
                assertEquals(0, y, 1e-9);
            }
        }
    }

    @Test void debrisStartsAtContactFallsAndShrinksWithoutFrameRateDependence() {
        for (int i = 0; i < 48; i++) {
            var start = IcicleBreak.fragment(i, 0, true);
            assertTrue(start.x() == 0 && start.y() == 0 && start.z() == 0 && start.scale() == 1);
            var mid = IcicleBreak.fragment(i, 5, true);
            var end = IcicleBreak.fragment(i, 10, true);
            assertEquals(.75, mid.scale());
            assertEquals(.5, end.scale());
            assertTrue(2 * mid.y() > end.y());
            assertEquals(2 * mid.x(), end.x(), 1e-9);
            assertEquals(2 * mid.z(), end.z(), 1e-9);
            assertEquals(end, IcicleBreak.fragment(i, 50, true));
        }
    }
}
