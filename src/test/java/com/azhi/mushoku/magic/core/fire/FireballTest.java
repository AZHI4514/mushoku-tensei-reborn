package com.azhi.mushoku.magic.core.fire;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FireballTest {
    @Test void theLeadingEdgeReachesExactlyTwentyFourBlocks() {
        assertEquals(.25, Fireball.RADIUS);
        assertEquals(0, Fireball.distance(0));
        assertEquals(23, Fireball.distance(23));
        assertEquals(23.75, Fireball.distance(24));
        assertEquals(23.75, Fireball.distance(25));
        var last = Fireball.sweep(0, 0, .75);
        assertEquals(1, last.contact(-1, -1, 1, 1, 1, 2), 1e-7);
        assertFalse(Double.isFinite(last.contact(-1, -1, 1.001, 1, 1, 2)));
    }

    @Test void sweepCatchesTheRimAndDistinguishesASquareCornerMiss() {
        var shot = Fireball.sweep(0, 0, 1);
        assertEquals(.55, shot.contact(.2, -.5, .7, 1, .5, .71), 1e-7);
        assertFalse(Double.isFinite(shot.contact(.2, .2, .7, 1, 1, .71)));
        assertEquals(0, shot.contact(-1, -.2, .1, 1, 1, .2));
    }

    @Test void chargeIsSilentOnCancelAndHasAForwardStrokeEvenAtFiveTicks() {
        assertEquals(0, Fireball.charge(-1));
        assertEquals(0, Fireball.charge(0));
        assertTrue(Fireball.charge(.2) > 0);
        assertTrue(Fireball.charge(.6) > Fireball.charge(.8));
        assertEquals(1, Fireball.charge(1), 1e-7);
        for (int i = 0; i <= 100; ++i) {
            double r = Fireball.charge(i / 100.0);
            assertTrue(r >= 0 && r <= 1);
        }
    }
}
