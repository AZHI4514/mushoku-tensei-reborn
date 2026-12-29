package com.azhi.mushoku.magic.core.earth;

import com.azhi.mushoku.magic.core.SphereSweep;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HedgehogPlanTest {
    @Test void spreadingFansStayInsideFiveBlocks() {
        for (int seed = 0; seed < 64; seed++) {
            var pattern = HedgehogPlan.pattern(seed);
            assertEquals(97, new HashSet<>(pattern).size());
            assertEquals(pattern, HedgehogPlan.pattern(seed));
            assertEquals(4.6, pattern.getFirst().height());
            assertEquals(1, pattern.getFirst().delay());
            for (var s : pattern) {
                double r = Math.hypot(s.x(), s.z());
                assertTrue(r <= 5 && Math.hypot(s.x() + s.dx(), s.z() + s.dz()) <= 5);
                assertTrue(s.height() > .7 && s.height() <= 4.6 && s.radius() > .1);
                assertEquals(1 + (int) Math.round(.8 * r), s.delay());
            }
        }
    }

    @Test void eruptionAdvancesThenRetracts() {
        for (int delay = 1; delay <= 5; delay++) {
            assertEquals(0, HedgehogPlan.extension(delay, delay));
            double last = 0;
            for (int i = 1; i <= 24; i++) {
                double value = HedgehogPlan.extension(delay + i / 4.0, delay);
                assertTrue(value >= last && value <= 1);
                last = value;
            }
            assertEquals(1, last);
            assertEquals(1, HedgehogPlan.extension(24, delay));
            assertTrue(HedgehogPlan.extension(30, delay) < 1);
            assertEquals(0, HedgehogPlan.extension(36, delay));
        }
    }

    @Test void sweepClipsGlassAndClearsABoxCorner() {
        assertEquals(.5, SphereSweep.contact(.25, 0, 0, 1.5, -1, -1, 1, 1, 1, 1.0625), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY, SphereSweep.contact(.25, 0, 0, 1.5, .2, .2, 1, 1, 1, 2));
        assertEquals(0, SphereSweep.contact(.25, 0, 0, 1.5, -1, -1, .2, 1, 1, 1));
    }
}
