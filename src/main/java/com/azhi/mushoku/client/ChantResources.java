package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantText;
import com.azhi.mushoku.magic.core.Spell;
import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ChantResources {
    private static Map<ResourceLocation, ChantWords> chants = Map.of();
    private ChantResources() {}

    static ChantText lookup(ResourceLocation spell, ChantMode mode) {
        var words = chants.get(spell);
        return words == null ? null : words.forMode(mode);
    }

    @SubscribeEvent public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            var loaded = new HashMap<ResourceLocation, ChantWords>();
            var gson = new Gson();
            for (String id : List.of(Spell.ICE_BLADE, Spell.ICE_SMASH, Spell.WATER_ARROW, Spell.WATER_SHIELD, Spell.WATER,
                    Spell.DEEP_MIST, Spell.FLOOD, Spell.ICE_FORTRESS, Spell.ICE_LANCE, Spell.ICE_PILLAR,
                    Spell.ICICLE_BREAK, Spell.ICICLE_EDGE, Spell.ICICLE_FIELD, Spell.WATER_SPLASH, Spell.WATER_CANNON,
                    Spell.WATERFALL, Spell.BLIZZARD, Spell.SQUALL, Spell.STORM, Spell.LIGHTNING,
                    Spell.ABSOLUTE_ZERO, Spell.BURNING_PLACE, Spell.FIREBALL, Spell.FLAME_SLICE, Spell.HEAT_HAND,
                    Spell.EX_FLAME, Spell.FLAMETHROWER, Spell.EXODUS, Spell.SONIC_BOOM, Spell.WIND_BLAST,
                    Spell.SONIC_BLAST, Spell.TORNADO, Spell.ROCK_BULLET, Spell.LANCE, Spell.PILLAR,
                    Spell.STONE_CANNON, Spell.FORTRESS, Spell.HEDGEHOG, Spell.SANDSTORM, Spell.HEALING,
                    Spell.EX_HEALING, Spell.PHYSICAL_SHIELD, Spell.CONFINEMENT)) {
                var spell = ResourceLocation.parse(id);
                var path = spell.withPath("chant/" + spell.getPath() + ".json");
                try (var reader = manager.openAsReader(path)) {
                    var text = new ChantText(List.of(gson.fromJson(reader, ChantText.Line[].class)));
                    int duration = switch (id) {
                        case Spell.FORTRESS, Spell.HEDGEHOG, Spell.EXODUS, Spell.SONIC_BLAST -> 240;
                        case Spell.PHYSICAL_SHIELD, Spell.WIND_BLAST, Spell.SONIC_BOOM,
                                Spell.LANCE, Spell.PILLAR, Spell.STONE_CANNON,
                                Spell.EX_FLAME, Spell.FLAMETHROWER, Spell.EX_HEALING -> 160;
                        case Spell.BLIZZARD, Spell.SQUALL -> 240;
                        case Spell.STORM, Spell.SANDSTORM, Spell.TORNADO -> 400;
                        case Spell.LIGHTNING, Spell.CONFINEMENT -> 600;
                        case Spell.ABSOLUTE_ZERO -> 900;
                        case Spell.DEEP_MIST, Spell.FLOOD, Spell.ICICLE_BREAK,
                                Spell.ICICLE_EDGE, Spell.ICICLE_FIELD, Spell.ICE_FORTRESS, Spell.ICE_LANCE,
                                Spell.ICE_PILLAR, Spell.WATER_CANNON, Spell.WATER_SPLASH, Spell.WATERFALL -> 160;
                        default -> 100;
                    };
                    int expectedLines = switch (id) {
                        case Spell.CONFINEMENT, Spell.EXODUS, Spell.BLIZZARD, Spell.STORM, Spell.LIGHTNING, Spell.SANDSTORM, Spell.TORNADO -> 8;
                        case Spell.DEEP_MIST, Spell.HEALING, Spell.EX_HEALING, Spell.ICE_SMASH,
                                Spell.ICICLE_BREAK, Spell.ICICLE_FIELD, Spell.ICE_LANCE, Spell.WATER_CANNON,
                                Spell.WATER_SHIELD -> 4;
                        case Spell.ICE_FORTRESS -> 1;
                        case Spell.FIREBALL, Spell.SQUALL -> 7;
                        case Spell.WATERFALL -> 6;
                        case Spell.EX_FLAME, Spell.HEDGEHOG, Spell.SONIC_BLAST, Spell.ABSOLUTE_ZERO -> 5;
                        default -> 3;
                    };
                    if (text.lines().size() != expectedLines || text.lines().getLast().end() != duration)
                        throw new IllegalArgumentException("Incomplete chant");
                    // Ice Lance has two distinct project-original verses, not a suffix of the full one.
                    if (id.equals(Spell.ICE_LANCE)) {
                        var shortPath = spell.withPath("chant/shortened/" + spell.getPath() + ".json");
                        try (var shortReader = manager.openAsReader(shortPath)) {
                            var verse = new ChantText(List.of(gson.fromJson(shortReader, ChantText.Line[].class)));
                            if (verse.lines().size() != 3 || verse.lines().getLast().end() != 60)
                                throw new IllegalArgumentException("Incomplete shortened Ice Lance chant");
                            loaded.put(spell, new ChantWords(text, verse));
                        }
                        continue;
                    }
                    // Squall has two project-original texts. Its short form is not a suffix.
                    if (spell.equals(ResourceLocation.parse(Spell.SQUALL))) {
                        var shortPath = spell.withPath("chant/shortened/" + spell.getPath() + ".json");
                        try (var abridged = manager.openAsReader(shortPath)) {
                            var verse = new ChantText(List.of(gson.fromJson(abridged, ChantText.Line[].class)));
                            if (verse.lines().size() != 3 || verse.lines().getLast().end() != 100)
                                throw new IllegalArgumentException("Incomplete shortened Squall chant");
                            loaded.put(spell, new ChantWords(text, verse));
                        }
                        continue;
                    }
                    if (Spell.WATERFALL.equals(id)) {
                        // Waterfall has two original verses. Its short form is not a suffix.
                        var shortPath = spell.withPath("chant/short/" + spell.getPath() + ".json");
                        try (var shortReader = manager.openAsReader(shortPath)) {
                            var verse = new ChantText(List.of(gson.fromJson(shortReader, ChantText.Line[].class)));
                            if (verse.lines().size() != 3 || verse.lines().getLast().end() != 60)
                                throw new IllegalArgumentException("Incomplete short chant");
                            loaded.put(spell, new ChantWords(text, verse));
                        }
                        continue;
                    }
                    // These spells have a single approved verse. Scale it to both clocks.
                    loaded.put(spell, id.equals(Spell.FLOOD) || id.equals(Spell.ICICLE_EDGE) || id.equals(Spell.ICICLE_FIELD)
                            || id.equals(Spell.ICE_FORTRESS)
                            || id.equals(Spell.WATER_SPLASH)
                            ? new ChantWords(text, text) : ChantWords.of(text));
                } catch (Exception error) {
                    LogUtils.getLogger().error("Cannot display chant {}", path, error);
                }
            }
            chants = Map.copyOf(loaded);
        });
    }
}
