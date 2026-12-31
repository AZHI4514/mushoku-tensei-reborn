package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaterfallTest {
    @Test void separateOutletsStopOnTheirOwnBoundaries() {
        long start = 5_000_000_000L;
        assertFalse(Waterfall.supplying(start - 1, start));
        assertTrue(Waterfall.supplying(start, start));
        assertTrue(Waterfall.supplying(start + 479, start));
        assertFalse(Waterfall.supplying(start + 480, start), "Waterfall still supplying at tick 480");
        assertTrue(Waterfall.supplying(start + 480, start + 83));
        assertFalse(Waterfall.supplying(start + 563, start + 83));
    }

    @Test void sprayRollsWithoutChangingTheSupplyClock() {
        double low = 2, high = 0;
        for (int i = 0; i < 480; i++) {
            double h = Waterfall.foam(-2.4 + i * .063, -i * .073);
            assertTrue(h >= 0 && h <= 1.775);
            low = Math.min(low, h);
            high = Math.max(high, h);
        }
        assertTrue(high - low > .7, "Static impact foam");
    }
}
