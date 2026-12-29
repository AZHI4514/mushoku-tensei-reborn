package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellUiPackets.Outcome;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class MergedSpellBookGameTests {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static void study(GameTestHelper h, ServerPlayer player, String id, Outcome expected) {
        var result = PlayerSpells.learnFromBook(player, HAND, ResourceLocation.parse(id));
        h.assertTrue(result == expected, "Book result for " + id + " expected " + expected + " got " + result);
    }

    @GameTest(template = "gametest_empty")
    public static void oneReaderKeepsTheTwoKindsOfOpenChapterSeparate(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Reader"));
        player.setItemInHand(HAND, ModItems.EARTH_BOOK.toStack());
        study(h, player, Spell.LANCE, Outcome.UNAVAILABLE);
        study(h, player, Spell.PILLAR, Outcome.UNAVAILABLE);
        study(h, player, Spell.FORTRESS, Outcome.UNAVAILABLE);
        study(h, player, Spell.HEDGEHOG, Outcome.LEARNED);
        study(h, player, Spell.CONFINEMENT, Outcome.WRONG_BOOK);
        player.setItemInHand(HAND, ModItems.BARRIER_BOOK.toStack());
        study(h, player, Spell.CONFINEMENT, Outcome.LEARNED);
        player.setItemInHand(HAND, ModItems.FIRE_BOOK.toStack());
        study(h, player, Spell.FIREBALL, Outcome.LEARNED);
        study(h, player, Spell.FLAME_SLICE, Outcome.LEARNED);
        study(h, player, Spell.BURNING_PLACE, Outcome.LEARNED);
        study(h, player, Spell.EX_FLAME, Outcome.INSUFFICIENT);
        study(h, player, Spell.EXODUS, Outcome.INSUFFICIENT);
        var progress = PlayerSpells.current(player);
        h.assertTrue(progress.known().size() == 5 && progress.bar().equals(List.of(Spell.HEDGEHOG))
                && progress.masteries().isEmpty(), "Learning changed the initial bar or awarded practice");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void fullSavedBarSurvivesFiveAdditionsAndSync(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Collector"));
        var catalog = SpellData.catalog();
        var original = List.of(Spell.WATER, Spell.DEEP_MIST, Spell.BLIZZARD, Spell.STORM, Spell.LIGHTNING,
                Spell.BURNING_PLACE, Spell.EX_FLAME, Spell.EXODUS, Spell.LANCE, Spell.FORTRESS);
        var additions = List.of(Spell.FIREBALL, Spell.FLAME_SLICE, Spell.PILLAR, Spell.HEDGEHOG, Spell.CONFINEMENT);
        for (var id : original) {
            SpellCommands.grant(player, catalog.find(id));
            PlayerSpells.editBar(player, ResourceLocation.parse(id), true);
        }
        for (var id : additions) {
            h.assertTrue(SpellCommands.grant(player, catalog.find(id)), "Missing new spell " + id);
            PlayerSpells.editBar(player, ResourceLocation.parse(id), true);
            PlayerSpells.select(player, Optional.of(ResourceLocation.parse(id)));
        }
        var progress = PlayerSpells.current(player);
        h.assertTrue(original.equals(progress.bar()) && Spell.WATER.equals(progress.selected()),
                "A full bar accepted or selected a new entry");
        for (int i = 0; i < additions.size(); i++) {
            PlayerSpells.editBar(player, ResourceLocation.parse(original.get(i)), false);
            PlayerSpells.editBar(player, ResourceLocation.parse(additions.get(i)), true);
        }
        var view = SpellView.of(catalog, PlayerSpells.current(player));
        var packet = new SpellUiPackets.View(view);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            SpellUiPackets.View.CODEC.encode(buffer, packet);
            h.assertTrue(SpellUiPackets.View.CODEC.decode(buffer).equals(packet) && !buffer.isReadable(),
                    "Lost catalog entries or bar slots in owner sync");
        } finally {
            buffer.release();
        }
        h.assertTrue(view.entries().stream().filter(SpellView.Entry::learned).count() == 15
                && view.bar().size() == 10 && view.bar().subList(5, 10).equals(additions),
                "The learned catalog and the ten-slot bar must have independent sizes");
        for (int i = 1; i <= 10; i++) {
            PlayerSpells.select(player, Optional.empty());
            h.assertTrue(view.bar().get(i % 10).equals(PlayerSpells.current(player).selected()),
                    "Wrong V selection after replacing slot " + i);
        }
        h.succeed();
    }
}
