package com.azhi.mushoku.magic.core;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class SpellCatalog {
    private final Map<String, Spell> spells;
    private final Map<Spell.Cell, Long> thresholds;

    public SpellCatalog(Collection<Spell> spells, Map<Spell.Cell, Long> thresholds) {
        this.spells = spells.stream().collect(Collectors.toUnmodifiableMap(Spell::id, Function.identity()));
        this.thresholds = Map.copyOf(thresholds);
    }

    public Spell find(String id) {
        return id == null ? null : spells.get(id);
    }

    /** Every live spell, by school, rank and ID. */
    public List<Spell> all() {
        return spells.values().stream().sorted(java.util.Comparator.comparing(Spell::school)
                .thenComparing(Spell::rank).thenComparing(Spell::id)).toList();
    }

    public List<Spell> at(Spell.School school, Spell.Rank rank) {
        return spells.values().stream().filter(s -> s.school() == school && s.rank() == rank)
                .sorted(java.util.Comparator.comparing(Spell::id)).toList();
    }

    public OptionalLong required(Spell spell) {
        if (spell.rank() == Spell.Rank.BEGINNER || spell.directStudy()) return OptionalLong.of(0);
        Long value = thresholds.get(new Spell.Cell(spell.school(), spell.rank()));
        return value == null ? OptionalLong.empty() : OptionalLong.of(value);
    }
}
