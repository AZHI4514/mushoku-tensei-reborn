package com.azhi.mushoku.client;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.resources.ResourceLocation;

/** Inspect the client's actual reload result. A malformed chant is logged and skipped at startup. */
public final class PanelChants {
    private PanelChants() {}

    public static void checkSpells() {
        check(Spell.ICE_SMASH, ModEntities.ICE_SMASH.get().getDescriptionId(), 4, 100);
        check(Spell.ICE_BLADE, null, 3, 100);
        check(Spell.WATER_ARROW, ModEntities.WATER_ARROW.get().getDescriptionId(), 3, 100);
        check(Spell.WATER_SHIELD, ModEntities.WATER_SHIELD.get().getDescriptionId(), 4, 100);
        check(Spell.WATER, null, 3, 100);
        check(Spell.DEEP_MIST, null, 4, 160);
        check(Spell.WATERFALL, null, 6, 160);
        var falls = ChantResources.lookup(ResourceLocation.parse(Spell.WATERFALL), ChantMode.SHORTENED);
        if (falls.lines().size() != 3 || falls.lines().getLast().end() != 60
                || !falls.lines().getFirst().zh().equals("清泉啊，") || !falls.lines().getFirst().lead().equals("Clear"))
            throw new AssertionError("Waterfall lost its original shortened chant");
        check(Spell.FLOOD, null, 3, 160);
        check(Spell.SONIC_BLAST, ModEntities.SONIC_BLAST.get().getDescriptionId(), 5, 240);
        check(Spell.ICE_FORTRESS, null, 1, 160);
        check(Spell.ICE_PILLAR, null, 3, 160);
        check(Spell.ICICLE_FIELD, null, 4, 160);
        check(Spell.WATER_CANNON, ModEntities.WATER_CANNON.get().getDescriptionId(), 4, 160);
        check(Spell.WATER_SPLASH, null, 3, 160);
        check(Spell.ICICLE_BREAK, ModEntities.ICICLE_BREAK.get().getDescriptionId(), 4, 160);
        check(Spell.ICE_LANCE, ModEntities.ICE_LANCE.get().getDescriptionId(), 4, 160);
        var lance = ChantResources.lookup(ResourceLocation.parse(Spell.ICE_LANCE), ChantMode.SHORTENED);
        if (lance.lines().size() != 3 || lance.lines().getLast().end() != 60
                || !lance.lines().getFirst().lead().equals("Frost,")
                || !lance.lines().get(1).zh().equals("破土贯敌。"))
            throw new AssertionError("Ice Lance must use its own abbreviated bilingual verse");
        check(Spell.ICICLE_EDGE, ModEntities.ICICLE_EDGE.get().getDescriptionId(), 3, 160);
        check(Spell.BLIZZARD, null, 8, 240);
        check(Spell.SQUALL, null, 7, 240);
        var squall = ChantResources.lookup(ResourceLocation.parse(Spell.SQUALL), ChantMode.SHORTENED).lines();
        if (squall.size() != 3 || squall.getLast().end() != 100 || !squall.getFirst().zh().equals("聚四方之云，")
                || !squall.get(1).lead().equals("Drench the") || !squall.getLast().stress().equals("Squall!"))
            throw new AssertionError("Squall needs its own complete shortened verse");
        check(Spell.STORM, null, 8, 400);
        check(Spell.LIGHTNING, null, 8, 600);
        check(Spell.ABSOLUTE_ZERO, null, 5, 900);
        var zero = ChantResources.lookup(ResourceLocation.parse(Spell.ABSOLUTE_ZERO), ChantMode.SHORTENED);
        if (zero.lines().size() != 2 || zero.lines().getLast().end() != 360
                || !zero.lines().getLast().stress().equals("Absolute Zero!"))
            throw new AssertionError("Incorrect shortened Absolute Zero verse");
        check(Spell.BURNING_PLACE, null, 3, 100);
        check(Spell.ROCK_BULLET, ModEntities.ROCK_BULLET.get().getDescriptionId(), 3, 100);
        check(Spell.LANCE, null, 3, 160);
        check(Spell.FORTRESS, null, 3, 240);
        check(Spell.HEAT_HAND, null, 3, 100);
        check(Spell.SONIC_BOOM, ModEntities.SONIC_BOOM.get().getDescriptionId(), 3, 160);
        check(Spell.WIND_BLAST, null, 3, 160);
        check(Spell.FLAME_SLICE, ModEntities.FLAME_SLICE.get().getDescriptionId(), 3, 100);
        check(Spell.STONE_CANNON, ModEntities.STONE_CANNON.get().getDescriptionId(), 3, 160);
        check(Spell.PILLAR, ModEntities.EARTH_PILLAR.get().getDescriptionId(), 3, 160);
        check(Spell.SANDSTORM, null, 8, 400);
        check(Spell.HEDGEHOG, ModEntities.HEDGEHOG.get().getDescriptionId(), 5, 240);
        check(Spell.TORNADO, null, 8, 400);
        check(Spell.HEALING, null, 4, 100);
        check(Spell.EX_HEALING, null, 4, 160);
        check(Spell.PHYSICAL_SHIELD, null, 3, 160);
        check(Spell.CONFINEMENT, null, 8, 600);
        check(Spell.FIREBALL, ModEntities.FIREBALL.get().getDescriptionId(), 7, 100);
        var shortened = ChantResources.lookup(ResourceLocation.parse(Spell.FIREBALL), ChantMode.SHORTENED);
        var start = shortened.lines().getFirst();
        if (!start.lead().equals("I call the") || !start.zh().equals("此刻唤来"))
            throw new AssertionError("Short Fireball chant starts in the middle of a sentence");
        check(Spell.FLAMETHROWER, ModEntities.FLAMETHROWER.get().getDescriptionId(), 3, 160);
        check(Spell.EX_FLAME, ModEntities.EX_FLAME.get().getDescriptionId(), 5, 160);
        check(Spell.EXODUS, ModEntities.EXODUS.get().getDescriptionId(), 8, 240);
    }

    private static void check(String id, String entityKey, int lines, int duration) {
        var spell = ResourceLocation.parse(id);
        var full = ChantResources.lookup(spell, ChantMode.FULL);
        var shortened = ChantResources.lookup(spell, ChantMode.SHORTENED);
        if (entityKey != null && !entityKey.equals(spell.toLanguageKey("entity")))
            throw new AssertionError("Wrong entity for " + id + ": " + entityKey);
        if (full == null || full.lines().size() != lines || full.lines().getLast().end() != duration
                || shortened == null || (id.equals(Spell.FLOOD) || id.equals(Spell.ICICLE_EDGE) || id.equals(Spell.ICICLE_FIELD)
                || id.equals(Spell.ICE_FORTRESS)
                            || id.equals(Spell.WATER_SPLASH)
                ? !shortened.equals(full) : shortened.lines().size() >= lines)
                || !full.lines().getLast().zh().equals(shortened.lines().getLast().zh())
                || ChantResources.lookup(spell, ChantMode.SILENT) != null)
            throw new AssertionError("Missing or swapped client chant: " + id);
    }
}
