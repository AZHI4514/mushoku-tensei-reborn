package com.azhi.mushoku.magic.core.earth;

import com.azhi.mushoku.magic.core.SphereSweep;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RockBulletTest {
    @Test void lastStepCapsTheFrontFaceNotTheCentre() {
        assertEquals(.125, RockBullet.DIAMETER);
        assertEquals(6, RockBullet.DAMAGE);
        assertEquals(0, RockBullet.distance(0));
        for (int step = 1; step < 8; step++) assertEquals(3 * step, RockBullet.distance(step));
        assertEquals(24, RockBullet.distance(8) + RockBullet.RADIUS);
        assertEquals(RockBullet.distance(8), RockBullet.distance(9));
    }

    @Test void fastStoneClipsTheEdgeButNotAnEmptyCorner() {
        double velocity = RockBullet.SPEED;
        double edge = SphereSweep.contact(RockBullet.RADIUS, 0, 0, velocity, .05, -.1, 1, 1, .1, 1.01);
        assertEquals((1 - .0375) / 3, edge, 1e-7);
        assertEquals(Double.POSITIVE_INFINITY, SphereSweep.contact(RockBullet.RADIUS,
                0, 0, velocity, .05, .05, 1, 1, 1, 1.01));
    }

    @Test void chipsSpiralInFasterThenDisappear() {
        assertEquals(1, RockBullet.orbit(-.1));
        assertTrue(1 - RockBullet.orbit(.5) < RockBullet.orbit(.5) - RockBullet.orbit(1));
        assertEquals(0, RockBullet.orbit(1));
        assertEquals(0, RockBullet.orbit(1.1));
    }
}
