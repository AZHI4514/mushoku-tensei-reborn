package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SpellDataGameTests {
    @GameTest(template = "gametest_empty")
    public static void keepsGoodFilesAndIdentifiesInvalidNeighbors(GameTestHelper h) throws Exception {
        var resource = ResourceLocation.parse("mushoku_tensei_reborn:spell/water_waterball.json");
        com.google.gson.JsonElement water;
        try (var reader = h.getLevel().getServer().getResourceManager().openAsReader(resource)) {
            water = JsonParser.parseReader(reader);
        }
        var id = ResourceLocation.parse(Spell.WATER);
        var bad = ResourceLocation.parse("sample:bad");
        Map<String, Consumer<JsonObject>> mutations = Map.of(
                "school", j -> j.addProperty("school", "mixed"), "rank", j -> j.addProperty("rank", "unknown"),
                "mana", j -> j.addProperty("mana", -1), "chant_ticks", j -> j.addProperty("chant_ticks", 0),
                "recovery_ticks", j -> j.addProperty("recovery_ticks", 1.5), "name", j -> j.remove("name"),
                "activation", j -> j.addProperty("activation", "ritual"), "effect", j -> j.addProperty("effect", "sample:missing"),
                "declared id", j -> j.addProperty("id", "sample:wrong"));
        mutations.forEach((field, mutate) -> {
            var copy = water.getAsJsonObject().deepCopy();
            copy.addProperty("id", bad.toString());
            mutate.accept(copy);
            var errors = new ArrayList<String>();
            var catalog = SpellData.decode(Map.of(id, water, bad, copy), Map.of(), Spell.WATER_EFFECT::equals, errors::add);
            h.assertTrue(catalog.find(Spell.WATER).chantTicks() == 100, "missing water");
            h.assertTrue(catalog.find(bad.toString()) == null, "accepted " + field);
            h.assertTrue(errors.size() == 1, errors.toString());
            h.assertTrue(errors.getFirst().contains("data/sample/spell/bad.json (sample:bad)"), errors.toString());
            h.assertTrue(!errors.getFirst().endsWith(": "), errors.toString());
        });
        h.succeed();
    }
}
