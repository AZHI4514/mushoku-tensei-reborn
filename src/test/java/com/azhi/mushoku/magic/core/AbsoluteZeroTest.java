package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AbsoluteZeroTest {
    @Test void isAnInstantSixSecondRadiusFreeze() {
        assertEquals(16, AbsoluteZero.RADIUS);
        assertEquals(120, AbsoluteZero.DURATION);
        assertTrue(AbsoluteZero.within(16, 0, 0));
        assertFalse(AbsoluteZero.within(16.001, 0, 0));
        assertTrue(AbsoluteZero.within(0, -16, 0));
        assertFalse(AbsoluteZero.within(0, 16.001, 0));
        assertFalse(AbsoluteZero.within(11, 0, 12));
        assertFalse(AbsoluteZero.within(0, 12, 12));
    }

    @Test void emperorTimingsAndCost() {
        var rank = Spell.Rank.EMPEROR;
        assertEquals(new ChantMode.Timing(900, 160), ChantMode.FULL.timing(rank));
        assertEquals(new ChantMode.Timing(360, 120), ChantMode.SHORTENED.timing(rank));
        assertEquals(new ChantMode.Timing(20, 400), ChantMode.SILENT.timing(rank));
        var spell = new Spell(Spell.ABSOLUTE_ZERO, "zero", Spell.School.WATER, rank, 150, 900, 160,
                "chant", Spell.ABSOLUTE_ZERO);
        assertEquals(16, Confinement.attackRange(spell));
        var chant = new Chant(spell, ChantMastery.EMPTY);
        assertEquals(Chant.Result.INSUFFICIENT_MANA, chant.start(149, false, true));
        assertEquals(Chant.Result.STARTED, chant.start(150, false, true));
        for (int i = 1; i < 900; i++) assertEquals(Chant.Result.NONE, chant.tick(150));
        assertEquals(Chant.Result.COMPLETED, chant.tick(150));
    }
}
