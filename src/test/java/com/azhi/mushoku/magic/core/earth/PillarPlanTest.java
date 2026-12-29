package com.azhi.mushoku.magic.core.earth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PillarPlanTest {
    @Test void locksAndAcceleratesPastTheAimedSurface() {
        assertEquals(48, PillarPlan.RANGE);
        assertEquals(20, PillarPlan.DAMAGE);
        assertEquals(2, PillarPlan.RADIUS);
        assertEquals(0, PillarPlan.drop(PillarPlan.GATHER));
        double previous = 0;
        for (int i = PillarPlan.GATHER + 1; i <= PillarPlan.LAST_FALL; i++) {
            double step = PillarPlan.drop(i) - PillarPlan.drop(i - 1);
            assertTrue(step > previous);
            previous = step;
        }
        assertTrue(PillarPlan.drop(PillarPlan.LAST_FALL) > PillarPlan.HEIGHT);
    }

    @Test void sweepsThroughThinSurfacesAndIgnoresObjectsAbove() {
        assertEquals(.375, PillarPlan.contact(-1, -2.5, -1, 1, -2.375, 1), 1e-8);
        assertEquals(0, PillarPlan.contact(-.2, -2, -.2, .2, -1.9, .2));
        assertTrue(Double.isInfinite(PillarPlan.contact(-1, 2.1, -1, 1, 3, 1)));
    }

    @Test void diagonalCornerOutsideSphereIsNotAHit() {
        assertTrue(Double.isInfinite(PillarPlan.contact(1.5, -4, 1.5, 2, -3, 2)));
        assertEquals(3 - Math.sqrt(2), PillarPlan.contact(-2, -4, 1, -1, -3, 2), 1e-8);
        assertEquals(3 - Math.sqrt(2), PillarPlan.contact(1, -4, -2, 2, -3, -1), 1e-8);
    }
}
