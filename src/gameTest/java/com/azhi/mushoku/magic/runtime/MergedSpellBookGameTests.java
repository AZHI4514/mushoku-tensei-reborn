package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Chant;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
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
    @GameTest(template = "gametest_empty")
    public static void everyTextbookHasAnIndependentGrantCommand(GameTestHelper h) {
        var reader = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Reader"));
        int learned = 0;
        for (var item : ModItems.TEXTBOOKS) {
            var book = item.get();
            var spell = SpellData.catalog().find(book.spellId());
            var path = ResourceLocation.parse(spell.id()).getPath();
            ManaCapGameTests.run(reader, "mushoku spell learn @s " + path);
            var progress = PlayerSpells.current(reader);
            learned++;
            h.assertTrue(progress.knows(spell) && progress.known().size() == learned
                    && progress.bar().equals(List.of(ModItems.TEXTBOOKS.getFirst().get().spellId())) && progress.masteries().isEmpty(),
                    "Command printed in the book must grant exactly " + path);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void bookPricesSurviveOwnerSyncAndMatchCastingAtEveryMastery(GameTestHelper h) {
        var reader = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Prices"));
        var catalog = SpellData.catalog();
        var fresh = PlayerSpells.current(reader);
        int cap = PlayerMana.cap(reader);
        h.assertTrue(cap == 10 && reader.getData(PlayerMana.MANA) == cap && fresh.known().isEmpty(),
                "Expected a fresh reader with 10/10 and no grants");
        // A test-only chapter and test wind pulse have no entry on the production shelf.
        var shipped = catalog.all().stream().filter(spell -> !spell.id().equals(SpellTestContent.WIND)
                && !spell.id().equals("mushoku_tensei_reborn:waterball_test_chapter")).toList();
        var shelf = ModItems.TEXTBOOKS.stream().map(item -> item.get().spellId()).toList();
        h.assertTrue(shelf.equals(shipped.stream().map(Spell::id).toList()), "Creative shelf differs from the catalog");
        var expectedAffordable = shipped.stream().filter(spell -> spell.mana() <= cap).map(Spell::id).toList();
        long goal = ChantMastery.THRESHOLD;
        for (var mastery : List.of(ChantMastery.EMPTY, new ChantMastery(goal, goal, 0),
                new ChantMastery(goal, goal, goal))) {
            var progress = fresh;
            for (var school : Spell.School.values()) progress = progress.withMastery(school, mastery);
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                SpellUiPackets.View.CODEC.encode(buffer, new SpellUiPackets.View(SpellView.of(catalog, progress)));
                var view = SpellUiPackets.View.CODEC.decode(buffer).data();
                var affordable = new java.util.ArrayList<String>();
                for (var item : ModItems.TEXTBOOKS) {
                    var book = item.get();
                    var spell = catalog.find(book.spellId());
                    var page = view.find(book.spellId()).orElseThrow();
                    h.assertTrue(!page.learned() && page.school() == book.school() && page.mana() == spell.mana(),
                            "Book price changed in owner sync: " + spell.id() + " expected " + spell.mana()
                                    + " got " + page.mana());
                    var chant = new Chant(spell, mastery);
                    h.assertTrue(chant.start(page.mana() - 1, false, true) == Chant.Result.INSUFFICIENT_MANA
                            && chant.start(page.mana(), false, true) == Chant.Result.STARTED,
                            "Book price does not match the chant threshold: " + spell.id());
                    if (page.mana() <= cap) affordable.add(page.id());
                }
                h.assertTrue(affordable.equals(expectedAffordable) && !buffer.isReadable(),
                        "Wrong creative shelf or affordable spells at 10 mana");
            } finally {
                buffer.release();
            }
        }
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
        SpellCommands.grant(prisoner, SpellData.catalog().find(Spell.FIREBALL));
        var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                origin, level.getGameTime(), ConfinementView.Stage.SEALED, -1, 0);
        ConfinementData.publish(level, seal);
        try {
            var inside = h.spawn(EntityType.VILLAGER, new BlockPos(13, 5, 15));
            inside.setNoAi(true);
            try (var blasts = new FlameExplosionProbe(h)) {
                h.assertTrue(ExFlameEntity.launch(caster), "Missing Ex-Flame");
                var ball = level.getEntitiesOfClass(ExFlameEntity.class, caster.getBoundingBox().inflate(4),
                        shot -> shot.getOwner() == caster).getFirst();
                for (int i = 0; i < 8 && ball.impactTime() < 0; ++i) ball.tick();
                h.assertTrue(ball.impactTime() >= 0 && Math.abs(ball.getZ() - origin.z) < .5
                        && inside.getHealth() == 9, "Ex-Flame did not burst at the prisoner");
                blasts.expectOne(ball, ball.getBoundingBox().getCenter(), 2);
                ball.discard();
            }
            inside.discard();
            h.assertTrue(seal.equals(ConfinementData.inside(prisoner)), "Ex-Flame broke the seal");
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
                h.assertTrue(pig.getHealth() == 80, "Expected one 20-point hit inside the seal");
                blasts.expectOne(shot, shot.position(), 5);
                shot.discard();
            }
            PlayerChants.start(prisoner);
            h.assertTrue(seal.equals(ConfinementData.inside(prisoner)) && !PlayerChants.active(prisoner)
                    && prisoner.getData(PlayerMana.MANA) == 10, "Blast removed confinement or silence");
        } finally {
            ConfinementData.publish(level, seal.stage(ConfinementView.Stage.REMOVE));
        }
        PlayerChants.start(prisoner);
        h.assertTrue(PlayerChants.active(prisoner), "Fireball did not become available after removal");
        PlayerChants.interrupt(prisoner, false);
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void windSpellsSwitchDuringRecoveryWithoutSwappingTheirEffects(GameTestHelper h) {
        var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 3, 2)));
        var p = ConfinementGameTests.player(h, pos, Spell.SONIC_BOOM, ChantMastery.EMPTY);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.SONIC_BLAST));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.SONIC_BLAST), true);
        var nearby = p.getBoundingBox().inflate(5);
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 160);
        var blades = h.getLevel().getEntitiesOfClass(SonicBoomEntity.class, nearby, e -> e.getOwner() == p);
        h.assertTrue(blades.size() == 1 && p.getData(PlayerMana.MANA) == 85,
                "The first cast must launch one 15-mana wind blade");
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.SONIC_BLAST.equals(PlayerSpells.current(p).selected()), "V skipped Sonic Blast");
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 240);
        var waves = h.getLevel().getEntitiesOfClass(SonicBlastEntity.class, nearby, e -> e.getOwner() == p);
        h.assertTrue(waves.size() == 1 && !blades.getFirst().isRemoved() && p.getData(PlayerMana.MANA) == 53
                && PlayerSpells.current(p).mastery(Spell.School.WIND).full() == 2,
                "Expected a distinct 32-mana wave with shared wind practice");
        PlayerSpells.select(p, Optional.empty());
        PlayerChants.start(p);
        h.assertTrue(Spell.SONIC_BOOM.equals(PlayerSpells.current(p).selected()) && !PlayerChants.active(p),
                "Switching back cleared wind blade recovery");
        blades.getFirst().discard();
        waves.getFirst().discard();
        PlayerChants.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void sharedWindVisualsDoNotShareWallDamage(GameTestHelper h) {
        var start = new BlockPos(13, 3, 2);
        var p = ConfinementGameTests.player(h, Vec3.atBottomCenterOf(h.absolutePos(start)),
                Spell.SONIC_BOOM, ChantMastery.EMPTY);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.SONIC_BLAST));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.SONIC_BLAST), true);
        var wall = start.south(8).above();
        h.setBlock(wall, Blocks.OAK_PLANKS);
        var target = h.spawn(EntityType.VILLAGER, start.south(11));
        target.setNoAi(true);
        var level = h.getLevel();
        var nearby = p.getBoundingBox().inflate(4);
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 160);
        var boom = level.getEntitiesOfClass(SonicBoomEntity.class, nearby, e -> e.getOwner() == p).getFirst();
        for (int i = 0; i < 6 && boom.stopped() < 0; ++i) level.tickNonPassenger(boom);
        h.assertTrue(boom.stopped() >= 0 && Math.abs(boom.distance() - 7.5) < .001
                && h.getBlockState(wall).is(Blocks.OAK_PLANKS) && target.getHealth() == 20,
                "Sonic Boom must stop at the intact plank and spare the villager");
        PlayerSpells.select(p, Optional.empty());
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 240);
        var blast = level.getEntitiesOfClass(SonicBlastEntity.class, nearby, e -> e.getOwner() == p).getFirst();
        for (int i = 0; i < 8; ++i) level.tickNonPassenger(blast);
        h.assertTrue(h.getBlockState(wall).isAir() && target.getHealth() == 5
                && target.getDeltaMovement().y > 1 && p.getData(PlayerMana.MANA) == 53,
                "Sonic Blast must breach the same plank, deal 15 damage once and launch the villager");
        boom.discard();
        blast.discard();
        PlayerChants.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sandstorm_edge")
    public static void sameWallKeepsSandstormAnchorAndDistinctCutLimits(GameTestHelper h) {
        var start = new BlockPos(13, 3, 2);
        var p = ConfinementGameTests.player(h, Vec3.atBottomCenterOf(h.absolutePos(start)),
                Spell.SANDSTORM, ChantMastery.EMPTY);
        PlayerMana.setCap(p, 120);
        PlayerMana.fill(p);
        for (var id : List.of(Spell.SONIC_BLAST, Spell.ICICLE_EDGE)) {
            SpellCommands.grant(p, SpellData.catalog().find(id));
            PlayerSpells.editBar(p, ResourceLocation.parse(id), true);
        }
        var wall = start.south(8).above();
        for (int z = 0; z < 5; ++z) h.setBlock(wall.south(z), Blocks.OAK_PLANKS);
        h.setBlock(wall.south(5), Blocks.STONE);
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 400);
        var storm = SandstormField.current(p).getFirst();
        h.assertTrue(storm.origin().closerThan(p.getEyePosition().add(0, 0, 7.5), .001)
                && h.getBlockState(wall).is(Blocks.OAK_PLANKS) && p.getData(PlayerMana.MANA) == 57,
                "Sandstorm must lock the visible face without breaking it");

        var level = h.getLevel();
        var nearby = p.getBoundingBox().inflate(4);
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.SONIC_BLAST)));
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 240);
        var blast = level.getEntitiesOfClass(SonicBlastEntity.class, nearby, e -> e.getOwner() == p).getFirst();
        for (int i = 0; i < 8; ++i) level.tickNonPassenger(blast);
        blast.discard();
        for (int z = 0; z < 5; ++z) {
            var state = h.getBlockState(wall.south(z));
            h.assertTrue(z < 3 ? state.isAir() : state.is(Blocks.OAK_PLANKS), "Wrong Sonic Blast depth at " + z);
        }
        // Rebuild only the three removed cells and switch during both other spells' recovery.
        for (int z = 0; z < 3; ++z) h.setBlock(wall.south(z), Blocks.OAK_PLANKS);
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.ICICLE_EDGE)));
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 160);
        var edge = level.getEntitiesOfClass(IcicleEdgeEntity.class, nearby, e -> e.getOwner() == p).getFirst();
        h.runAfterDelay(9, () -> {
            for (int z = 0; z < 5; ++z)
                h.assertTrue(h.getBlockState(wall.south(z)).isAir(), "Ice inherited wind layer limit at " + z);
            h.assertTrue(edge.distance() == 12.5 && edge.stopped() >= 0 && h.getBlockState(wall.south(5)).is(Blocks.STONE)
                    && SandstormField.current(p).equals(List.of(storm)) && p.getData(PlayerMana.MANA) == 13,
                    "Cutting the anchor moved the storm, bypassed stone or shared spell costs");
            PlayerChants.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void bothIceSpellsSharePracticeButNotRecovery(GameTestHelper h) {
        var pos = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 4, 3)));
        var p = ConfinementGameTests.player(h, pos, Spell.ICICLE_BREAK, ChantMastery.EMPTY);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.ICE_SMASH));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.ICE_SMASH), true);
        var nearby = p.getBoundingBox().inflate(4);
        // Only advance the chant. World time stays fixed, so the ten-tick recovery cannot have elapsed.
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 160);
        var volleys = h.getLevel().getEntitiesOfClass(IcicleBreakEntity.class, nearby, e -> e.getOwner() == p);
        h.assertTrue(volleys.size() == 1 && volleys.getFirst().volley().paths().size() == 7
                && p.getData(PlayerMana.MANA) == 88, "Expected one paid Icicle Break before V");
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.ICE_SMASH.equals(PlayerSpells.current(p).selected()), "V skipped Ice Smash");
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, 100);
        var shots = h.getLevel().getEntitiesOfClass(IceSmashEntity.class, nearby, e -> e.getOwner() == p);
        h.assertTrue(shots.size() == 1 && !volleys.getFirst().isRemoved() && p.getData(PlayerMana.MANA) == 84
                && PlayerSpells.current(p).mastery(Spell.School.WATER).full() == 2,
                "Ice Smash must launch during Icicle Break recovery and share water practice");
        PlayerSpells.select(p, Optional.empty());
        PlayerChants.start(p);
        h.assertTrue(Spell.ICICLE_BREAK.equals(PlayerSpells.current(p).selected()) && !PlayerChants.active(p),
                "V lost the first spell's recovery");
        shots.getFirst().discard();
        volleys.getFirst().discard();
        PlayerChants.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void fullSavedBarSurvivesAdditionsAndSync(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Collector"));
        var catalog = SpellData.catalog();
        var original = List.of(Spell.WATER, Spell.DEEP_MIST, Spell.BLIZZARD, Spell.STORM, Spell.LIGHTNING,
                Spell.BURNING_PLACE, Spell.EX_FLAME, Spell.EXODUS, Spell.LANCE, Spell.FORTRESS);
        var additions = ModItems.TEXTBOOKS.stream().map(item -> item.get().spellId())
                .filter(id -> !original.contains(id)).toList();
        h.assertTrue(original.size() == 10 && additions.size() > original.size(),
                "Exercise at least one replacement after the original bar has been exhausted");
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
        var expected = new java.util.ArrayList<>(original);
        for (var id : additions) {
            PlayerSpells.editBar(player, ResourceLocation.parse(expected.removeFirst()), false);
            PlayerSpells.editBar(player, ResourceLocation.parse(id), true);
            expected.add(id);
            h.assertTrue(PlayerSpells.current(player).bar().equals(expected), "Broken replacement for " + id);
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
        h.assertTrue(view.entries().stream().filter(SpellView.Entry::learned).count() == original.size() + additions.size()
                && view.bar().size() == 10 && view.bar().equals(expected),
                "The learned catalog and the ten-slot bar must have independent sizes");
        for (int i = 1; i <= 10; i++) {
            PlayerSpells.select(player, Optional.empty());
            h.assertTrue(view.bar().get(i % 10).equals(PlayerSpells.current(player).selected()),
                    "Wrong V selection after replacing slot " + i);
        }
        h.succeed();
    }
}
