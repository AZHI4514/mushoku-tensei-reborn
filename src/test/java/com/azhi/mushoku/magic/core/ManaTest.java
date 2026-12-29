package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ManaTest {
    @Test
    void defaultCapIsTen() {
        assertEquals(0, Mana.clamp(-1));
        assertEquals(10, Mana.MAX);
        assertEquals(10, Mana.clamp(11));
        assertEquals(7, Mana.clamp(7));
    }

    @Test
    void spendsAndRestoresWithinRange() {
        assertEquals(3, Mana.spend(7, 4));
        assertEquals(9, Mana.restore(3, 6));
        assertEquals(7, Mana.spend(7, 0));
        assertEquals(7, Mana.restore(7, 0));
    }

    @Test
    void spendingStopsAtZero() {
        assertEquals(0, Mana.spend(3, 5));
    }

    @Test
    void restorationStopsAtMaximum() {
        assertEquals(10, Mana.restore(8, 5));
    }

    @Test
    void maximumAmountsDoNotWrap() {
        assertEquals(0, Mana.spend(3, Integer.MAX_VALUE));
        assertEquals(10, Mana.restore(8, Integer.MAX_VALUE));
    }

    @Test
    void clampsCurrentBeforeArithmetic() {
        assertEquals(3, Mana.spend(Integer.MAX_VALUE, 7));
        assertEquals(7, Mana.restore(Integer.MIN_VALUE, 7));
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThrows(IllegalArgumentException.class, () -> Mana.spend(37, -1));
        assertThrows(IllegalArgumentException.class, () -> Mana.restore(37, -1));
    }

    @Test
    void capsBoundEveryOperation() {
        for (int cap : new int[] {1, 10, 80, 100, 9999}) {
            assertEquals(cap, Mana.clamp(Integer.MAX_VALUE, cap));
            assertEquals(0, Mana.clamp(-5, cap));
            assertEquals(cap, Mana.restore(cap - 1, 5, cap));
            assertEquals(Math.max(0, cap - 80), Mana.spend(cap, 80, cap));
            assertEquals(cap, Mana.full(cap));
        }
    }

    @Test
    void loweringTheCapTruncatesCurrent() {
        assertEquals(50, Mana.clamp(80, 50));
        assertEquals(20, Mana.spend(100, 80, 100));
        assertEquals(0, Mana.spend(50, 80, 50));
    }

    @Test
    void capRangeIsOneToNineThousandNineHundredNinetyNine() {
        assertEquals(true, Mana.validCap(1));
        assertEquals(true, Mana.validCap(9999));
        assertEquals(false, Mana.validCap(0));
        assertEquals(false, Mana.validCap(10000));
        assertEquals(1, Mana.cap(-3));
        assertEquals(9999, Mana.cap(Integer.MAX_VALUE));
    }
}
