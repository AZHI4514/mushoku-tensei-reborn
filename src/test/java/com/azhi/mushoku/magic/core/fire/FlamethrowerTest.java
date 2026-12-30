package com.azhi.mushoku.magic.core.fire;

import org.junit.jupiter.api.Test;

import static com.azhi.mushoku.magic.core.fire.Flamethrower.*;
import static org.junit.jupiter.api.Assertions.*;

class FlamethrowerTest {
    @Test void radialFrontArrivesOnceAtEveryAngle() {
        assertEquals(11, DAMAGE);
        assertEquals(16, distance(24));
        assertEquals(8, distance(12));
        assertEquals(16, distance(30));
        for (int degrees = -30; degrees <= 30; degrees++) {
            double theta = Math.toRadians(degrees);
            for (int step = 1; step <= 96; step++) {
                double r = step / 6.0;
                for (int tick = 0; tick <= 31; tick++)
                    assertEquals(tick == (step + 3) / 4, crosses(tick, r * Math.cos(theta), r * Math.sin(theta), 0));
            }
        }
    }

    @Test void halfAngleIsThirtyDegreesAndRangeIsRadial() {
        double theta = Math.toRadians(30.01);
        for (int side : new int[]{-1, 1}) {
            assertFalse(crosses(24, 16 * Math.cos(theta), side * 16 * Math.sin(theta), 0));
            assertFalse(crosses(24, 16, side, 0));
        }
        assertFalse(crosses(24, 16.001, 0, 0));
        assertFalse(crosses(1, -.4, 0, 0));
        assertFalse(crosses(1, 0, 0, 0));
    }

    @Test void tenBlockHeightAtTheRimNarrowsTowardsTheCaster() {
        for (int tick = 1; tick <= 24; tick++) {
            double radius = tick * 16.0 / 24;
            for (int sign : new int[]{-1, 1}) {
                double y = sign * tick * 5.0 / 24;
                assertTrue(crosses(tick, Math.sqrt(radius * radius - y * y), 0, y));
                y += sign * .001;
                assertFalse(crosses(tick, Math.sqrt(radius * radius - y * y), 0, y));
            }
        }
    }
}
