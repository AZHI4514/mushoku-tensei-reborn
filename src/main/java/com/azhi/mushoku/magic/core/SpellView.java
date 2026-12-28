package com.azhi.mushoku.magic.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Personal display data with effective timings for the next automatic cast. */
public record SpellView(List<Entry> entries, List<Practice> schools, Optional<String> selected, List<String> bar) {
    public record Entry(String id, String name, Spell.School school, Spell.Rank rank, int mana,
                        int chantTicks, int recoveryTicks, boolean learned) {}
    public record Practice(ChantMastery mastery, Optional<Spell.Rank> title) {
        public long count() { return mastery.total(); }
    }

    public SpellView {
        entries = List.copyOf(entries);
        bar = List.copyOf(bar);
        schools = List.copyOf(schools);
        if (schools.size() != Spell.School.values().length) throw new IllegalArgumentException("Missing school totals");
    }

    public static SpellView of(SpellCatalog catalog, SpellProgress progress) {
        var entries = new ArrayList<Entry>();
        var schools = new ArrayList<Practice>();
        for (var school : Spell.School.values()) {
            var mastery = progress.mastery(school);
            schools.add(new Practice(mastery, progress.title(school, catalog)));
            for (var rank : Spell.Rank.values()) {
                for (var spell : catalog.at(school, rank)) {
                    var timing = ChantPlan.forCaster(rank, mastery).automatic().timing(spell);
                    entries.add(new Entry(spell.id(), spell.name(), school, rank, spell.mana(),
                            timing.chantTicks(), timing.recoveryTicks(), progress.knows(spell)));
                }
            }
        }
        return new SpellView(entries, schools, Optional.ofNullable(progress.reconcile(catalog).selected()),
                progress.activeBar(catalog));
    }

    public List<Entry> inSchool(Spell.School school) {
        return entries.stream().filter(entry -> entry.school() == school).toList();
    }

    public List<Entry> at(Spell.School school, Spell.Rank rank) {
        return entries.stream().filter(e -> e.school() == school && e.rank() == rank).toList();
    }

    public Optional<Entry> find(String id) {
        return entries.stream().filter(e -> e.id().equals(id)).findFirst();
    }

    public Practice practice(Spell.School school) { return schools.get(school.ordinal()); }
}
