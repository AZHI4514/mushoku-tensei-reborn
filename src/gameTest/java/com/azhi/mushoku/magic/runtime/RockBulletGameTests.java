package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class RockBulletGameTests {
    private static final BlockPos FEET = new BlockPos(7, 4, 3);

    private static ServerPlayer caster(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "RockCaster"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        player.setYRot(0);
        player.setXRot(0);
        return player;
    }

    private static List<RockBulletEntity> stones(ServerPlayer player) {
        return player.level().getEntitiesOfClass(RockBulletEntity.class, player.getBoundingBox().inflate(26),
                stone -> stone.getOwner() == player);
    }

    private static RockBulletEntity launch(GameTestHelper h, ServerPlayer player) {
        h.assertTrue(SpellEffects.cast(SpellData.catalog().find(Spell.ROCK_BULLET), player), "Rock Bullet launch failed");
        var shots = stones(player);
        h.assertTrue(shots.size() == 1, "Expected a single stone");
        return shots.getFirst();
    }

    private static void advance(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    @GameTest(template = "gametest_fortress")
    public static void rockBulletFirstGrantCancelAndOneCast(GameTestHelper h) {
        var player = caster(h);
        var spell = SpellData.catalog().find(Spell.ROCK_BULLET);
        h.assertTrue(SpellCommands.grant(player, spell) && spell.rank() == Spell.Rank.BEGINNER
                && spell.school() == Spell.School.EARTH && spell.mana() == 4 && spell.recoveryTicks() == 0
                && PlayerSpells.current(player).bar().equals(List.of(Spell.ROCK_BULLET))
                && Spell.ROCK_BULLET.equals(PlayerSpells.current(player).selected()), "Wrong beginner grant or hotbar");
        PlayerMana.set(player, 3);
        PlayerChants.start(player);
        h.assertTrue(!PlayerChants.active(player), "Cast with only three mana");
        PlayerMana.set(player, 10);
        PlayerChants.start(player);
        advance(player, 99);
        h.assertTrue(PlayerChants.active(player) && stones(player).isEmpty(), "Early release before tick 100");
        PlayerChants.interrupt(player);
        h.assertTrue(player.getData(PlayerMana.MANA) == 10 && stones(player).isEmpty()
                && PlayerSpells.current(player).practice(Spell.School.EARTH) == 0, "Cancelled cast charged or fired");
        PlayerChants.start(player);
        advance(player, 100);
        h.assertTrue(stones(player).size() == 1 && player.getData(PlayerMana.MANA) == 6
                && PlayerSpells.current(player).mastery(Spell.School.EARTH).full() == 1, "Full release did not settle once");
        advance(player, 101);
        h.assertTrue(stones(player).size() == 1 && player.getData(PlayerMana.MANA) == 6, "Repeated without a new press");
        stones(player).getFirst().discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void rockBulletSharesEarthMasteryAndCooldowns(GameTestHelper h) {
        for (int duration : new int[]{40, 5}) {
            var p = caster(h);
            p.setXRot(-90);
            int cd = duration == 40 ? 4 : 10;
            var mastery = new ChantMastery(THRESHOLD, THRESHOLD, duration == 40 ? 0 : THRESHOLD);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH, mastery));
            SpellCommands.grant(p, SpellData.catalog().find(Spell.ROCK_BULLET));
            PlayerChants.start(p);
            advance(p, duration - 1);
            h.assertTrue(PlayerChants.active(p) && stones(p).isEmpty(), "Early release at " + duration);
            advance(p, 1);
            var trained = PlayerSpells.current(p).mastery(Spell.School.EARTH);
            h.assertTrue(stones(p).size() == 1 && p.getData(PlayerMana.MANA) == 6
                    && trained.equals(mastery.recordCast(mastery.automatic())), "Wrong practice or cost at " + duration);
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Recovery shorter than " + cd);
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Recovery longer than " + cd);
                PlayerChants.interrupt(p, false);
                stones(p).forEach(RockBulletEntity::discard);
                if (cd == 10) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void rockBulletNearestTargetAndHarmlessDebris(GameTestHelper h) {
        var p = caster(h);
        var rear = h.spawn(EntityType.VILLAGER, FEET.south(5));
        var front = h.spawn(EntityType.VILLAGER, FEET.south(4));
        var side = h.spawn(EntityType.VILLAGER, FEET.south(4).east());
        for (var target : List.of(front, rear, side)) {
            target.setNoAi(true);
            target.setNoGravity(true);
        }
        var stone = launch(h, p);
        h.assertTrue(stone.getBbWidth() == .125f && stone.getBbHeight() == .125f
                && stone.impact() == null && Math.abs(stone.getZ() - p.getZ() - 3) < .0001, "Wrong diameter or speed");
        p.setYRot(90);
        h.getLevel().tickNonPassenger(stone);
        var hit = stone.impact();
        h.assertTrue(hit != null && hit.normal().z < -.99 && Math.abs(hit.point().z - front.getBoundingBox().minZ) < .001
                && front.getHealth() == 14 && rear.getHealth() == 20, "Missed nearest target after caster turned");
        front.invulnerableTime = 0;
        h.runAfterDelay(8, () -> h.assertTrue(!stone.isRemoved() && front.getHealth() == 14 && rear.getHealth() == 20
                && side.getHealth() == 20 && p.getHealth() == p.getMaxHealth() && !front.isOnFire(),
                "Stone fragments caused more damage or disappeared early"));
        h.runAfterDelay(10, () -> {
            h.assertTrue(stone.isRemoved(), "Impact outlived its effect");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void rockBulletFirstStepStopsAtThinGlass(GameTestHelper h) {
        var p = caster(h);
        var pane = FEET.south().above();
        h.setBlock(pane, Blocks.GLASS_PANE);
        var target = h.spawn(EntityType.VILLAGER, FEET.south(2));
        var stone = launch(h, p);
        h.assertTrue(stone.impact() != null && Math.abs(stone.getZ() - h.absolutePos(pane).getZ() - .4375) < .001
                && target.getHealth() == 20 && h.getBlockState(pane).is(Blocks.GLASS_PANE),
                "Rock Bullet skipped the first thin pane or damaged the target behind it");
        stone.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void rockBulletChecksNewCoverAndFitsBesidePane(GameTestHelper h) {
        var p = caster(h);
        var pane = FEET.south().above();
        var cover = FEET.south(4).above();
        h.setBlock(pane, Blocks.GLASS_PANE);
        h.setBlock(pane.south(), Blocks.WATER);
        p.setPos(p.position().add(.14, 0, 0));
        var target = h.spawn(EntityType.VILLAGER, FEET.south(5));
        var stone = launch(h, p);
        h.assertTrue(stone.impact() == null, "Blocked in water or outside the pane collision shape");
        h.setBlock(cover, Blocks.STONE);
        h.getLevel().tickNonPassenger(stone);
        h.assertTrue(stone.impact() != null && Math.abs(stone.getZ() - h.absolutePos(cover).getZ()) < .001
                && h.getBlockState(cover).is(Blocks.STONE) && target.getHealth() == 20, "Ignored new solid cover");
        stone.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void rockBulletFrontEdgeStopsAtTwentyFour(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        var target = h.spawn(EntityType.VILLAGER, FEET.above());
        target.setNoGravity(true);
        target.setNoAi(true);
        for (double distance : new double[]{24.001, 24}) {
            target.setPos(p.getEyePosition().add(0, distance, 0));
            var stone = launch(h, p);
            for (int i = 1; i < 7; i++) h.getLevel().tickNonPassenger(stone);
            h.assertTrue(!stone.isRemoved() && stone.impact() == null
                    && Math.abs(stone.getBoundingBox().getCenter().y - p.getEyeY() - 21) < .0001, "Wrong seventh step");
            h.getLevel().tickNonPassenger(stone);
            if (distance > 24) {
                h.assertTrue(stone.isRemoved() && stone.impact() == null && target.getHealth() == 20
                        && Math.abs(stone.getBoundingBox().maxY - p.getEyeY() - 24) < .0001,
                        "Rock Bullet exceeded 24 blocks or shattered on miss");
            } else {
                h.assertTrue(stone.impact() != null && target.getHealth() == 14, "Missed exact 24-block contact");
                stone.discard();
            }
        }
        h.succeed();
    }
}
