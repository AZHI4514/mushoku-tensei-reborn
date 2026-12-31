package com.azhi.mushoku.magic.core;

import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.Confinement.*;
import static org.junit.jupiter.api.Assertions.*;

class ConfinementTest {
    @Test void onlyKingOrHigherElementalMagicCountsAsAnAttack() {
        var elements = java.util.EnumSet.of(Spell.School.WATER, Spell.School.FIRE,
                Spell.School.WIND, Spell.School.EARTH);
        var ranks = java.util.EnumSet.of(Spell.Rank.KING, Spell.Rank.EMPEROR, Spell.Rank.GOD);
        for (var school : Spell.School.values()) for (var rank : Spell.Rank.values()) {
            var spell = new Spell("example:spell", "test", school, rank, 1, 1, 1, "hold", "example:effect");
            assertEquals(elements.contains(school) && ranks.contains(rank), breakingAttack(spell),
                    school + " " + rank);
        }
    }

    @Test void attacksUseTheirEffectRangeWithoutExtendingBarrierRecasts() {
        var lightning = new Spell("test:bolt", "test", Spell.School.WATER, Spell.Rank.KING,
                80, 600, 100, "chant", Spell.LIGHTNING_EFFECT);
        var emperor = new Spell("test:flame", "test", Spell.School.FIRE, Spell.Rank.EMPEROR,
                80, 600, 100, "chant", Spell.EXODUS);
        var saint = new Spell("test:weaker", "test", Spell.School.WATER, Spell.Rank.SAINT,
                50, 400, 60, "chant", Spell.LIGHTNING_EFFECT);
        assertEquals(128, attackRange(lightning));
        assertEquals(80, attackRange(emperor));
        assertEquals(0, attackRange(saint));
        assertEquals(128, contact(0, 2, -132, 0, 0, 1, attackRange(lightning)));
        assertEquals(MISS, contact(0, 2, -132.001, 0, 0, 1, attackRange(lightning)));
        assertEquals(MISS, contact(0, 2, -132, 0, 0, 1, attackRange(emperor)));
        assertEquals(MISS, contact(0, 2, -132, 0, 0, 1));
    }

    @Test void newAimedAttacksUseTheirOwnRangeOnlyWhenEligible() {
        // A data pack may bind an existing effect at a different rank.
        checkEffect(Spell.WATER_ARROW, Spell.School.WATER, 32);
        checkEffect(Spell.ICE_SMASH, Spell.School.WATER, 24);
        checkEffect(Spell.ICE_FORTRESS, Spell.School.WATER, 24);
        checkEffect(Spell.WATER_CANNON, Spell.School.WATER, 32);
        checkEffect(Spell.WATER_SPLASH, Spell.School.WATER, 32);
        checkEffect(Spell.WATERFALL, Spell.School.WATER, 32);
        checkEffect(Spell.ICICLE_FIELD, Spell.School.WATER, 32);
        checkEffect(Spell.ICICLE_BREAK, Spell.School.WATER, 32);
        checkEffect(Spell.ICE_LANCE, Spell.School.WATER, 32);
        checkEffect(Spell.ICICLE_EDGE, Spell.School.WATER, 32);
        checkEffect(Spell.ICE_PILLAR, Spell.School.WATER, 32);
        checkEffect(Spell.FLAMETHROWER, Spell.School.FIRE, 16);
        checkEffect(Spell.SONIC_BOOM, Spell.School.WIND, 32);
        checkEffect(Spell.SONIC_BLAST, Spell.School.WIND, 32);
        checkEffect(Spell.ROCK_BULLET, Spell.School.EARTH, 24);
        checkEffect(Spell.STONE_CANNON, Spell.School.EARTH, 48);
        checkEffect(Spell.SQUALL, Spell.School.WATER, 64);
        checkEffect(Spell.SANDSTORM, Spell.School.EARTH, 48);
        checkEffect(Spell.FLAME_SLICE, Spell.School.FIRE, 24);
    }

    private static void checkEffect(String effect, Spell.School school, int range) {
        for (var rank : Spell.Rank.values()) {
            var spell = new Spell("test:attack", "test", school, rank, 1, 1, 1, "chant", effect);
            assertEquals(rank.compareTo(Spell.Rank.KING) >= 0 ? range : 0, attackRange(spell),
                    "Outside seal reach for " + effect + " at " + rank);
        }
    }

    @Test void shieldsCheckBothDamageEffectAndRank() {
        for (var rank : Spell.Rank.values()) {
            var bolt = new Spell("test:bolt", "test", Spell.School.WATER, rank,
                    1, 1, 1, "chant", Spell.WATER_EFFECT);
            assertEquals(rank != Spell.Rank.BEGINNER, breaksShield(bolt));
            assertEquals(rank == Spell.Rank.BEGINNER ? 0 : 24, shieldAttackRange(bolt));
            for (var utility : java.util.List.of(Spell.LANCE, Spell.FORTRESS, Spell.DEEP_MIST, Spell.FLOOD,
                    Spell.ICE_FORTRESS, Spell.ICE_PILLAR, Spell.WATER_SPLASH, Spell.WATERFALL,
                    Spell.SQUALL, Spell.TORNADO, Spell.WIND_BLAST, Spell.WATER_SHIELD)) {
                var spell = new Spell("test:support", "test", Spell.School.EARTH, rank,
                        1, 1, 1, "chant", utility);
                assertFalse(breaksShield(spell), utility + " at " + rank);
            }
        }
    }

    @Test void closedSidesButStandingOnTopIsOutside() {
        assertTrue(inside(4, 0, 0));
        assertTrue(inside(0, 3.999, -4));
        assertFalse(inside(0, 4, 0));
        assertFalse(inside(0, -.001, 0));
        assertFalse(inside(3, 1, 3));
        assertFalse(inside(-4.001, 1, 0));
    }

    @Test void rangeMeasuresTheNearSurfaceNotTheCentre() {
        assertEquals(24, contact(0, 2, -28, 0, 0, 1));
        assertEquals(MISS, contact(0, 2, -28.001, 0, 0, 1));
        assertEquals(9, contact(-9, 1, 4, 1, 0, 0));
        assertEquals(MISS, contact(-9, 1, 4.01, 1, 0, 0));
        assertEquals(MISS, contact(0, 2, -8, 0, 0, -1));
        assertEquals(0, contact(0, 2, 0, 1, 0, 0));
    }

    @Test void fastCrossingsStopInsideButGrazingAndPassingAboveAreFree() {
        assertEquals(.5, crossingFraction(0, 1, -6, 0, 0, 12), 1e-8);
        assertEquals(.5, crossingFraction(0, 32, 0, 0, -60, 0), 1e-8);
        assertEquals(1, crossingFraction(4, 1, -6, 0, 0, 12));
        assertEquals(1, crossingFraction(0, 4, -6, 0, 0, 12));
        assertEquals(1, crossingFraction(0, 1, -6, 0, 0, -12));
    }

    @Test void verticalAndObliqueRaysRespectTheCaps() {
        assertEquals(6, contact(0, 10, 0, 0, -1, 0));
        assertEquals(3, contact(0, -3, 0, 0, 1, 0));
        assertEquals(MISS, contact(4.01, 10, 0, 0, -1, 0));
        assertEquals(MISS, contact(-8, 4.01, 0, 1, 0, 0));
        assertEquals(5 * Math.sqrt(2), contact(-7, 9, 0, Math.sqrt(.5), -Math.sqrt(.5), 0), 1e-8);
        assertEquals(MISS, contact(-18, 9, 0, Math.sqrt(.5), -Math.sqrt(.5), 0));
    }
}
