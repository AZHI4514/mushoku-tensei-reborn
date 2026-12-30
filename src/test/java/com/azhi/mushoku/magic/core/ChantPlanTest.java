package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.ChantMode.Timing;
import com.azhi.mushoku.magic.core.Spell.Rank;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.core.Chant.Result.*;
import static com.azhi.mushoku.magic.core.ChantMode.*;
import static org.junit.jupiter.api.Assertions.*;

class ChantPlanTest {
    private static final ChantMastery UNLOCKED = new ChantMastery(THRESHOLD, 0, 0);
    private static final ChantMastery SHORT = new ChantMastery(THRESHOLD, THRESHOLD, 0);
    private static final ChantMastery MASTERED = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD);

    @Test void rankTableUsesTwentiethsOfASecondForBothDurationAndCooldown() {
        tickRow(Rank.BEGINNER,     100,   0,  40,   4,  5,  10);
        tickRow(Rank.INTERMEDIATE, 160,  10,  60,  10,  6,  20);
        tickRow(Rank.ADVANCED,     240,  20, 100,  20,  8,  40);
        tickRow(Rank.SAINT,        400,  60, 160,  40, 10, 100);
        tickRow(Rank.KING,         600, 100, 240,  80, 14, 200);
        tickRow(Rank.EMPEROR,      900, 160, 360, 120, 20, 400);
        assertEquals(new Timing(1800, 600), FULL.timing(Rank.GOD));
        assertThrows(IllegalArgumentException.class, () -> SHORTENED.timing(Rank.GOD));
        assertThrows(IllegalArgumentException.class, () -> SILENT.timing(Rank.GOD));
        var circle = ChantPlan.forCaster(Rank.GOD, MASTERED);
        assertEquals(FULL, circle.automatic());
        assertTrue(circle.release(20).isEmpty());
        assertFalse(circle.canShorten() || circle.canSilence());
    }

    private static void tickRow(Rank rank, int full, int cd, int shortTime, int shortCd, int silentTime, int silentCd) {
        assertEquals(new Timing(full, cd), FULL.timing(rank));
        assertEquals(new Timing(shortTime, shortCd), SHORTENED.timing(rank));
        assertEquals(new Timing(silentTime, silentCd), SILENT.timing(rank));
    }

    @Test void onlyTheNextStageOpensForExactlyFiveTicks() {
        for (Rank rank : Rank.values()) {
            if (rank == Rank.GOD) continue;
            int silent = SILENT.timing(rank).chantTicks(), shortened = SHORTENED.timing(rank).chantTicks();
            var novice = ChantPlan.forCaster(rank, new ChantMastery(THRESHOLD - 1, 0, 0));
            var open = ChantPlan.forCaster(rank, UNLOCKED);
            var lowered = ChantPlan.forCaster(rank, new ChantMastery(THRESHOLD + 1, THRESHOLD - 1, THRESHOLD));
            var fast = ChantPlan.forCaster(rank, SHORT);
            var expert = ChantPlan.forCaster(rank, MASTERED);
            assertEquals(open, lowered);
            assertEquals(novice, ChantPlan.forCaster(rank, new ChantMastery(THRESHOLD - 1, THRESHOLD, THRESHOLD)));
            assertEquals(open, new ChantPlan(rank, FULL, true, true));
            for (int i = -1; i <= FULL.timing(rank).chantTicks(); i++) {
                var inSilent = i >= silent && i < silent + 5;
                var inShort = i >= shortened && i < shortened + 5;
                assertEquals(Optional.empty(), novice.release(i));
                assertEquals(Optional.ofNullable(inShort ? SHORTENED : null), open.release(i));
                assertEquals(Optional.ofNullable(inSilent ? SILENT : null), fast.release(i));
                assertEquals(Optional.empty(), expert.release(i));
            }
        }
    }

    private static Chant water(ChantMastery mastery) {
        var spell = new Spell(Spell.WATER, "Water", Spell.School.WATER, Rank.BEGINNER,
                4, 100, 0, "chant", Spell.WATER_EFFECT);
        return new Chant(spell, mastery);
    }

    private static void begin(Chant chant, int elapsed) {
        assertEquals(STARTED, chant.start(4, false, true));
        for (int i = 0; i < elapsed; i++) assertEquals(NONE, chant.tick(4));
    }

    @Test void automaticModeFiresOnceAtItsOwnDurationAndIgnoresLateKeyUp() {
        for (var mastery : new ChantMastery[] { ChantMastery.EMPTY, UNLOCKED, SHORT, MASTERED }) {
            var chant = water(mastery);
            int expected = mastery == SHORT ? 40 : mastery == MASTERED ? 5 : 100;
            assertEquals(expected, chant.duration());
            begin(chant, expected - 1);
            assertEquals(COMPLETED, chant.tick(4));
            assertEquals(mastery.automatic(), chant.mode());
            assertEquals(NONE, chant.release(4));
            assertEquals(NONE, chant.tick(4));
        }
    }

    @Test void onlyAnIntentionalReleaseWithSufficientManaCanSettleEarly() {
        var chant = water(UNLOCKED);
        begin(chant, 9);
        assertEquals(INTERRUPTED, chant.release(4));
        assertEquals(FULL, chant.mode());
        assertEquals(NONE, chant.release(4));
        begin(chant, 40);
        assertEquals(FULL, chant.mode());
        assertEquals(COMPLETED, chant.release(4));
        assertEquals(SHORTENED, chant.mode());
        begin(chant, 40);
        assertEquals(INTERRUPTED, chant.interrupt());
        assertEquals(NONE, chant.release(4));
        begin(chant, 44);
        assertEquals(INSUFFICIENT_MANA, chant.release(3));
        assertEquals(NONE, chant.tick(4));
        begin(chant, 45);
        assertEquals(INTERRUPTED, chant.release(4));
        assertEquals(NONE, chant.tick(4));

        var shortened = water(SHORT);
        begin(shortened, 9);
        assertEquals(COMPLETED, shortened.release(4));
        assertEquals(SILENT, shortened.mode());
        assertEquals(NONE, shortened.release(4));
        begin(shortened, 5);
        assertEquals(INSUFFICIENT_MANA, shortened.release(0));
    }
}
