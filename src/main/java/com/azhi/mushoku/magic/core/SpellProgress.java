package com.azhi.mushoku.magic.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/** Saved school identities survive a missing or reassigned definition. Only schools own practice. */
public record SpellProgress(Map<String, Spell.School> known, String selected,
                            Map<Spell.School, ChantMastery> masteries, List<String> bar) {
    public static final int BAR_SIZE = 10;
    public static final SpellProgress EMPTY = new SpellProgress(Map.of(), null, Map.of());
    public static final SpellProgress LEGACY = new SpellProgress(Map.of(Spell.WATER, Spell.School.WATER), Spell.WATER, Map.of());

    public enum Eligibility { CAN_LEARN, ALREADY_KNOWN, INSUFFICIENT, UNAVAILABLE }

    public SpellProgress {
        known = Map.copyOf(known);
        masteries = Map.copyOf(masteries);
        bar = bar.stream().filter(known::containsKey).distinct().limit(BAR_SIZE).toList();
    }

    /** Saves without a bar used ID order. Keep the selected ID even outside the first ten. */
    public SpellProgress(Map<String, Spell.School> known, String selected, Map<Spell.School, ChantMastery> masteries) {
        this(known, selected, masteries, initialBar(known, selected));
    }

    private static List<String> initialBar(Map<String, Spell.School> known, String selected) {
        var ids = new ArrayList<>(known.keySet().stream().sorted().limit(BAR_SIZE).toList());
        if (selected != null && known.containsKey(selected) && !ids.contains(selected)) ids.set(BAR_SIZE - 1, selected);
        return ids;
    }

    /** Legacy save input only. Always group by the saved school, never by the live catalog. */
    public record Practice(Spell.School school, long count) {
        public Practice {
            Objects.requireNonNull(school);
            if (count < 0) throw new IllegalArgumentException("Negative practice");
        }
    }

    public SpellProgress(Map<String, Practice> legacy, String selected) {
        this(legacy.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().school())),
                selected, migrate(legacy));
    }

    private static Map<Spell.School, ChantMastery> migrate(Map<String, Practice> legacy) {
        var result = new EnumMap<Spell.School, ChantMastery>(Spell.School.class);
        for (var entry : legacy.values()) {
            if (entry.count() == 0) continue;
            var previous = result.getOrDefault(entry.school(), ChantMastery.EMPTY);
            result.put(entry.school(), new ChantMastery(ChantMastery.add(previous.full(), entry.count()), 0, 0));
        }
        return result;
    }

    public ChantMastery mastery(Spell.School school) {
        return masteries.getOrDefault(school, ChantMastery.EMPTY);
    }

    public long practice(Spell.School school) { return mastery(school).total(); }

    public SpellProgress withMastery(Spell.School school, ChantMastery mastery) {
        if (mastery(school).equals(mastery)) return this;
        var updated = new EnumMap<Spell.School, ChantMastery>(Spell.School.class);
        updated.putAll(masteries);
        if (ChantMastery.EMPTY.equals(mastery)) updated.remove(school);
        else updated.put(school, mastery);
        return new SpellProgress(known, selected, updated, bar);
    }

    public boolean knows(Spell spell) {
        return spell != null && known.get(spell.id()) == spell.school();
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
        return eligibility(spell, catalog) == Eligibility.CAN_LEARN ? grant(spell, catalog) : this;
    }

    /** Administrator grants skip the threshold but never create practice or change a saved school. */
    public SpellProgress grant(Spell spell, SpellCatalog catalog) {
        if (spell == null || !spell.equals(catalog.find(spell.id())) || known.containsKey(spell.id())) return this;
        var entries = new HashMap<>(known);
        entries.put(spell.id(), spell.school());
        // Start a new player with a usable spell, but never refill a deliberately cleared bar.
        var slots = known.isEmpty() ? List.of(spell.id()) : bar;
        return new SpellProgress(entries, selected, masteries, slots).reconcile(catalog);
    }

    public SpellProgress recordCast(Spell spell) { return recordCast(spell, ChantMode.FULL); }

    public SpellProgress recordCast(Spell spell, ChantMode actual) {
        if (!knows(spell)) return this;
        return withMastery(spell.school(), mastery(spell.school()).recordCast(actual));
    }

    /** Temporarily missing or reassigned data-pack spells are skipped without losing their slot. */
    public List<String> activeBar(SpellCatalog catalog) {
        return bar.stream().filter(id -> knows(catalog.find(id))).toList();
    }

    public SpellProgress setSlot(String id, boolean add, SpellCatalog catalog) {
        if (!knows(catalog.find(id)) || bar.contains(id) == add) return this;
        var slots = new ArrayList<>(bar);
        if (add) {
            // Missing entries must not occupy an invisible last slot.
            if (slots.size() == BAR_SIZE) slots = new ArrayList<>(activeBar(catalog));
            if (slots.size() == BAR_SIZE) return this;
            slots.add(id);
        } else {
            slots.remove(id);
        }
        String cursor = id.equals(selected) && !add ? next(catalog).selected() : selected;
        return new SpellProgress(known, cursor, masteries, slots).reconcile(catalog);
    }

    public SpellProgress select(String id, SpellCatalog catalog) {
        if (!knows(catalog.find(id)) || !bar.contains(id)) return reconcile(catalog);
        return withSelection(id);
    }

    /** The selected ID is the queue cursor. Moving it leaves the HUD slots in place. */
    public SpellProgress next(SpellCatalog catalog) {
        int cursor = selected == null ? -1 : bar.indexOf(selected);
        for (int step = 1; step <= bar.size(); step++) {
            String id = bar.get((cursor + step) % bar.size());
            if (knows(catalog.find(id))) return withSelection(id);
        }
        return withSelection(null);
    }

    public SpellProgress reconcile(SpellCatalog catalog) {
        return knows(catalog.find(selected)) && bar.contains(selected) ? this : next(catalog);
    }

    private SpellProgress withSelection(String id) {
        return Objects.equals(id, selected) ? this : new SpellProgress(known, id, masteries, bar);
    }
}
