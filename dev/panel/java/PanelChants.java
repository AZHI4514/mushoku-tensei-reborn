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
        check(Spell.WATER, null, 3, 100);
        check(Spell.DEEP_MIST, null, 4, 160);
        check(Spell.FLOOD, null, 3, 160);
        check(Spell.SONIC_BLAST, ModEntities.SONIC_BLAST.get().getDescriptionId(), 5, 240);
        check(Spell.ICICLE_FIELD, null, 4, 160);
        check(Spell.ICICLE_BREAK, ModEntities.ICICLE_BREAK.get().getDescriptionId(), 4, 160);
        check(Spell.ICE_LANCE, ModEntities.ICE_LANCE.get().getDescriptionId(), 4, 160);
        var lance = ChantResources.lookup(ResourceLocation.parse(Spell.ICE_LANCE), ChantMode.SHORTENED);
        if (lance.lines().size() != 3 || lance.lines().getLast().end() != 60
                || !lance.lines().getFirst().lead().equals("Frost,")
                || !lance.lines().get(1).zh().equals("破土贯敌。"))
            throw new AssertionError("Ice Lance must use its own abbreviated bilingual verse");
        check(Spell.ICICLE_EDGE, ModEntities.ICICLE_EDGE.get().getDescriptionId(), 3, 160);
        check(Spell.BLIZZARD, null, 8, 240);
        check(Spell.STORM, null, 8, 400);
        check(Spell.LIGHTNING, null, 8, 600);
        check(Spell.BURNING_PLACE, null, 3, 100);
        check(Spell.ROCK_BULLET, ModEntities.ROCK_BULLET.get().getDescriptionId(), 3, 100);
        check(Spell.LANCE, null, 3, 160);
        check(Spell.FORTRESS, null, 3, 240);
        check(Spell.HEAT_HAND, null, 3, 100);
        check(Spell.SONIC_BOOM, ModEntities.SONIC_BOOM.get().getDescriptionId(), 3, 160);
        check(Spell.FLAME_SLICE, ModEntities.FLAME_SLICE.get().getDescriptionId(), 3, 100);
        check(Spell.STONE_CANNON, ModEntities.STONE_CANNON.get().getDescriptionId(), 3, 160);
        check(Spell.PILLAR, ModEntities.EARTH_PILLAR.get().getDescriptionId(), 3, 160);
        check(Spell.SANDSTORM, null, 8, 400);
        check(Spell.HEDGEHOG, ModEntities.HEDGEHOG.get().getDescriptionId(), 5, 240);
        check(Spell.HEALING, null, 4, 100);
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
                ? !shortened.equals(full) : shortened.lines().size() >= lines)
                || !full.lines().getLast().zh().equals(shortened.lines().getLast().zh())
                || ChantResources.lookup(spell, ChantMode.SILENT) != null)
            throw new AssertionError("Missing or swapped client chant: " + id);
    }
}
