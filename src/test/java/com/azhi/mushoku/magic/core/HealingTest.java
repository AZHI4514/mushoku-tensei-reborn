package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HealingTest {
    @Test void exHealingFillsEvenFractionalHealthCapsInOneNativeAddition() {
        float before = 8.1f;
        float maximum = 47.3f;
        assertTrue(before + (maximum - before) < maximum, "Sample must expose rounding below the cap");
        float amount = Healing.toFull(before, maximum);
        assertEquals(maximum, Math.min(maximum, before + amount), "Ex Healing left a fractional gap");
        assertEquals(38.5f, Healing.toFull(1.5f, 40));
        assertEquals(.25f, Healing.toFull(19.75f, 20));
    }

    @Test void fiveMinutesFromTheFirstCut() {
        long cut = 1L << 34;
        assertFalse(Healing.fresh(cut, cut - 1));
        assertTrue(Healing.fresh(cut, cut));
        assertTrue(Healing.fresh(cut, cut + 5999));
        assertFalse(Healing.fresh(cut, cut + 6000), "Tree still available at 5 minutes");
    }
}
