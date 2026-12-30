package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.SpellMode;
import java.util.EnumMap;
import java.util.Map;

/** World-local choices, keyed by the initial mode of each spell, never by hotbar position. */
final class ModeSelection {
    private final Map<SpellMode, SpellMode> choices = new EnumMap<>(SpellMode.class);

    SpellMode current(String spell) {
        var first = SpellMode.initial(spell);
        return choices.getOrDefault(first, first);
    }

    void toggle(String spell) {
        var first = SpellMode.initial(spell);
        if (first != SpellMode.DEFAULT) choices.put(first, current(spell).alternate());
    }

    void reset() { choices.clear(); }
}
