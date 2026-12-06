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
        assertEquals(1, p.known().get(a.id()).count());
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
        assertEquals(1, none.known().get(b.id()).count());
        var changed = sample(b.id(), School.EARTH, Rank.BEGINNER);
        assertEquals(UNAVAILABLE, p.eligibility(changed, new SpellCatalog(List.of(changed), Map.of())));
    }
}
