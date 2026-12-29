package com.azhi.mushoku.registry;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.SpellBook;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mushoku.MOD_ID);

    public static final DeferredItem<SpellBook> WATER_BOOK = ITEMS.registerItem("spell_book_water",
            properties -> new SpellBook(properties, Spell.School.WATER));
    public static final DeferredItem<SpellBook> FIRE_BOOK = ITEMS.registerItem("spell_book_fire",
            properties -> new SpellBook(properties, Spell.School.FIRE));
    public static final DeferredItem<SpellBook> WIND_BOOK = ITEMS.registerItem("spell_book_wind",
            properties -> new SpellBook(properties, Spell.School.WIND));
    public static final DeferredItem<SpellBook> EARTH_BOOK = ITEMS.registerItem("spell_book_earth",
            properties -> new SpellBook(properties, Spell.School.EARTH));
    public static final DeferredItem<SpellBook> HEALING_BOOK = ITEMS.registerItem("spell_book_healing",
            properties -> new SpellBook(properties, Spell.School.HEALING));
    public static final DeferredItem<SpellBook> DETOXIFICATION_BOOK = ITEMS.registerItem("spell_book_detoxification",
            properties -> new SpellBook(properties, Spell.School.DETOXIFICATION));

    public static final DeferredItem<SpellBook> BARRIER_BOOK = ITEMS.registerItem("spell_book_barrier",
            properties -> new SpellBook(properties, Spell.School.BARRIER));

    public static DeferredItem<SpellBook> book(Spell.School school) {
        return switch (school) {
            case WATER -> WATER_BOOK;
            case FIRE -> FIRE_BOOK;
            case WIND -> WIND_BOOK;
            case EARTH -> EARTH_BOOK;
            case HEALING -> HEALING_BOOK;
            case DETOXIFICATION -> DETOXIFICATION_BOOK;
            case BARRIER -> BARRIER_BOOK;
            case DIVINE, SUMMONING -> null;
        };
    }

    private ModItems() {}
}
