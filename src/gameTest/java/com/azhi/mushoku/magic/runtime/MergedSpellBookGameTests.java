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
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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

    @GameTest(template = "gametest_exodus")
    public static void exodusCrossesTheSealButNeitherBlastOpensIt(GameTestHelper h) {
        var level = h.getLevel();
        var origin = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 5, 15)));
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FireCaster"));
        caster.setPos(origin.add(0, 0, -10));
        caster.setYRot(0);
        caster.setXRot(0);
        var prisoner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Prisoner"));
        prisoner.setPos(origin);
        prisoner.setItemInHand(HAND, ModItems.FIRE_BOOK.toStack());
        study(h, prisoner, Spell.FIREBALL, Outcome.LEARNED);
        var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                origin, level.getGameTime(), ConfinementView.Stage.SEALED, -1, 0);
        ConfinementData.publish(level, seal);
        try {
            try (var blasts = new FlameExplosionProbe(h)) {
                h.assertTrue(ExFlameEntity.launch(caster), "Missing Ex-Flame");
                var ball = level.getEntitiesOfClass(ExFlameEntity.class, caster.getBoundingBox().inflate(4),
                        shot -> shot.getOwner() == caster).getFirst();
                for (int i = 0; i < 8 && ball.impactTime() < 0; ++i) ball.tick();
                h.assertTrue(ball.impactTime() >= 0 && Math.abs(ball.getZ() - origin.z + 4) < .3,
                        "Ex-Flame missed the near wall of the seal");
                blasts.expectOne(ball, ball.getBoundingBox().getCenter(), 2);
                ball.discard();
            }
            h.assertTrue(seal.equals(ConfinementData.inside(prisoner, true)), "Ex-Flame broke the seal");
            var pig = h.spawn(EntityType.PIG, new BlockPos(13, 5, 15));
            pig.setNoAi(true);
            pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            pig.setHealth(100);
            // Stop the full-sized projectile beyond the far wall, with its front touching obsidian.
            h.setBlock(new BlockPos(13, 6, 24), Blocks.OBSIDIAN);
            try (var blasts = new FlameExplosionProbe(h)) {
                h.assertTrue(ExodusFlameEntity.launch(caster), "Missing Exodus");
                var shot = level.getEntitiesOfClass(ExodusFlameEntity.class, caster.getBoundingBox().inflate(4),
                        entity -> entity.getOwner() == caster).getFirst();
                for (int i = 0; i < 20 && shot.stopped() < 0; ++i) shot.tick();
                h.assertTrue(shot.stopped() >= 0 && Math.abs(shot.getZ() - origin.z - 6) < .001,
                        "Exodus must cross both walls and stop at the obsidian");
                h.assertTrue(pig.getHealth() == 64, "Expected one 36-point hit inside the seal");
                blasts.expectOne(shot, shot.position(), 5);
                shot.discard();
            }
            PlayerChants.start(prisoner);
            h.assertTrue(seal.equals(ConfinementData.inside(prisoner, true)) && !PlayerChants.active(prisoner)
                    && prisoner.getData(PlayerMana.MANA) == 100, "Blast removed confinement or silence");
        } finally {
            ConfinementData.publish(level, seal.stage(ConfinementView.Stage.REMOVE));
        }
        PlayerChants.start(prisoner);
        h.assertTrue(PlayerChants.active(prisoner), "Fireball did not become available after removal");
        PlayerChants.interrupt(prisoner, false);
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
