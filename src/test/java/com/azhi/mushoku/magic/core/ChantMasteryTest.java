package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.Spell.Rank;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.core.ChantMode.*;
import static com.azhi.mushoku.magic.core.Spell.School.*;
import static com.azhi.mushoku.magic.core.SpellCatalogTest.sample;
import static org.junit.jupiter.api.Assertions.*;

class ChantMasteryTest {
    @Test void eachStageRequiresExactly365SuccessfulCasts() {
        // Keep these boundaries independent of the production threshold.
        var full = new ChantMastery(364, 0, 0);
        var shortened = new ChantMastery(365, 364, 0);
        var silent = new ChantMastery(365, 365, 364);
        assertAll(
                () -> assertFalse(full.unlocked(SHORTENED), "Full 364 must not unlock shortening"),
                () -> assertTrue(full.recordCast(FULL).unlocked(SHORTENED), "Full 365 must unlock shortening"),
                () -> assertFalse(shortened.unlocked(SILENT), "Shortened 364 must not unlock silent casting"),
                () -> assertTrue(shortened.recordCast(SHORTENED).unlocked(SILENT), "Shortened 365 must unlock silent casting"),
                () -> assertEquals(SHORTENED, silent.automatic(), "Silent 364 must still default to shortened"),
                () -> assertEquals(SILENT, silent.recordCast(SILENT).automatic(), "Silent 365 must default to silent"));
    }

    @Test void fullCastDoesNotAdvanceShortenedPractice() {
        var mastery = new ChantMastery(THRESHOLD, THRESHOLD - 1, 0).recordCast(FULL);
        assertEquals(new ChantMastery(THRESHOLD + 1, THRESHOLD - 1, 0), mastery);
        assertFalse(mastery.unlocked(SILENT));
        assertEquals(FULL, mastery.automatic());
    }

    @Test void shortenedCastDoesNotAdvanceSilentPractice() {
        var mastery = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD - 1).recordCast(SHORTENED);
        assertEquals(new ChantMastery(THRESHOLD, THRESHOLD + 1, THRESHOLD - 1), mastery);
        assertEquals(SHORTENED, mastery.automatic());
    }

    @Test void eachTrainingStageRequiresItsOwnSuccessfulCasts() {
        var mastery = new ChantMastery(THRESHOLD - 1, 0, 0);
        assertFalse(mastery.unlocked(SHORTENED));
        mastery = mastery.recordCast(FULL);
        assertTrue(mastery.unlocked(SHORTENED));
        assertFalse(mastery.unlocked(SILENT));
        assertEquals(FULL, mastery.automatic());
        assertEquals(FULL, mastery.training());
        mastery = mastery.recordCast(FULL);
        assertEquals(new ChantMastery(THRESHOLD + 1, 0, 0), mastery);

        assertSame(mastery, mastery.recordCast(SILENT));
        mastery = mastery.recordCast(SHORTENED);
        assertEquals(new ChantMastery(THRESHOLD + 1, 1, 0), mastery);
        assertEquals(SHORTENED, mastery.training());
        for (int i = 1; i < THRESHOLD - 1; i++) mastery = mastery.recordCast(SHORTENED);
        assertEquals(FULL, mastery.automatic());
        assertSame(mastery, mastery.recordCast(SILENT));
        mastery = mastery.recordCast(SHORTENED);
        assertEquals(new ChantMastery(THRESHOLD + 1, THRESHOLD, 0), mastery);
        assertEquals(SHORTENED, mastery.automatic());
        assertTrue(mastery.unlocked(SILENT));

        mastery = mastery.recordCast(SHORTENED);
        assertEquals(new ChantMastery(THRESHOLD + 1, THRESHOLD + 1, 0), mastery);
        mastery = mastery.recordCast(SILENT);
        assertEquals(SILENT, mastery.training());
        for (int i = 1; i < THRESHOLD - 1; i++) mastery = mastery.recordCast(SILENT);
        assertEquals(SHORTENED, mastery.automatic());
        mastery = mastery.recordCast(SILENT);
        assertEquals(SILENT, mastery.automatic());
        assertEquals(new ChantMastery(THRESHOLD + 1, THRESHOLD + 1, THRESHOLD + 1), mastery.recordCast(SILENT));
    }

    @Test void loweringAPrerequisiteSuspendsButDoesNotEraseLaterStages() {
        var maxed = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD);
        var lowered = maxed.withCount(FULL, THRESHOLD - 1);
        assertEquals(FULL, lowered.automatic());
        assertEquals(FULL, lowered.training());
        assertSame(lowered, lowered.recordCast(SHORTENED));
        assertSame(lowered, lowered.recordCast(SILENT));
        assertEquals(maxed, lowered.recordCast(FULL));
        lowered = maxed.withCount(SHORTENED, THRESHOLD - 1);
        assertEquals(FULL, lowered.automatic());
        assertEquals(SHORTENED, lowered.training());
        assertSame(lowered, lowered.recordCast(SILENT));
        assertEquals(new ChantMastery(THRESHOLD + 1, THRESHOLD - 1, THRESHOLD), lowered.recordCast(FULL));
        assertEquals(maxed, lowered.recordCast(SHORTENED));
        assertEquals(FULL, maxed.withCount(SHORTENED, 0).training());
    }

    @Test void sharedProgressCrossesLearningThresholdWithoutGrantingOrSwitchingSpells() {
        var ball = sample(Spell.WATER, WATER, Rank.BEGINNER);
        var mist = sample(Spell.DEEP_MIST, WATER, Rank.INTERMEDIATE);
        var storm = sample(Spell.BLIZZARD, WATER, Rank.ADVANCED);
        var flame = sample(Spell.BURNING_PLACE, FIRE, Rank.BEGINNER);
        var catalog = new SpellCatalog(List.of(ball, mist, storm, flame),
                Map.of(new Spell.Cell(WATER, Rank.ADVANCED), 50L));
        var progress = SpellProgress.EMPTY.grant(ball, catalog).grant(mist, catalog).grant(flame, catalog)
                .withMastery(WATER, new ChantMastery(30, 0, 0)).recordCast(ball, FULL);
        assertEquals(new ChantMastery(31, 0, 0), progress.mastery(WATER));
        for (int i = 0; i < 18; i++) progress = progress.recordCast(mist, FULL);
        assertEquals(49, progress.practice(WATER));
        assertSame(progress, progress.learn(storm, catalog));
        assertSame(progress, progress.recordCast(storm, FULL));
        progress = progress.recordCast(ball, FULL);
        assertEquals(50, progress.practice(WATER));
        assertFalse(progress.knows(storm));
        assertEquals(ball.id(), progress.selected());
        progress = progress.learn(storm, catalog);
        assertTrue(progress.knows(storm));
        assertFalse(progress.mastery(WATER).unlocked(SHORTENED));
        assertEquals(ball.id(), progress.selected());

        progress = progress.withMastery(WATER, new ChantMastery(THRESHOLD, THRESHOLD - 1, 0))
                .recordCast(mist, SHORTENED);
        var view = SpellView.of(catalog, progress);
        assertEquals(40, view.find(ball.id()).orElseThrow().chantTicks());
        assertEquals(4, view.find(ball.id()).orElseThrow().recoveryTicks());
        assertEquals(60, view.find(mist.id()).orElseThrow().chantTicks());
        assertEquals(100, view.find(flame.id()).orElseThrow().chantTicks());
        assertEquals(ChantMastery.EMPTY, view.practice(FIRE).mastery());
        progress = progress.recordCast(storm, SILENT);
        assertEquals(new ChantMastery(THRESHOLD, THRESHOLD, 1), progress.mastery(WATER));
        assertEquals(ball.id(), progress.selected());
    }

    @Test void migrationUsesSavedSchoolsAndCountsNeverWrapNegative() {
        var legacy = new SpellProgress(Map.of(
                "gone:old", new SpellProgress.Practice(WATER, Long.MAX_VALUE),
                Spell.WATER, new SpellProgress.Practice(WATER, 17),
                Spell.BURNING_PLACE, new SpellProgress.Practice(EARTH, 7)), Spell.WATER);
        assertEquals(Long.MAX_VALUE, legacy.mastery(WATER).full());
        assertTrue(legacy.mastery(WATER).unlocked(SHORTENED));
        assertFalse(legacy.mastery(WATER).unlocked(SILENT));
        assertEquals(Long.MAX_VALUE, legacy.mastery(WATER).recordCast(FULL).total());
        assertEquals(Long.MAX_VALUE, legacy.mastery(WATER).recordCast(SHORTENED).total());
        assertEquals(new ChantMastery(7, 0, 0), legacy.mastery(EARTH));
        assertEquals(ChantMastery.EMPTY, legacy.mastery(FIRE));
        assertThrows(IllegalArgumentException.class, () -> new ChantMastery(0, -1, 0));
    }
}
