package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaterCannonTest {
    @Test void radiusIsRoundAndReachIncludesTheHead() {
        assertEquals(32, WaterCannon.RANGE);
        assertEquals(2, WaterCannon.SPEED);
        assertEquals(.5, WaterCannon.RADIUS);
        assertEquals(14, WaterCannon.DAMAGE);
        assertEquals(2, WaterCannon.POWER);
        assertEquals(4, WaterCannon.PUSH_BLOCKS);
        assertEquals(0, WaterCannon.centre(0));
        var last = WaterCannon.sweep(0, 0, WaterCannon.centre(32) - WaterCannon.centre(30));
        assertEquals(1, last.contact(-1, -1, 2.5, 1, 1, 3), 1e-8);
        assertTrue(Double.isInfinite(last.contact(-1, -1, 2.501, 1, 1, 3)));
        assertTrue(Double.isInfinite(last.contact(.4, .4, 1, 1, 1, 1.01)));
        assertTrue(last.contact(.49, 0, 1, .5, 1, 1.01) < .5);
    }
}
