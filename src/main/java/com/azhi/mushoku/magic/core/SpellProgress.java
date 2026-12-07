package com.azhi.mushoku.magic.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** A saved entry survives removal of its definition. Only selection and titles use the live catalog. */
public record SpellProgress(Map<String, Practice> known, String selected) {
    public static final SpellProgress EMPTY = new SpellProgress(Map.of(), null);
    public static final SpellProgress LEGACY = new SpellProgress(Map.of(Spell.WATER, new Practice(Spell.School.WATER, 0)), Spell.WATER);
    public record Practice(Spell.School school, long count) {
        public Practice {
            Objects.requireNonNull(school);
            if (count < 0) throw new IllegalArgumentException("Negative practice");
        }
    }
    public enum Eligibility { CAN_LEARN, ALREADY_KNOWN, INSUFFICIENT, UNAVAILABLE }

    public SpellProgress { known = Map.copyOf(known); }

    private static long add(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }

    public long practice(Spell.School school) {
        return known.values().stream().filter(p -> p.school() == school).mapToLong(Practice::count)
                .reduce(0L, SpellProgress::add);
    }

    public boolean knows(Spell spell) {
        if (spell == null) return false;
        Practice entry = known.get(spell.id());
        return entry != null && entry.school() == spell.school();
    }

    public Optional<Spell.Rank> title(Spell.School school, SpellCatalog catalog) {
        return known.keySet().stream().map(catalog::find).filter(this::knows).filter(s -> s.school() == school)
                .map(Spell::rank).max(Spell.Rank::compareTo);
    }

    public Eligibility eligibility(Spell spell, SpellCatalog catalog) {
        if (spell == null || !spell.equals(catalog.find(spell.id()))) return Eligibility.UNAVAILABLE;
        if (knows(spell)) return Eligibility.ALREADY_KNOWN;
        if (known.containsKey(spell.id())) return Eligibility.UNAVAILABLE; // An ID was reassigned to another school.
        var required = catalog.required(spell);
        if (required.isEmpty()) return Eligibility.UNAVAILABLE;
        return practice(spell.school()) >= required.getAsLong() ? Eligibility.CAN_LEARN : Eligibility.INSUFFICIENT;
    }

    public SpellProgress learn(Spell spell, SpellCatalog catalog) {
        if (eligibility(spell, catalog) != Eligibility.CAN_LEARN) return this;
        var entries = new HashMap<>(known);
        entries.put(spell.id(), new Practice(spell.school(), 0));
        return new SpellProgress(entries, selected).reconcile(catalog);
    }

    /**
     * Administrator grant: learns a live spell without the practice threshold or a textbook. Already-known spells
     * and IDs saved under another school are left as they are; practice starts at zero like a normal learn.
     */
    public SpellProgress grant(Spell spell, SpellCatalog catalog) {
        if (spell == null || !spell.equals(catalog.find(spell.id())) || known.containsKey(spell.id())) return this;
        var entries = new HashMap<>(known);
        entries.put(spell.id(), new Practice(spell.school(), 0));
        return new SpellProgress(entries, selected).reconcile(catalog);
    }

    public SpellProgress recordCast(Spell spell) {
        if (!knows(spell)) return this;
        var entries = new HashMap<>(known);
        var old = entries.get(spell.id());
        entries.put(spell.id(), new Practice(old.school(), add(old.count(), 1)));
        return new SpellProgress(entries, selected);
    }

    public SpellProgress select(String id, SpellCatalog catalog) {
        if (!knows(catalog.find(id))) return reconcile(catalog);
        return withSelection(id);
    }

    public SpellProgress next(SpellCatalog catalog) {
        List<String> valid = known.keySet().stream().filter(id -> knows(catalog.find(id))).sorted().toList();
        if (valid.isEmpty()) return withSelection(null);
        String next = valid.stream().filter(id -> selected == null || id.compareTo(selected) > 0)
                .findFirst().orElse(valid.getFirst());
        return withSelection(next);
    }

    public SpellProgress reconcile(SpellCatalog catalog) {
        return knows(catalog.find(selected)) ? this : next(catalog);
    }

    private SpellProgress withSelection(String id) {
        return Objects.equals(id, selected) ? this : new SpellProgress(known, id);
    }
}
