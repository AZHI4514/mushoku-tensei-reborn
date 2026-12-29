package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.earth.FortressPlan;

/** One choice per press, separate from the caster's automatic chant timing. */
public enum SpellMode {
    DEFAULT, ATTACK, FIREWORKS, WALL, FORTRESS;

    public static SpellMode initial(String spell) {
        if (Spell.FIREBALL.equals(spell)) return ATTACK;
        if (Spell.FORTRESS.equals(spell)) return WALL;
        return DEFAULT;
    }

    public SpellMode alternate() {
        return switch (this) {
            case ATTACK -> FIREWORKS;
            case FIREWORKS -> ATTACK;
            case WALL -> FORTRESS;
            case FORTRESS -> WALL;
            case DEFAULT -> DEFAULT;
        };
    }

    public boolean matches(String spell) {
        var first = initial(spell);
        return this == first || this == first.alternate();
    }

    public static SpellMode earth(FortressPlan.Mode mode) {
        return mode == FortressPlan.Mode.FORTRESS ? FORTRESS : WALL;
    }
}
