package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellCatalog;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class PlayerSpells {
    private static final Codec<SpellProgress.Practice> PRACTICE = RecordCodecBuilder.create(i -> i.group(
            SpellData.SCHOOL.fieldOf("school").forGetter(SpellProgress.Practice::school),
            Codec.LONG.validate(count -> count >= 0 ? DataResult.success(count)
                    : DataResult.error(() -> "negative casts")).fieldOf("casts").forGetter(SpellProgress.Practice::count)
    ).apply(i, SpellProgress.Practice::new));
    static final Codec<SpellProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, PRACTICE).fieldOf("known").forGetter(SpellProgress::known),
            Codec.STRING.optionalFieldOf("selected").forGetter(p -> Optional.ofNullable(p.selected()))
    ).apply(i, (known, selected) -> new SpellProgress(known, selected.orElse(null))));
    public static final Supplier<AttachmentType<SpellProgress>> KNOWN = PlayerMana.ATTACHMENTS.register("known_spells",
            () -> AttachmentType.builder(() -> SpellProgress.EMPTY).serialize(CODEC).copyOnDeath().build());

    private PlayerSpells() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(PlayerSpells::loaded);
        gameBus.addListener(PlayerSpells::login);
        gameBus.addListener(PlayerSpells::reload);
    }

    /** NeoForge fires LoadFromFile after deserializing an existing player, including the integrated-server owner. */
    public static void loaded(PlayerEvent.LoadFromFile event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.hasData(KNOWN)) {
            player.setData(KNOWN, SpellProgress.LEGACY);
        }
    }

    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) current(player);
    }

    public static void reload(OnDatapackSyncEvent event) {
        // The individual login hook also fires before PlayerLoggedInEvent. Never initialize during file loading.
        if (event.getPlayer() != null) return;
        event.getPlayerList().getPlayers().forEach(player -> {
            current(player);
            PlayerChants.revalidate(player);
        });
    }

    static SpellProgress current(ServerPlayer player) {
        var old = player.getData(KNOWN);
        var current = old.reconcile(SpellData.catalog());
        if (old != current) player.setData(KNOWN, current);
        return current;
    }

    static void read(ServerPlayer player, Spell.School school, String spellId) {
        read(player, school, spellId, SpellData.catalog());
    }

    static void read(ServerPlayer player, Spell.School school, String spellId, SpellCatalog catalog) {
        var spell = catalog.find(spellId);
        if (spell == null || spell.school() != school) { message(player, "unavailable"); return; }
        var progress = current(player);
        var name = Component.translatable(spell.name());
        switch (progress.eligibility(spell, catalog)) {
            case ALREADY_KNOWN -> message(player, "already_known", name);
            case INSUFFICIENT -> message(player, "practice_needed", label(school));
            case UNAVAILABLE -> message(player, "unavailable");
            case CAN_LEARN -> {
                var learned = progress.learn(spell, catalog);
                player.setData(KNOWN, learned);
                var highest = learned.title(school, catalog).orElseThrow();
                var title = Component.translatable("magic.mushoku_tensei_reborn.title", label(school), label(highest));
                message(player, "learned", name, title);
            }
        }
    }

    private static Component label(Enum<?> value) {
        return Component.translatable("magic.mushoku_tensei_reborn." + value.getDeclaringClass().getSimpleName()
                .toLowerCase(Locale.ROOT) + "." + value.name().toLowerCase(Locale.ROOT));
    }

    static void message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("magic.mushoku_tensei_reborn." + key, args), true);
    }

    static void select(ServerPlayer player, Optional<ResourceLocation> requested) {
        var catalog = SpellData.catalog();
        var previous = current(player);
        var current = previous;
        String reason = null;
        if (PlayerChants.active(player)) reason = "chanting";
        else if (requested.isEmpty()) current = previous.next(catalog);
        else if (previous.knows(catalog.find(requested.get().toString()))) current = previous.select(requested.get().toString(), catalog);
        else reason = "invalid_selection";
        if (previous != current) player.setData(KNOWN, current);
        var selected = catalog.find(current.selected());
        if (selected == null) message(player, "learn_first");
        else if (reason != null) message(player, reason, Component.translatable(selected.name()));
        else player.displayClientMessage(Component.translatable(selected.name()), true);
    }
}
