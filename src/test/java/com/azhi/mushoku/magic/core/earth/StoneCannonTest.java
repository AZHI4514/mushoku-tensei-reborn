package com.azhi.mushoku.magic.core.earth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StoneCannonTest {
    @Test void frontReachesFortyEightOnlyOnLastStep() {
        assertEquals(.5, StoneCannon.RADIUS * 2);
        assertEquals(80, StoneCannon.SPEED * 20);
        assertEquals(14, StoneCannon.DAMAGE);
        assertEquals(0, StoneCannon.distance(-.1));
        for (int i = 1; i <= 11; ++i) assertEquals(i * 4, StoneCannon.distance(i));
        assertEquals(48, StoneCannon.distance(12) + StoneCannon.RADIUS);
        assertEquals(48, StoneCannon.distance(13) + StoneCannon.RADIUS);
    }

    @Test void chipsSlowFallAndLeaveNoResidue() {
        assertEquals(0, StoneCannon.travel(0), 1e-9);
        assertEquals(0, StoneCannon.fall(0), 1e-9);
        double speed = 1;
        double drop = 0;
        for (int i = 1; i <= StoneCannon.DUST_TICKS; ++i) {
            double next = StoneCannon.travel(i) - StoneCannon.travel(i - 1);
            double gravity = StoneCannon.fall(i) - StoneCannon.fall(i - 1);
            assertTrue(next > 0 && next < speed);
            assertTrue(gravity > drop);
            assertTrue(StoneCannon.fade(i) <= StoneCannon.fade(i - 1));
            speed = next;
            drop = gravity;
        }
        assertEquals(1, StoneCannon.fade(0));
        assertEquals(0, StoneCannon.fade(StoneCannon.DUST_TICKS));
    }
}
