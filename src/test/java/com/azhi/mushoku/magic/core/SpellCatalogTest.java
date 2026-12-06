package com.azhi.mushoku.magic.core;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.azhi.mushoku.magic.core.Spell.*;

class SpellCatalogTest {
    static Spell sample(String id, School school, Rank rank) {
        return new Spell(id, id, school, rank, 1, 100, 0, "chant", "sample:effect");
    }

    @Test void everyCellExistsAndSupportsMultipleEntries() {
        var water = sample(WATER, School.WATER, Rank.BEGINNER);
        var catalog = new SpellCatalog(List.of(water), Map.of());
        var cells = new HashSet<Cell>();
        int empty = 0;
        for (var school : School.values()) {
            for (var rank : Rank.values()) {
                cells.add(new Cell(school, rank));
                if (catalog.at(school, rank).isEmpty()) empty++;
            }
        }
        assertEquals(63, cells.size());
        assertEquals(62, empty);
        assertTrue(catalog.at(School.SUMMONING, Rank.GOD).isEmpty());
        var other = sample("aaa:second", School.WATER, Rank.BEGINNER);
        assertEquals(List.of(other, water), new SpellCatalog(List.of(water, other), Map.of())
                .at(School.WATER, Rank.BEGINNER));
        assertThrows(IllegalArgumentException.class, () -> School.valueOf("MIXED"));
    }
}
