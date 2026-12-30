package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static com.azhi.mushoku.magic.core.IcicleEdge.*;
import static org.junit.jupiter.api.Assertions.*;

class IcicleEdgeTest {
    @Test void clipsBothTipsAndExcludesTheirOuterNeighbours() {
        var south = sweep(0, SPEED);
        for (int i = -4; i <= 4; ++i) {
            assertEquals(Math.abs(i) <= 2 ? .5 : MISS, south.contact(i - .5, .5, i + .5, 1.5));
        }
        assertEquals(.2, south.contact(2.499, .2, 3, 1), 1e-8);
        assertEquals(MISS, south.contact(-3, .2, -2.5, 1));
        assertEquals(MISS, south.contact(-.5, -1, .5, 0));
    }

    @Test void fastSweepIncludesExactRangeAndDoesNotExtendIt() {
        assertEquals(11, DAMAGE);
        assertEquals(32, RANGE);
        assertEquals(20, RANGE / SPEED, 1e-9);
        assertEquals(5, WIDTH);
        for (int yaw = 0; yaw < 360; ++yaw) {
            var s = sweep(yaw, SPEED);
            double x = s.x() * SPEED, z = s.z() * SPEED;
            double dx = Math.copySign(.02, x), dz = Math.copySign(.02, z);
            assertEquals(SPEED, s.contact(Math.min(x, x + dx), Math.min(z, z + dz),
                    Math.max(x, x + dx), Math.max(z, z + dz)), 1e-7, "yaw " + yaw);
            assertEquals(MISS, s.contact((x * 1.01) - .001, (z * 1.01) - .001,
                    (x * 1.01) + .001, (z * 1.01) + .001));
        }
    }

    @Test void diagonalCornersUseActualBladeAndNotTheBoundingBox() {
        var s = sweep(-45, SPEED);
        assertEquals(Math.sqrt(.5), s.contact(.5, .5, 1.5, 1.5), 1e-7);
        assertEquals(MISS, s.contact(2.4, -1.4, 2.7, -1.2));
        assertEquals(MISS, s.contact(1.8, 1.8, 2.2, 2.2));
        assertEquals(1, s.nextX());
        assertEquals(1, s.nextZ());
        for (int yaw = -180; yaw <= 180; ++yaw) {
            var a = sweep(yaw, SPEED);
            var b = sweep(yaw + 180, SPEED);
            assertEquals(1, Math.max(Math.abs(a.nextX()), Math.abs(a.nextZ())));
            assertEquals(a.nextX(), -b.nextX());
            assertEquals(a.nextZ(), -b.nextZ());
        }
    }

    @Test void spinIsSmoothBetweenTicksAndFragmentsFallAndShrink() {
        assertTrue(spin(1.5) > spin(1) && spin(1.5) < spin(2));
        assertTrue(spin(20) > 2 * Math.PI);
        for (int i = 0; i < 38; i++) {
            var start = fragment(i, 0);
            var mid = fragment(i, SHATTER_TICKS * .5);
            var end = fragment(i, SHATTER_TICKS);
            assertEquals(1, start.scale());
            assertEquals(.5, end.scale());
            assertNotEquals(start.turn(), end.turn());
            assertTrue(mid.y() > (start.y() + end.y()) * .5);
            assertTrue(Math.hypot(end.x(), end.z()) > .3);
        }
    }
}
