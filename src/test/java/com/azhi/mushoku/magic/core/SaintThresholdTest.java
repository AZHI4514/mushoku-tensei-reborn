package com.azhi.mushoku.magic.core;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.azhi.mushoku.magic.core.Spell.*;
import static com.azhi.mushoku.magic.core.SpellProgress.Eligibility.*;

/** Slice 2c: the water saint threshold of 100 and the shipped cumulonimbus definition. */
class SaintThresholdTest {
    final Spell ball = new Spell(Spell.WATER, "ball", School.WATER, Rank.BEGINNER, 1, 100, 0, "chant", Spell.WATER_EFFECT);
    final Spell storm = new Spell(Spell.STORM, "storm", School.WATER, Rank.SAINT, 80, 400, 60, "chant", Spell.STORM_EFFECT);
    final Spell wind = new Spell("sample:wind", "wind", School.WIND, Rank.BEGINNER, 1, 100, 0, "chant", "sample:effect");
    final SpellCatalog catalog = new SpellCatalog(List.of(ball, storm, wind), Map.of(new Cell(School.WATER, Rank.SAINT), 100L));

    private SpellProgress practiced(long water, long windCasts) {
        return new SpellProgress(Map.of(ball.id(), new SpellProgress.Practice(School.WATER, water),
                wind.id(), new SpellProgress.Practice(School.WIND, windCasts)), ball.id());
    }

    @Test void historicalThresholdIsMetadataOnly() {
        assertEquals(INSUFFICIENT, practiced(99, 0).eligibility(storm, catalog));
        assertEquals(CAN_LEARN, practiced(100, 0).eligibility(storm, catalog));
        assertEquals(CAN_LEARN, practiced(101, 0).eligibility(storm, catalog));
        assertFalse(practiced(101, 0).knows(storm));
    }

    @Test void otherSchoolsDoNotCount() {
        assertEquals(INSUFFICIENT, practiced(0, 100_000).eligibility(storm, catalog));
    }

    @Test void learningRaisesTheTitleToSaintAndKeepsTheSelection() {
        var before = practiced(100, 0);
        assertEquals(Rank.BEGINNER, before.title(School.WATER, catalog).orElseThrow());
        var after = before.grant(storm, catalog);
        assertTrue(after.knows(storm));
        assertEquals(Rank.SAINT, after.title(School.WATER, catalog).orElseThrow());
        assertEquals(ball.id(), after.selected());
        assertEquals(101, after.recordCast(storm).mastery(School.WATER).full());
        assertEquals(101, after.recordCast(storm).practice(School.WATER));
    }

    @Test void withoutAThresholdFileTheSaintRankStaysUnavailable() {
        var bare = new SpellCatalog(List.of(ball, storm), Map.of());
        assertEquals(UNAVAILABLE, practiced(1000, 0).eligibility(storm, bare));
    }

    @Test void administratorGrantSkipsTheThresholdOnceAndAutoSelects() {
        var fresh = SpellProgress.EMPTY;
        var granted = fresh.grant(storm, catalog);
        assertTrue(granted.knows(storm));
        assertEquals(ChantMastery.EMPTY, granted.mastery(School.WATER));
        assertEquals(storm.id(), granted.selected());
        assertEquals(Rank.SAINT, granted.title(School.WATER, catalog).orElseThrow());
        assertSame(granted, granted.grant(storm, catalog));
        var practiced = practiced(5, 0);
        assertSame(practiced, practiced.grant(ball, catalog));
        assertEquals(5, practiced.grant(storm, catalog).practice(School.WATER));
        assertSame(fresh, fresh.grant(new Spell("sample:gone", "gone", School.WATER, Rank.BEGINNER, 1, 1, 0, "chant", "x"), catalog));
        var bare = new SpellCatalog(List.of(ball, storm), Map.of());
        assertTrue(SpellProgress.EMPTY.grant(storm, bare).knows(storm), "grant must not depend on a threshold file");
        assertEquals(List.of(ball, storm), bare.all());
    }
}
