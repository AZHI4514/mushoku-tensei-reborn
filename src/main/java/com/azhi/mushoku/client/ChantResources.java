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
            for (String id : List.of(Spell.ICE_SMASH, Spell.WATER, Spell.DEEP_MIST, Spell.FLOOD,
                    Spell.ICICLE_BREAK, Spell.ICICLE_EDGE, Spell.ICICLE_FIELD, Spell.WATERFALL, Spell.BLIZZARD,
                    Spell.STORM, Spell.LIGHTNING,
                    Spell.ROCK_BULLET, Spell.LANCE, Spell.PILLAR, Spell.STONE_CANNON,
                    Spell.FORTRESS, Spell.HEDGEHOG, Spell.SANDSTORM,
                    Spell.BURNING_PLACE, Spell.HEAT_HAND, Spell.FLAME_SLICE, Spell.FIREBALL, Spell.EX_FLAME, Spell.FLAMETHROWER,
                    Spell.EXODUS, Spell.SONIC_BOOM, Spell.SONIC_BLAST,
                    Spell.HEALING, Spell.CONFINEMENT)) {
                var spell = ResourceLocation.parse(id);
                var path = spell.withPath("chant/" + spell.getPath() + ".json");
                try (var reader = manager.openAsReader(path)) {
                    var text = new ChantText(List.of(gson.fromJson(reader, ChantText.Line[].class)));
                    int duration = switch (id) {
                        case Spell.FORTRESS, Spell.HEDGEHOG, Spell.EXODUS, Spell.SONIC_BLAST -> 240;
                        case Spell.SONIC_BOOM, Spell.LANCE, Spell.PILLAR, Spell.STONE_CANNON,
                                Spell.EX_FLAME, Spell.FLAMETHROWER -> 160;
                        case Spell.BLIZZARD -> 240;
                        case Spell.STORM, Spell.SANDSTORM -> 400;
                        case Spell.LIGHTNING, Spell.CONFINEMENT -> 600;
                        case Spell.WATERFALL, Spell.DEEP_MIST, Spell.FLOOD, Spell.ICICLE_BREAK, Spell.ICICLE_EDGE, Spell.ICICLE_FIELD -> 160;
                        default -> 100;
                    };
                    int expectedLines = switch (id) {
                        case Spell.CONFINEMENT, Spell.EXODUS, Spell.BLIZZARD, Spell.STORM, Spell.LIGHTNING, Spell.SANDSTORM -> 8;
                        case Spell.DEEP_MIST, Spell.HEALING, Spell.ICE_SMASH, Spell.ICICLE_BREAK, Spell.ICICLE_FIELD -> 4;
                        case Spell.FIREBALL -> 7;
                        case Spell.WATERFALL -> 6;
                        case Spell.EX_FLAME, Spell.HEDGEHOG, Spell.SONIC_BLAST -> 5;
                        default -> 3;
                    };
                    if (text.lines().size() != expectedLines || text.lines().getLast().end() != duration)
                        throw new IllegalArgumentException("Incomplete chant");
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
                    // Only a shortened verse is attested for these spells. Scale it to both clocks.
                    loaded.put(spell, id.equals(Spell.FLOOD) || id.equals(Spell.ICICLE_EDGE) || id.equals(Spell.ICICLE_FIELD)
                            ? new ChantWords(text, text) : ChantWords.of(text));
                } catch (Exception error) {
                    LogUtils.getLogger().error("Cannot display chant {}", path, error);
                }
            }
            chants = Map.copyOf(loaded);
        });
    }
}
