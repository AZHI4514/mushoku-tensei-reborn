package com.azhi.mushoku.magic.core.earth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SandstormTest {
    @Test void expandingCylinderIncludesItsEdgesOnlyWhileActive() {
        assertEquals(0, Sandstorm.radius(0));
        assertEquals(12, Sandstorm.radius(20));
        assertEquals(24, Sandstorm.radius(40));
        assertFalse(Sandstorm.contains(39, 24, 1, 0));
        assertTrue(Sandstorm.contains(40, 24, 12, 0));
        assertTrue(Sandstorm.contains(959, -24, 0, 0));
        assertFalse(Sandstorm.contains(959, 17, 1, 17));
        assertFalse(Sandstorm.contains(959, 0, 12.001, 0));
        assertFalse(Sandstorm.contains(959, 0, -.001, 0));
        assertFalse(Sandstorm.contains(-1, 0, 0, 0));
        assertFalse(Sandstorm.contains(960, 0, 0, 0));
    }

    @Test void threeSecondsThenEveryTwoAtMostFortySixDamage() {
        var clock = new Sandstorm.Exposure();
        int damage = 0;
        for (int tick = 0; tick <= 1000; ++tick) {
            boolean expected = tick >= 60 && tick < 960 && (tick - 60) % 40 == 0;
            boolean hit = clock.tick(tick);
            assertEquals(expected, hit, "breath tick " + tick);
            assertFalse(clock.tick(tick), "duplicate hit");
            if (hit) damage += Sandstorm.DAMAGE;
        }
        assertEquals(46, damage);
    }

    @Test void aSingleShelteredTickRestartsTheEntireGracePeriod() {
        var clock = new Sandstorm.Exposure();
        for (int tick = 0; tick < 60; ++tick) assertFalse(clock.tick(tick));
        for (int tick = 61; tick < 121; ++tick) assertFalse(clock.tick(tick), "shelter did not reset at " + tick);
        assertTrue(clock.tick(121));
        for (int tick = 123; tick < 183; ++tick) assertFalse(clock.tick(tick));
        assertTrue(clock.tick(183));
    }
}
