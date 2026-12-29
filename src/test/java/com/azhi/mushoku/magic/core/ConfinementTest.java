package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.Confinement.*;
import static org.junit.jupiter.api.Assertions.*;

class ConfinementTest {
    @Test void closedSidesButStandingOnTopIsOutside() {
        assertTrue(inside(4, 0, 0));
        assertTrue(inside(0, 3.999, -4));
        assertFalse(inside(0, 4, 0));
        assertFalse(inside(0, -.001, 0));
        assertFalse(inside(3, 1, 3));
        assertFalse(inside(-4.001, 1, 0));
    }

    @Test void rangeMeasuresTheNearSurfaceNotTheCentre() {
        assertEquals(24, contact(0, 2, -28, 0, 0, 1));
        assertEquals(MISS, contact(0, 2, -28.001, 0, 0, 1));
        assertEquals(9, contact(-9, 1, 4, 1, 0, 0));
        assertEquals(MISS, contact(-9, 1, 4.01, 1, 0, 0));
        assertEquals(MISS, contact(0, 2, -8, 0, 0, -1));
        assertEquals(0, contact(0, 2, 0, 1, 0, 0));
    }

    @Test void verticalAndObliqueRaysRespectTheCaps() {
        assertEquals(6, contact(0, 10, 0, 0, -1, 0));
        assertEquals(3, contact(0, -3, 0, 0, 1, 0));
        assertEquals(MISS, contact(4.01, 10, 0, 0, -1, 0));
        assertEquals(MISS, contact(-8, 4.01, 0, 1, 0, 0));
        assertEquals(5 * Math.sqrt(2), contact(-7, 9, 0, Math.sqrt(.5), -Math.sqrt(.5), 0), 1e-8);
        assertEquals(MISS, contact(-18, 9, 0, Math.sqrt(.5), -Math.sqrt(.5), 0));
    }
}
