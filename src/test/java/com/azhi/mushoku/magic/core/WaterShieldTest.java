package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.fire.ExodusFlame.Sweep;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaterShieldTest {
    private final WaterShield wall = new WaterShield(0);
    private static final double MISS = Double.POSITIVE_INFINITY;

    @Test void hollowFrontFacesBothWaysAndRearStaysOpen() {
        assertEquals(.35, wall.ray(0, 0, 0, 0, 0, 10), 1e-9);
        assertEquals(.65, wall.ray(0, 0, 10, 0, 0, -10), 1e-9);
        assertEquals(.675, wall.ray(0, 0, -10, 0, 0, 20), 1e-9);
        assertEquals(MISS, wall.ray(0, 0, -10, 0, 0, 12));
        assertEquals(MISS, wall.ray(0, 0, 1, 0, 0, 1));
        assertEquals(MISS, wall.ray(0, 0, 5, 0, 0, -1));
        assertEquals(MISS, wall.ray(3.501, 0, -5, 0, 0, 10));
        assertEquals(MISS, wall.ray(0, 3.501, -5, 0, 0, 10));
        assertEquals(MISS, wall.ray(0, -.501, -5, 0, 0, 10));
        assertEquals(.5, wall.ray(3.5, 0, -5, 0, 0, 10), 1e-9);
        assertEquals(1, wall.ray(0, -.5, 0, 0, 0, WaterShield.RIM), 1e-9);
    }

    @Test void rotateOpeningAndCatchOverheadFire() {
        var tilted = new WaterShield(37);
        var n = CastGeometry.look(37, 0).forward();
        assertEquals(.325, tilted.contact(n.x() * 7, 0, n.z() * 7,
                new Sweep(-10 * n.x(), 0, -10 * n.z(), .25, .25)), 1e-8);
        assertEquals(MISS, tilted.ray(-7 * n.x(), 0, -7 * n.z(), 7 * n.x(), 0, 7 * n.z()));
        assertEquals(.75, tilted.ray(0, 5, 0, 0, -2, 0), 1e-8);
        assertEquals(.5, wall.ray(0, 3.5, -1, 0, 0, 2), 1e-8);
    }

    @Test void projectilesCanGrowOrClipAnOpenRim() {
        assertEquals(.8, wall.contact(0, 0, 1.5, new Sweep(0, 0, 1.25, 0, 1.25)), 1e-8);
        assertEquals(.625, wall.contact(0, 0, 2, new Sweep(0, 0, 2, .25, .25)), 1e-8);
        assertEquals(.2, wall.distance(3.5, 0, -.2), 1e-9);
        assertEquals(.1, wall.distance(0, -.6, WaterShield.RIM), 1e-9);
        assertEquals(MISS, wall.contact(0, 0, -6, new Sweep(0, 0, 6, 1, 1)));
    }

    @Test void glancingFireballTouchesExactlyOnce() {
        var sweep = new Sweep(1, 0, 0, .25, .25);
        assertEquals(.5, wall.contact(-.5, 0, 3.75, sweep), 1e-6);
        assertEquals(MISS, wall.contact(-.5, 0, 3.75001, sweep));
        assertEquals(.5, wall.contact(-.5, -.75, WaterShield.RIM, sweep), 3e-4);
    }

    @Test void bladeTipAndOpeningFanMeetTheCurvedWall() {
        var blade = FlameSlice.aimed(0, 0);
        var tip = wall.slice(4.5, 0, 2, blade, 1.25);
        assertTrue(tip.time() < 1 && tip.u() > .5);
        assertEquals(MISS, wall.slice(5.61, 0, 0, blade, 1.25).time());
        assertTrue(wall.slice(0, 0, 3, blade, 0).time() < 1);
    }

    @Test void twelveSecondsExactly() {
        assertFalse(WaterShield.active(-1));
        assertTrue(WaterShield.active(0));
        assertTrue(WaterShield.active(239));
        assertFalse(WaterShield.active(240));
    }
}
