package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellCatalog;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

public final class SpellData extends SimplePreparableReloadListener<SpellCatalog> {
    private static final Gson GSON = new Gson();
    static final Codec<Spell.School> SCHOOL = enumCodec(Spell.School.values());
    private static final Codec<Spell.Rank> RANK = enumCodec(Spell.Rank.values());
    private static final Codec<String> ID = ResourceLocation.CODEC.xmap(ResourceLocation::toString, ResourceLocation::parse);
    private static final Codec<String> NAME = Codec.STRING.validate(s -> s.isBlank()
            ? DataResult.error(() -> "empty display name") : DataResult.success(s));
    private static final Codec<String> CHANT = Codec.STRING.validate(s -> "chant".equals(s)
            ? DataResult.success(s) : DataResult.error(() -> "unknown activation " + s));
    private static final Codec<Spell> DEFINITION = RecordCodecBuilder.create(i -> i.group(
            ID.fieldOf("id").forGetter(Spell::id), NAME.fieldOf("name").forGetter(Spell::name),
            SCHOOL.fieldOf("school").forGetter(Spell::school), RANK.fieldOf("rank").forGetter(Spell::rank),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("mana").forGetter(Spell::mana),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("chant_ticks").forGetter(Spell::chantTicks),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("recovery_ticks").forGetter(Spell::recoveryTicks),
            CHANT.fieldOf("activation").forGetter(Spell::activation), ID.fieldOf("effect").forGetter(Spell::effect),
            Codec.BOOL.optionalFieldOf("direct_study", false).forGetter(Spell::directStudy)
    ).apply(i, Spell::new));

    private static volatile SpellCatalog catalog = new SpellCatalog(List.of(), Map.of());

    static <E extends Enum<E>> Codec<E> enumCodec(E[] values) {
        return Codec.STRING.comapFlatMap(key -> Arrays.stream(values)
                .filter(e -> e.name().toLowerCase(Locale.ROOT).equals(key)).findFirst()
                .map(DataResult::success).orElseGet(() -> DataResult.error(() -> "unknown "
                        + values[0].getDeclaringClass().getSimpleName() + " '" + key + "'")),
                e -> e.name().toLowerCase(Locale.ROOT));
    }

    public static SpellCatalog catalog() { return catalog; }

    public static void register(AddReloadListenerEvent event) { event.addListener(new SpellData()); }

    @Override protected SpellCatalog prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, JsonElement> definitions = new HashMap<>();
        Map<ResourceLocation, JsonElement> levels = new HashMap<>();
        SimpleJsonResourceReloadListener.scanDirectory(manager, "spell", GSON, definitions);
        SimpleJsonResourceReloadListener.scanDirectory(manager, "spell_threshold", GSON, levels);
        return decode(definitions, levels, SpellEffects::contains, LogUtils.getLogger()::error);
    }

    static SpellCatalog decode(Map<ResourceLocation, JsonElement> definitions, Map<ResourceLocation, JsonElement> levels,
                               Predicate<String> hasEffect, Consumer<String> error) {
        var valid = new ArrayList<Spell>();
        definitions.forEach((id, json) -> {
            try {
                Spell spell = DEFINITION.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (!id.toString().equals(spell.id())) throw new IllegalArgumentException("declared id " + spell.id());
                if (!hasEffect.test(spell.effect())) throw new IllegalArgumentException("unknown effect " + spell.effect());
                for (String key : List.of("mana", "chant_ticks", "recovery_ticks")) {
                    try { json.getAsJsonObject().get(key).getAsBigDecimal().intValueExact(); }
                    catch (ArithmeticException ex) { throw new IllegalArgumentException("invalid integer " + key); }
                }
                valid.add(spell);
            } catch (RuntimeException ex) {
                error.accept("data/" + id.getNamespace() + "/spell/" + id.getPath() + ".json (" + id + "): " + ex.getMessage());
            }
        });
        var thresholds = new HashMap<Spell.Cell, Long>();
        levels.forEach((id, json) -> {
            try {
                // One replaceable file per school, e.g. spell_threshold/water.json.
                if (!id.getNamespace().equals(com.azhi.mushoku.Mushoku.MOD_ID))
                    throw new IllegalArgumentException("threshold must target the mod namespace");
                var school = SCHOOL.parse(JsonOps.INSTANCE, new com.google.gson.JsonPrimitive(id.getPath())).getOrThrow();
                var entries = new HashMap<Spell.Cell, Long>();
                json.getAsJsonObject().entrySet().forEach(entry -> {
                    var rank = RANK.parse(JsonOps.INSTANCE, new com.google.gson.JsonPrimitive(entry.getKey())).getOrThrow();
                    var number = entry.getValue().getAsJsonPrimitive();
                    if (!number.isNumber()) throw new IllegalArgumentException("expected a number for " + rank);
                    long count = number.getAsBigDecimal().longValueExact();
                    // Barrier has no lower-rank training spell. Its first textbook chapter is open.
                    boolean introductory = school == Spell.School.BARRIER && rank == Spell.Rank.KING;
                    if (rank == Spell.Rank.BEGINNER || count < 0 || (count == 0 && !introductory))
                        throw new IllegalArgumentException("invalid threshold for " + rank);
                    entries.put(new Spell.Cell(school, rank), count);
                });
                thresholds.putAll(entries);
            } catch (RuntimeException ex) { error.accept(id + " (spell_threshold/" + id.getPath() + ".json): " + ex.getMessage()); }
        });
        return new SpellCatalog(valid, thresholds);
    }

    @Override protected void apply(SpellCatalog loaded, ResourceManager manager, ProfilerFiller profiler) { catalog = loaded; }
}
