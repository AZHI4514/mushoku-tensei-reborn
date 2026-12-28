package com.azhi.mushoku.magic.core;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.azhi.mushoku.magic.core.Spell.*;
import static com.azhi.mushoku.magic.core.SpellCatalogTest.sample;
import static com.azhi.mushoku.magic.core.SpellProgress.Eligibility.*;

class SpellProgressTest {
    final Spell a = sample("sample:a", School.WATER, Rank.BEGINNER);
    final Spell b = sample("sample:b", School.WATER, Rank.BEGINNER);
    final Spell c = sample("sample:c", School.WIND, Rank.BEGINNER);
    final Spell high = sample("sample:high", School.WATER, Rank.SAINT);
    final SpellCatalog catalog = new SpellCatalog(List.of(a, b, c, high), Map.of(new Cell(School.WATER, Rank.SAINT), 3L));

    @Test void learningThresholdAndTitles() {
        var p = SpellProgress.EMPTY.learn(a, catalog).learn(b, catalog).learn(c, catalog);
        assertEquals(0, p.practice(School.WATER));
        p = p.recordCast(a).recordCast(b).recordCast(c).recordCast(c).recordCast(c);
        assertEquals(2, p.practice(School.WATER));
        assertEquals(3, p.practice(School.WIND));
        assertEquals(INSUFFICIENT, p.eligibility(high, catalog));
        assertSame(p, p.learn(high, catalog));
        p = p.recordCast(b);
        assertEquals(3, p.mastery(School.WATER).full());
        assertEquals(CAN_LEARN, p.eligibility(high, catalog));
        assertEquals(CAN_LEARN, p.recordCast(a).eligibility(high, catalog));
        assertEquals(Rank.BEGINNER, p.title(School.WATER, catalog).orElseThrow());
        p = p.learn(high, catalog);
        assertEquals(Rank.SAINT, p.title(School.WATER, catalog).orElseThrow());
        assertEquals(ALREADY_KNOWN, p.eligibility(high, catalog));
        assertSame(p, p.learn(high, catalog));
        assertEquals(3, p.practice(School.WATER));
        assertTrue(p.title(School.FIRE, catalog).isEmpty());
    }

    @Test void personalViewUsesSchoolTotalsAndLiveDefinitions() {
        var progress = SpellProgress.EMPTY.learn(a, catalog).learn(b, catalog).learn(c, catalog);
        var first = SpellView.of(catalog, progress);
        assertEquals(new SpellView.Practice(ChantMastery.EMPTY, java.util.Optional.of(Rank.BEGINNER)), first.practice(School.WATER));
        assertEquals(a.id(), first.selected().orElseThrow());
        assertTrue(first.at(School.FIRE, Rank.BEGINNER).isEmpty());
        assertFalse(first.find(high.id()).orElseThrow().learned());
        assertEquals(9, first.schools().size());
        progress = progress.recordCast(a).recordCast(b).recordCast(c).recordCast(c).recordCast(c);
        var view = SpellView.of(catalog, progress);
        assertEquals(2, view.practice(School.WATER).count());
        assertEquals(3, view.practice(School.WIND).count());
        var removed = SpellView.of(new SpellCatalog(List.of(c), Map.of()), progress);
        assertEquals(2, removed.practice(School.WATER).count());
        assertTrue(removed.practice(School.WATER).title().isEmpty());
        assertTrue(removed.at(School.WATER, Rank.BEGINNER).isEmpty());
        assertTrue(removed.find(c.id()).orElseThrow().learned());
    }

    @Test void textbookChaptersFollowSchoolRankAndIdAcrossReloads() {
        var view = SpellView.of(new SpellCatalog(List.of(high, b, c, a), Map.of()), SpellProgress.EMPTY);
        assertEquals(List.of(a.id(), b.id(), high.id()), view.inSchool(School.WATER).stream().map(SpellView.Entry::id).toList());
        assertTrue(view.inSchool(School.FIRE).isEmpty());
        var reloaded = SpellView.of(new SpellCatalog(List.of(c, high), Map.of()), SpellProgress.EMPTY);
        assertEquals(List.of(high.id()), reloaded.inSchool(School.WATER).stream().map(SpellView.Entry::id).toList());
    }

    @Test void stableSelectionAndDefinitionRecovery() {
        var empty = SpellProgress.EMPTY;
        assertNull(empty.next(catalog).selected());
        var p = empty.learn(b, catalog);
        assertEquals(b.id(), p.selected());
        assertSame(p, p.next(catalog));
        p = p.learn(a, catalog).learn(c, catalog).recordCast(b);
        assertEquals(c.id(), p.next(catalog).selected());
        assertEquals(a.id(), p.next(catalog).next(catalog).selected());
        assertEquals(b.id(), p.select(high.id(), catalog).selected());
        var removed = new SpellCatalog(List.of(c, a), Map.of());
        assertEquals(c.id(), p.reconcile(removed).selected());
        assertEquals(1, p.practice(School.WATER));
        var none = p.reconcile(new SpellCatalog(List.of(), Map.of()));
        assertNull(none.selected());
        assertEquals(a.id(), none.reconcile(catalog).selected());
        assertEquals(1, none.mastery(School.WATER).full());
        var changed = sample(b.id(), School.EARTH, Rank.BEGINNER);
        assertEquals(UNAVAILABLE, p.eligibility(changed, new SpellCatalog(List.of(changed), Map.of())));
    }
}
