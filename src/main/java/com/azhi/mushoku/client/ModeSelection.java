package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.SpellMode;
import java.util.HashMap;
import java.util.Map;

/** World-local choices, keyed by spell ID. Both healing spells start in SELF. */
final class ModeSelection {
    private final Map<String, SpellMode> choices = new HashMap<>();

    SpellMode current(String spell) {
        return choices.getOrDefault(spell, SpellMode.initial(spell));
    }

    void toggle(String spell) {
        var mode = current(spell);
        if (mode != SpellMode.DEFAULT) choices.put(spell, mode.alternate());
    }

    void reset() { choices.clear(); }
}
