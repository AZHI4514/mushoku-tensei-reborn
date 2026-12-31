package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IcePillarTest {
    @Test void physicalLimitAndLifetimeAreIndependentOfTheVisualCurve() {
        assertEquals(2, IcePillar.WIDTH);
        assertEquals(4, IcePillar.HEIGHT);
        assertEquals(4, IcePillar.RISE_TICKS);
        assertEquals(32, IcePillar.RANGE);
        assertEquals(480, IcePillar.DURATION);
        double last = IcePillar.growth(-1);
        assertEquals(0, last);
        for (int i = 1; i <= 100; i++) {
            double current = IcePillar.growth(i / 100.0);
            assertTrue(last <= current && current <= 1);
            last = current;
        }
        assertEquals(1, last, 1e-9);
        assertEquals(last, IcePillar.growth(2));
    }

    @Test void threeModesUseWaterIntermediateTiming() {
        var spell = new Spell(Spell.ICE_PILLAR, "Ice Pillar", Spell.School.WATER, Spell.Rank.INTERMEDIATE,
                12, 160, 10, "chant", Spell.ICE_PILLAR);
        assertEquals(new ChantMode.Timing(160, 10), ChantMode.FULL.timing(spell));
        assertEquals(new ChantMode.Timing(60, 10), ChantMode.SHORTENED.timing(spell));
        assertEquals(new ChantMode.Timing(6, 20), ChantMode.SILENT.timing(spell));
    }
}
