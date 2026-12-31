package com.azhi.mushoku.registry;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.SpellBook;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mushoku.MOD_ID);

    // Registries freeze before the server loads spell data. Mirror SpellCatalog.all() for shipped spells.
    public static final List<DeferredItem<SpellBook>> TEXTBOOKS = List.of(
            book(Spell.School.WATER, Spell.ICE_BLADE),
            book(Spell.School.WATER, Spell.ICE_SMASH),
            book(Spell.School.WATER, Spell.WATER_ARROW),
            book(Spell.School.WATER, Spell.WATER_SHIELD),
            book(Spell.School.WATER, Spell.WATER),
            book(Spell.School.WATER, Spell.DEEP_MIST),
            book(Spell.School.WATER, Spell.FLOOD),
            book(Spell.School.WATER, Spell.ICE_FORTRESS),
            book(Spell.School.WATER, Spell.ICE_LANCE),
            book(Spell.School.WATER, Spell.ICE_PILLAR),
            book(Spell.School.WATER, Spell.ICICLE_BREAK),
            book(Spell.School.WATER, Spell.ICICLE_EDGE),
            book(Spell.School.WATER, Spell.ICICLE_FIELD),
            book(Spell.School.WATER, Spell.WATER_SPLASH),
            book(Spell.School.WATER, Spell.WATER_CANNON),
            book(Spell.School.WATER, Spell.WATERFALL),
            book(Spell.School.WATER, Spell.BLIZZARD),
            book(Spell.School.WATER, Spell.SQUALL),
            book(Spell.School.WATER, Spell.STORM),
            book(Spell.School.WATER, Spell.LIGHTNING),
            book(Spell.School.WATER, Spell.ABSOLUTE_ZERO),

            book(Spell.School.FIRE, Spell.BURNING_PLACE),
            book(Spell.School.FIRE, Spell.FIREBALL),
            book(Spell.School.FIRE, Spell.FLAME_SLICE),
            book(Spell.School.FIRE, Spell.HEAT_HAND),
            book(Spell.School.FIRE, Spell.EX_FLAME),
            book(Spell.School.FIRE, Spell.FLAMETHROWER),
            book(Spell.School.FIRE, Spell.EXODUS),

            book(Spell.School.WIND, Spell.SONIC_BOOM),
            book(Spell.School.WIND, Spell.WIND_BLAST),
            book(Spell.School.WIND, Spell.SONIC_BLAST),
            book(Spell.School.WIND, Spell.TORNADO),

            book(Spell.School.EARTH, Spell.ROCK_BULLET),
            book(Spell.School.EARTH, Spell.LANCE),
            book(Spell.School.EARTH, Spell.PILLAR),
            book(Spell.School.EARTH, Spell.STONE_CANNON),
            book(Spell.School.EARTH, Spell.FORTRESS),
            book(Spell.School.EARTH, Spell.HEDGEHOG),
            book(Spell.School.EARTH, Spell.SANDSTORM),

            book(Spell.School.HEALING, Spell.HEALING),
            book(Spell.School.HEALING, Spell.EX_HEALING),

            book(Spell.School.BARRIER, Spell.PHYSICAL_SHIELD),
            book(Spell.School.BARRIER, Spell.CONFINEMENT)
    );

    private static DeferredItem<SpellBook> book(Spell.School school, String spellId) {
        String name = "spell_book_" + ResourceLocation.parse(spellId).getPath();
        return ITEMS.registerItem(name, properties -> new SpellBook(properties, school, spellId));
    }

    private ModItems() {}
}
