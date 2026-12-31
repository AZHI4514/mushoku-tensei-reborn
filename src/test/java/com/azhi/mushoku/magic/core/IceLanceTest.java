package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IceLanceTest {
    @Test void frostThenOneMonotoneRiseClippedToTheActualCeiling() {
        assertEquals(8, IceLance.FROST_TICKS);
        assertEquals(32, IceLance.RANGE);
        assertEquals(4, IceLance.HEIGHT);
        assertEquals(14, IceLance.DAMAGE);
        for (double ceiling : new double[]{.5, 2.5, 4, 9}) {
            double before = 0;
            for (int i = 0; i < IceLance.END * 16; i++) {
                double age = i / 16.0;
                double y = IceLance.tip(age, ceiling);
                if (age <= 8) assertEquals(0, y);
                if (age >= 8 + IceLance.RISE_TICKS) assertEquals(Math.min(4, ceiling), y);
                assertTrue(y >= before && y <= ceiling);
                before = y;
            }
        }
    }

    @Test void onlyTheVerticalTipTouchesAnActualBox() {
        double miss = Double.POSITIVE_INFINITY;
        assertEquals(0, IceLance.contact(0, 1, -.4, 0, -.4, .4, 2, .4));
        assertEquals(.6, IceLance.contact(0, 1, 0, .6, -.4, .8, .7, .4));
        assertEquals(4, IceLance.contact(3, 4, -.4, 4, -.4, .4, 5, .4));
        assertEquals(miss, IceLance.contact(0, 1, .001, 0, -.4, .8, 2, .4));
        assertEquals(miss, IceLance.contact(0, 1, -.4, 0, -.8, .4, 2, -.001));
        assertEquals(miss, IceLance.contact(0, 1, -.4, 1.001, -.4, .4, 3, .4));
        assertEquals(miss, IceLance.contact(2, 3, -.4, 0, -.4, .4, 1.9, .4));
        assertEquals(miss, IceLance.contact(2, 2, -.4, 0, -.4, .4, 3, .4));
    }
}
