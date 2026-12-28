package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.Spell.Rank;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static com.azhi.mushoku.magic.core.ChantMode.*;
import static com.azhi.mushoku.magic.core.Spell.School.*;
import static com.azhi.mushoku.magic.core.SpellCatalogTest.sample;
import static org.junit.jupiter.api.Assertions.*;

class ChantMasteryTest {
    @Test void eachTrainingStageRequiresItsFirstWindowThenAcceptsAutomaticCasts() {
        var mastery = new ChantMastery(19, 0, 0);
        assertFalse(mastery.unlocked(SHORTENED));
        mastery = mastery.recordCast(FULL);
        assertTrue(mastery.unlocked(SHORTENED));
        assertFalse(mastery.unlocked(SILENT));
        assertEquals(FULL, mastery.automatic());
        assertEquals(FULL, mastery.training());
        mastery = mastery.recordCast(FULL);
        assertEquals(new ChantMastery(21, 0, 0), mastery);

        assertSame(mastery, mastery.recordCast(SILENT));
        mastery = mastery.recordCast(SHORTENED);
        assertEquals(new ChantMastery(21, 1, 0), mastery);
        assertEquals(SHORTENED, mastery.training());
        for (int i = 1; i < 19; i++) mastery = mastery.recordCast(FULL);
        assertEquals(FULL, mastery.automatic());
        assertSame(mastery, mastery.recordCast(SILENT));
        mastery = mastery.recordCast(SHORTENED);
        assertEquals(new ChantMastery(21, 20, 0), mastery);
        assertEquals(SHORTENED, mastery.automatic());
        assertTrue(mastery.unlocked(SILENT));

        mastery = mastery.recordCast(SHORTENED);
        assertEquals(new ChantMastery(21, 21, 0), mastery);
        mastery = mastery.recordCast(SILENT);
        assertEquals(SILENT, mastery.training());
        for (int i = 1; i < 19; i++) mastery = mastery.recordCast(SHORTENED);
        assertEquals(SHORTENED, mastery.automatic());
        mastery = mastery.recordCast(SHORTENED);
        assertEquals(SILENT, mastery.automatic());
        assertEquals(new ChantMastery(21, 21, 21), mastery.recordCast(SILENT));
    }

    @Test void loweringAPrerequisiteSuspendsButDoesNotEraseLaterStages() {
        var maxed = new ChantMastery(20, 20, 20);
        var lowered = maxed.withCount(FULL, 19);
        assertEquals(FULL, lowered.automatic());
        assertEquals(FULL, lowered.training());
        assertSame(lowered, lowered.recordCast(SHORTENED));
        assertSame(lowered, lowered.recordCast(SILENT));
        assertEquals(maxed, lowered.recordCast(FULL));
        lowered = maxed.withCount(SHORTENED, 19);
        assertEquals(FULL, lowered.automatic());
        assertEquals(SHORTENED, lowered.training());
        assertSame(lowered, lowered.recordCast(SILENT));
        assertEquals(maxed, lowered.recordCast(FULL));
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
                .withMastery(WATER, new ChantMastery(30, 0, 0)).recordCast(ball, SHORTENED);
        assertEquals(new ChantMastery(30, 1, 0), progress.mastery(WATER));
        for (int i = 0; i < 18; i++) progress = progress.recordCast(mist, FULL);
        assertEquals(49, progress.practice(WATER));
        assertSame(progress, progress.learn(storm, catalog));
        assertSame(progress, progress.recordCast(storm, SHORTENED));
        progress = progress.recordCast(ball, FULL);
        assertEquals(50, progress.practice(WATER));
        assertFalse(progress.knows(storm));
        assertEquals(ball.id(), progress.selected());
        var view = SpellView.of(catalog, progress);
        assertEquals(40, view.find(ball.id()).orElseThrow().chantTicks());
        assertEquals(4, view.find(ball.id()).orElseThrow().recoveryTicks());
        assertEquals(60, view.find(mist.id()).orElseThrow().chantTicks());
        assertEquals(100, view.find(flame.id()).orElseThrow().chantTicks());
        assertEquals(ChantMastery.EMPTY, view.practice(FIRE).mastery());
        progress = progress.learn(storm, catalog).recordCast(storm, SILENT);
        assertEquals(new ChantMastery(30, 20, 1), progress.mastery(WATER));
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
