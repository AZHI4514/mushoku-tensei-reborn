package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SonicBlastTest {
    @Test void directHitAndLiftMatchTheBookOnLevelGround() {
        assertEquals(15, SonicBlast.DAMAGE);
        assertEquals(1.6, SonicBlast.PUSH);
        assertEquals(7, SonicBlast.LIFT_BLOCKS);
        double height = 0;
        for (double dy = SonicBlast.LIFT - .08 * .98; dy > 0; dy = (dy - .08) * .98) height += dy;
        assertEquals(SonicBlast.LIFT_BLOCKS, height, .25);
    }

    @Test void sweepHasNoGapsAndStopsExactlyAtTheLastPlane() {
        assertEquals(16, SonicBlast.FLIGHT);
        assertEquals(40, SonicBlast.SPEED * 20);
        for (int i = -1; i <= 1025; ++i) {
            double d = i / 32.0;
            int hits = 0;
            for (int tick = 0; tick <= 25; ++tick) {
                if (SonicBlast.crosses(tick, d, 0)) {
                    hits++;
                    assertEquals(Math.ceil(d / 2), tick);
                }
            }
            assertEquals(d > 0 && d <= 32 ? 1 : 0, hits);
        }
        assertEquals(32, SonicBlast.distance(25));
    }

    @Test void radiusExpandsWithoutWideningTheLastStep() {
        assertEquals(7.5, SonicBlast.radius(32));
        assertEquals(.5, SonicBlast.radius(0));
        for (int tick = 1; tick <= 16; ++tick) {
            double d = 2 * tick, radius = .5 + 7 * d / 32;
            assertTrue(SonicBlast.crosses(tick, d, radius * radius));
            assertFalse(SonicBlast.crosses(tick, d, radius * radius + .0001));
            assertFalse(SonicBlast.crosses(tick, d - .5, radius * radius));
        }
    }

    @Test void advancedChantAndConfinementRespectSchoolAndRank() {
        assertEquals(new ChantMode.Timing(240, 20), ChantMode.FULL.timing(Spell.Rank.ADVANCED));
        assertEquals(new ChantMode.Timing(100, 20), ChantMode.SHORTENED.timing(Spell.Rank.ADVANCED));
        assertEquals(new ChantMode.Timing(8, 40), ChantMode.SILENT.timing(Spell.Rank.ADVANCED));
        for (var rank : new Spell.Rank[]{Spell.Rank.ADVANCED, Spell.Rank.KING}) {
            var spell = new Spell(Spell.SONIC_BLAST, "sonic", Spell.School.WIND, rank, 32, 240, 20, "chant", Spell.SONIC_BLAST);
            assertEquals(rank == Spell.Rank.ADVANCED ? 0 : 32, Confinement.attackRange(spell));
        }
    }
}
