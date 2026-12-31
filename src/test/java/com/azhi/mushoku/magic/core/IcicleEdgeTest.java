package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static com.azhi.mushoku.magic.core.IcicleEdge.*;
import static org.junit.jupiter.api.Assertions.*;

class IcicleEdgeTest {
    private static Sweep level(double yaw) {
        return new Sweep(CastGeometry.look(yaw, 0), SPEED);
    }

    private static double contact(Sweep sweep, double x0, double z0, double x1, double z1) {
        return sweep.contact(x0, -.5, z0, x1, .5, z1);
    }

    @Test void clipsBothTipsAndExcludesTheirOuterNeighbours() {
        var south = level(0);
        for (int i = -4; i <= 4; ++i) {
            assertEquals(Math.abs(i) <= 2 ? .5 : MISS, contact(south, i - .5, .5, i + .5, 1.5));
        }
        assertEquals(.2, contact(south, 2.499, .2, 3, 1), 1e-8);
        assertEquals(MISS, contact(south, -3, .2, -2.5, 1));
        assertEquals(MISS, contact(south, -.5, -1, .5, 0));
    }

    @Test void fastSweepIncludesExactRangeAndDoesNotExtendIt() {
        assertEquals(11, DAMAGE);
        assertEquals(32, RANGE);
        assertEquals(20, RANGE / SPEED, 1e-9);
        assertEquals(5, WIDTH);
        for (int yaw = 0; yaw < 360; ++yaw) {
            var s = level(yaw);
            double x = s.aim().forward().x() * SPEED, z = s.aim().forward().z() * SPEED;
            double dx = Math.copySign(.02, x), dz = Math.copySign(.02, z);
            assertEquals(SPEED, contact(s, Math.min(x, x + dx), Math.min(z, z + dz),
                    Math.max(x, x + dx), Math.max(z, z + dz)), 1e-7, "yaw " + yaw);
            assertEquals(MISS, contact(s, (x * 1.01) - .001, (z * 1.01) - .001,
                    (x * 1.01) + .001, (z * 1.01) + .001));
        }
    }

    @Test void diagonalCornersUseActualBladeAndNotTheBoundingBox() {
        var s = level(-45);
        assertEquals(Math.sqrt(.5), contact(s, .5, .5, 1.5, 1.5), 1e-7);
        assertEquals(MISS, contact(s, 2.4, -1.4, 2.7, -1.2));
        assertEquals(MISS, contact(s, 1.8, 1.8, 2.2, 2.2));
    }

    @Test void tiltedPlaneIsClippedInPathDistanceAtEveryYawEvenAtThePoles() {
        for (int yaw = 0; yaw < 360; yaw += 7) {
            for (int pitch : new int[]{-90, -79, -45, -12, 12, 45, 79, 90}) {
                var aim = CastGeometry.look(yaw, pitch);
                var sweep = new Sweep(aim, SPEED);
                int sign = pitch < 0 ? 1 : -1;
                assertEquals(sign, (int) Math.signum(aim.forward().y()));
                for (double side : new double[]{-2.49, 0, 2.49}) {
                    var p = aim.forward().times(SPEED).plus(aim.right().times(side));
                    double y = p.y() + .01 * sign;
                    assertEquals(SPEED, sweep.contact(p.x() - .01, Math.min(p.y(), y), p.z() - .01,
                            p.x() + .01, Math.max(p.y(), y), p.z() + .01), 1e-7);
                    double later = p.y() + .001 * sign;
                    assertEquals(MISS, sweep.contact(p.x() - .01, Math.min(later, y), p.z() - .01,
                            p.x() + .01, Math.max(later, y), p.z() + .01));
                }
            }
        }
    }

    @Test void pitchDoesNotShrinkTheSpanOrTurnItsBoundsIntoAHit() {
        var up = new Sweep(CastGeometry.look(0, -90), SPEED);
        assertEquals(.75, up.contact(2.49, .75, -.1, 3, 1, .1), 1e-8);
        assertEquals(MISS, up.contact(2.5, .75, -.1, 3, 1, .1));
        assertEquals(MISS, up.contact(-.2, .75, .01, .2, 1, .1));
        var down = new Sweep(CastGeometry.look(0, 45), SPEED);
        assertEquals(MISS, down.contact(-.5, -.1, .8, .5, 0, 1));
        assertEquals(.8 * Math.sqrt(2), down.contact(-.5, -1, .8, .5, 0, 1), 1e-8);
    }

    @Test void contiguousRowsEnterInOrderEvenAcrossATickBoundary() {
        for (int yaw : new int[]{0, -30, 30}) {
            var sweep = level(yaw);
            // Consecutive full-width rows are clipped by the leading tip on oblique shots.
            double lead = Math.abs(sweep.aim().right().z()) * WIDTH * .5;
            double dz = sweep.aim().forward().z();
            double z = lead + .25;
            assertEquals(.25 / dz, contact(sweep, -4, z, 4, z + 1), 1e-7);
            assertEquals(1.25 / dz, contact(sweep, -4, z + 1, 4, z + 2), 1e-7);
            assertEquals(MISS, contact(sweep, -4, z + 2, 4, z + 3));
            z -= SPEED * dz;
            assertEquals(2.25 / dz - SPEED, contact(sweep, -4, z + 2, 4, z + 3), 1e-7);
        }
    }

    @Test void risingBladeEntersBothCellsAtTheActualHeight() {
        // Start 3.405 above the floor. The shared face is at 3.915 and the
        // blade reaches the next height just after it, inside the second cell.
        var sweep = new Sweep(CastGeometry.look(0, -Math.toDegrees(Math.atan(.51))), SPEED);
        assertEquals(0, sweep.contact(-.5, -.405, 0, .5, .595, 1));
        assertEquals(Math.hypot(1, .51), sweep.contact(-.5, -.405, 1, .5, .595, 2), 1e-7);
        assertEquals(.595 / sweep.aim().forward().y(), sweep.contact(-.5, .595, 1, .5, 1.595, 2), 1e-7);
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
