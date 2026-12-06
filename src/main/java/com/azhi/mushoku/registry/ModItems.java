package com.azhi.mushoku.registry;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.SpellBook;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mushoku.MOD_ID);

    public static final DeferredItem<SpellBook> WATER_BOOK = ITEMS.registerItem("spell_book_water",
            properties -> new SpellBook(properties, Spell.School.WATER, Spell.WATER));

    private ModItems() {}
}
