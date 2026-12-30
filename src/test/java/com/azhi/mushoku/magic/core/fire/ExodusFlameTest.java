package com.azhi.mushoku.magic.core.fire;

import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.fire.ExodusFlame.*;
import static org.junit.jupiter.api.Assertions.*;

class ExodusFlameTest {
    @Test void headOpensForwardThenMovesAtFullDiameter() {
        assertEquals(5, 2 * RADIUS);
        assertEquals(80, RANGE);
        assertEquals(20, DAMAGE);
        assertEquals(RADIUS, 2 * SPEED);
        var opening = new Sweep(0, 0, SPEED, radius(0), radius(SPEED));
        assertEquals(MISS, opening.contact(-1, -1, -1, 1, 1, -.001));
        assertEquals(.4, opening.contact(-1, -1, 1, 1, 1, 2), 1e-8);
        assertEquals(1, opening.contact(-1, -1, 2.5, 1, 1, 3), 1e-8);
    }

    @Test void detectsMidTickSkimWithoutHittingCornersOfTheBoundingCube() {
        var s = new Sweep(1.25, 0, 0, 2.5, 2.5);
        double edge = Math.sqrt(2.5 * 2.5 - .125 * .125);
        assertEquals(.4, s.contact(.625, edge, 0, .626, 3, 1), 1e-6);
        assertEquals(.5, s.contact(.625, 2.5, 0, .626, 3, 1), .001);
        assertEquals(MISS, s.contact(0, 2, 2, 1, 3, 3));
        assertEquals(MISS, s.contact(.625, 2.50001, 0, .626, 3, 1));
        assertEquals(0, s.contact(-1, -1, -1, 1, 1, 1));
    }

    @Test void diagonalContactAndNegativeTravelAreSymmetric() {
        var s = new Sweep(-1, 0, -.75, 2.5, 2.5);
        assertEquals(.5, s.contact(-4, -1, -3, -2.5, 1, -1.875), 1e-7);
        assertEquals(MISS, s.contact(2.5, -1, 1, 3, 1, 2));
    }

    @Test void expandingFireStopsAtTenBlocks() {
        double before = front(0);
        assertEquals(0, before);
        for (int i = 1; i <= SPREAD_TICKS; i++) {
            assertTrue(front(i) > before);
            before = front(i);
        }
        assertEquals(10, before);
        assertEquals(before, front(AFTERGLOW_TICKS));
    }
}
