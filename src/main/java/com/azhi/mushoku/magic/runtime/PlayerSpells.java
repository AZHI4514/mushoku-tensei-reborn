package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellCatalog;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellUiPackets.Outcome;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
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
    private static final Codec<Long> COUNT = Codec.LONG.validate(count -> count >= 0 ? DataResult.success(count)
            : DataResult.error(() -> "negative casts"));
    private static final Codec<ChantMastery> MASTERY = RecordCodecBuilder.create(i -> i.group(
            COUNT.fieldOf("full").forGetter(ChantMastery::full),
            COUNT.fieldOf("shortened").forGetter(ChantMastery::shortened),
            COUNT.fieldOf("silent").forGetter(ChantMastery::silent)
    ).apply(i, ChantMastery::new));
    private static final Codec<SpellProgress> CURRENT = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, SpellData.SCHOOL).fieldOf("learned").forGetter(SpellProgress::known),
            Codec.STRING.optionalFieldOf("selected").forGetter(p -> Optional.ofNullable(p.selected())),
            Codec.unboundedMap(SpellData.SCHOOL, MASTERY).fieldOf("mastery").forGetter(SpellProgress::masteries),
            Codec.STRING.listOf().optionalFieldOf("bar").forGetter(p -> Optional.of(p.bar()))
    ).apply(i, (known, selected, masteries, bar) -> bar
            .map(ids -> new SpellProgress(known, selected.orElse(null), masteries, ids))
            .orElseGet(() -> new SpellProgress(known, selected.orElse(null), masteries))));

    // Keep the legacy format read-only. The distinct "learned" key prevents an invalid new record
    // with no learned spells from accidentally decoding as an empty legacy record.
    private record Legacy(Map<String, SpellProgress.Practice> known, Optional<String> selected) {}
    private static final Codec<SpellProgress.Practice> PRACTICE = RecordCodecBuilder.create(i -> i.group(
            SpellData.SCHOOL.fieldOf("school").forGetter(SpellProgress.Practice::school),
            COUNT.fieldOf("casts").forGetter(SpellProgress.Practice::count)
    ).apply(i, SpellProgress.Practice::new));
    private static final Codec<Legacy> LEGACY = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, PRACTICE).fieldOf("known").forGetter(Legacy::known),
            Codec.STRING.optionalFieldOf("selected").forGetter(Legacy::selected)
    ).apply(i, Legacy::new));
    static final Codec<SpellProgress> CODEC = Codec.withAlternative(CURRENT, LEGACY,
            old -> new SpellProgress(old.known(), old.selected().orElse(null)));

    public static final Supplier<AttachmentType<SpellProgress>> KNOWN = PlayerMana.ATTACHMENTS.register("known_spells",
            () -> AttachmentType.builder(() -> SpellProgress.EMPTY).serialize(CODEC).copyOnDeath().build());

    private PlayerSpells() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(PlayerSpells::loaded);
        gameBus.addListener(PlayerSpells::login);
        gameBus.addListener(PlayerSpells::reload);
        gameBus.addListener(PlayerSpells::respawn);
    }

    /** NeoForge fires LoadFromFile after deserializing an existing player, including the integrated-server owner. */
    public static void loaded(PlayerEvent.LoadFromFile event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.hasData(KNOWN)) {
            player.setData(KNOWN, SpellProgress.LEGACY);
        }
    }

    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    public static void reload(OnDatapackSyncEvent event) {
        // The individual login hook also fires before PlayerLoggedInEvent. Never initialize during file loading.
        if (event.getPlayer() != null) return;
        event.getPlayerList().getPlayers().forEach(player -> {
            PlayerChants.revalidate(player);
            sync(player);
        });
    }

    static SpellProgress current(ServerPlayer player) {
        var old = player.getData(KNOWN);
        var current = old.reconcile(SpellData.catalog());
        if (old != current) player.setData(KNOWN, current);
        return current;
    }

    static void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new SpellUiPackets.View(SpellView.of(SpellData.catalog(), current(player))));
    }

    static Outcome learnFromBook(ServerPlayer player, InteractionHand hand, ResourceLocation requested) {
        if (PlayerChants.active(player)) return Outcome.CHANTING;
        if (!player.isAlive() || player.isSpectator()) return Outcome.UNAVAILABLE;
        if (!(player.getItemInHand(hand).getItem() instanceof SpellBook book)) return Outcome.WRONG_BOOK;
        return read(player, book.school(), requested.toString(), SpellData.catalog());
    }

    static Outcome read(ServerPlayer player, Spell.School school, String spellId, SpellCatalog catalog) {
        var spell = catalog.find(spellId);
        if (spell == null) return Outcome.UNAVAILABLE;
        if (spell.school() != school) return Outcome.WRONG_BOOK;
        var progress = current(player);
        return switch (progress.eligibility(spell, catalog)) {
            case ALREADY_KNOWN -> Outcome.ALREADY_KNOWN;
            case INSUFFICIENT -> Outcome.INSUFFICIENT;
            case UNAVAILABLE -> Outcome.UNAVAILABLE;
            case CAN_LEARN -> {
                player.setData(KNOWN, progress.learn(spell, catalog));
                yield Outcome.LEARNED;
            }
        };
    }

    static void message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("magic.mushoku_tensei_reborn." + key, args), true);
    }

    static void promptForSelection(ServerPlayer player) {
        if (!current(player).known().isEmpty()) {
            message(player, "empty_bar", Component.keybind("key.mushoku_tensei_reborn.magic_panel"));
            return;
        }
        message(player, "learn_first", Component.keybind("key.use"),
                Component.translatable("item.mushoku_tensei_reborn.spell_book_water"));
    }

    static void editBar(ServerPlayer player, ResourceLocation requested, boolean add) {
        if (!player.isAlive() || player.isSpectator() || PlayerChants.active(player)) return;
        var previous = current(player);
        var updated = previous.setSlot(requested.toString(), add, SpellData.catalog());
        if (updated == previous) return;
        player.setData(KNOWN, updated);
        sync(player);
    }

    static void select(ServerPlayer player, Optional<ResourceLocation> requested) {
        var catalog = SpellData.catalog();
        var previous = current(player);
        var current = previous;
        String reason = null;
        if (PlayerChants.active(player)) reason = "chanting";
        else if (requested.isEmpty()) current = previous.next(catalog);
        else if (previous.bar().contains(requested.get().toString()) && previous.knows(catalog.find(requested.get().toString())))
            current = previous.select(requested.get().toString(), catalog);
        else reason = "invalid_selection";
        if (previous != current) {
            player.setData(KNOWN, current);
            sync(player);
        }
        var selected = catalog.find(current.selected());
        if (selected == null) promptForSelection(player);
        else if (reason != null) message(player, reason, Component.translatable(selected.name()));
        else player.displayClientMessage(Component.translatable(selected.name()), true);
    }
}
