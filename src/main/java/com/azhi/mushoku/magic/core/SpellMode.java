package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.earth.FortressPlan;

/** One choice per press, separate from the caster's automatic chant timing. */
public enum SpellMode {
    DEFAULT, ATTACK, FIREWORKS, WALL, FORTRESS, SELF, OTHER, TREE, RAIN, CLEAR, THUNDER, SNOW;

    public static SpellMode initial(String spell) {
        if (Spell.FIREBALL.equals(spell)) return ATTACK;
        if (Spell.FORTRESS.equals(spell)) return WALL;
        if (Spell.HEALING.equals(spell) || Spell.EX_HEALING.equals(spell)) return SELF;
        if (Spell.TORNADO.equals(spell)) return RAIN;
        return DEFAULT;
    }

    public SpellMode alternate() {
        return switch (this) {
            case ATTACK -> FIREWORKS;
            case FIREWORKS -> ATTACK;
            case WALL -> FORTRESS;
            case FORTRESS -> WALL;
            case SELF -> OTHER;
            case OTHER -> TREE;
            case TREE -> SELF;
            case RAIN -> CLEAR;
            case CLEAR -> THUNDER;
            case THUNDER -> SNOW;
            case SNOW -> RAIN;
            case DEFAULT -> DEFAULT;
        };
    }

    public boolean matches(String spell) {
        var first = initial(spell);
        var candidate = first;
        do {
            if (this == candidate) return true;
            candidate = candidate.alternate();
        } while (candidate != first);
        return false;
    }

    public static SpellMode earth(FortressPlan.Mode mode) {
        return mode == FortressPlan.Mode.FORTRESS ? FORTRESS : WALL;
    }
}
