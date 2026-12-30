package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HealingTest {
    @Test void fiveMinutesFromTheFirstCut() {
        long cut = 1L << 34;
        assertFalse(Healing.fresh(cut, cut - 1));
        assertTrue(Healing.fresh(cut, cut));
        assertTrue(Healing.fresh(cut, cut + 5999));
        assertFalse(Healing.fresh(cut, cut + 6000), "Tree still available at 5 minutes");
    }
}
