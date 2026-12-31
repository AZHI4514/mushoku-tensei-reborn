package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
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
public class IceSmashGameTests {
    private static final BlockPos FEET = new BlockPos(7, 4, 3);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "IceSmashCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static void learn(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(SpellCommands.grant(p, SpellData.catalog().find(Spell.ICE_SMASH)), "IceSmash grant failed");
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static List<IceSmashEntity> shots(ServerPlayer p) {
        return p.level().getEntitiesOfClass(IceSmashEntity.class, p.getBoundingBox().inflate(26), b -> b.getOwner() == p);
    }

    private static IceSmashEntity launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(IceSmashEntity.launch(p), "Failed to spawn IceSmash");
        return shots(p).getFirst();
    }

    // The level advances tickCount and records old positions before the projectile ticks.
    private static void fly(GameTestHelper h, IceSmashEntity shot, int ticks) {
        for (int i = 0; i < ticks && !shot.isRemoved(); i++) h.getLevel().tickNonPassenger(shot);
    }

    @GameTest(template = "gametest_fortress")
    public static void iceSmashGrantCostCancelAndRepeat(GameTestHelper h) {
        var p = caster(h);
        learn(h, p);
        var progress = PlayerSpells.current(p);
        var entry = SpellView.of(SpellData.catalog(), progress).find(Spell.ICE_SMASH).orElseThrow();
        h.assertTrue(entry.learned() && entry.school() == Spell.School.WATER && entry.rank() == Spell.Rank.BEGINNER
                && entry.mana() == 4 && entry.chantTicks() == 100 && entry.recoveryTicks() == 0
                && progress.bar().equals(List.of(Spell.ICE_SMASH)) && Spell.ICE_SMASH.equals(progress.selected()),
                "Wrong entry or starter bar");
        PlayerMana.set(p, 3);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Started without enough mana");
        PlayerMana.set(p, 10);
        PlayerChants.start(p);
        advance(p, 99);
        PlayerChants.interrupt(p);
        h.assertTrue(shots(p).isEmpty() && p.getData(PlayerMana.MANA) == 10
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Cancellation charged or launched");
        for (int i = 1; i <= 2; ++i) {
            PlayerChants.start(p);
            advance(p, 99);
            h.assertTrue(PlayerChants.active(p) && shots(p).size() == i - 1, "Early ice release");
            advance(p, 1);
            h.assertTrue(shots(p).size() == i && p.getData(PlayerMana.MANA) == 10 - 4 * i
                    && PlayerSpells.current(p).practice(Spell.School.WATER) == i, "Wrong cost or repeated cast");
        }
        for (var shot : shots(p)) {
            h.assertTrue(shot.getBbWidth() == 1f && shot.getBbHeight() == 1f, "Wrong physical diameter");
            shot.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void iceSmashShortenedSilentAndCooldowns(GameTestHelper h) {
        for (int duration : new int[]{40, 5}) {
            var p = caster(h);
            p.setXRot(-90);
            learn(h, p);
            int cd = duration == 40 ? 4 : 10;
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                    new ChantMastery(THRESHOLD, THRESHOLD, duration == 40 ? 0 : THRESHOLD)));
            PlayerChants.start(p);
            advance(p, duration - 1);
            h.assertTrue(PlayerChants.active(p) && shots(p).isEmpty(), "Early release at " + duration);
            advance(p, 1);
            h.assertTrue(shots(p).size() == 1 && p.getData(PlayerMana.MANA) == 96, "Wrong release at " + duration);
            var trained = PlayerSpells.current(p).mastery(Spell.School.WATER);
            h.assertTrue(trained.full() == THRESHOLD && trained.shortened() == THRESHOLD + (duration == 40 ? 1 : 0)
                    && trained.silent() == (duration == 40 ? 0 : THRESHOLD + 1), "Wrong practice mode");
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Cooldown shorter than " + cd);
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Cooldown longer than " + cd);
                PlayerChants.interrupt(p, false);
                shots(p).forEach(IceSmashEntity::discard);
                if (cd == 10) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void iceSmashFirstTargetOnlyAndVisualLifetime(GameTestHelper h) {
        var p = caster(h);
        var front = h.spawn(EntityType.VILLAGER, FEET.south(4));
        var side = h.spawn(EntityType.VILLAGER, FEET.south(4).east());
        var rear = h.spawn(EntityType.VILLAGER, FEET.south(5));
        for (var target : List.of(front, side, rear)) {
            target.setNoAi(true);
            target.setNoGravity(true);
        }
        var shot = launch(h, p);
        fly(h, shot, 4);
        var where = shot.position();
        h.assertTrue(shot.impactTime() == h.getLevel().getGameTime() && shot.normal().z < -.99
                && Math.abs(shot.getZ() - front.getBoundingBox().minZ) < .001, "Missed front surface");
        h.assertTrue(front.getHealth() == front.getMaxHealth() - 6, "Expected one ice hit for 6 damage");
        h.assertTrue(!WaterFilm.frozen(front) && front.getTicksFrozen() == 0 && !front.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                "Visual ice added control");
        front.invulnerableTime = 0;
        h.runAfterDelay(39, () -> {
            h.assertTrue(!shot.isRemoved() && shot.position().equals(where), "Bloom moved or expired before tick 40");
            h.assertTrue(front.getHealth() == front.getMaxHealth() - 6 && front.getTicksFrozen() == 0
                    && !front.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Bloom hit or froze its victim again");
            for (var other : List.of(rear, side, p))
                h.assertTrue(other.getHealth() == other.getMaxHealth(), "Unexpected splash damage " + other);
        });
        h.runAfterDelay(41, () -> {
            h.assertTrue(shot.isRemoved(), "Bloom was still present after tick 40");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void iceSmashRimStopsAtPaneAndDoesNotFreezeWater(GameTestHelper h) {
        var p = caster(h);
        var target = h.spawn(EntityType.VILLAGER, FEET.south(6));
        var pane = FEET.south(4).above();
        h.setBlock(pane, Blocks.GLASS_PANE);
        var water = pane.north(2);
        h.setBlock(water, Blocks.WATER);
        p.setPos(p.position().add(.46, 0, 0));
        var shot = launch(h, p);
        fly(h, shot, 6);
        h.assertTrue(shot.impactTime() >= 0 && Math.abs(shot.getZ() - (h.absolutePos(pane).getZ() + .4375)) < .001,
                "Ice rim missed thin pane or stopped in water");
        h.assertTrue(h.getBlockState(pane).is(Blocks.GLASS_PANE) && h.getBlockState(water).is(Blocks.WATER)
                && target.getHealth() == target.getMaxHealth(), "Ice changed terrain or pierced cover");
        shot.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void iceSmashSeparatesFromRearWallButStillHitsForwardCover(GameTestHelper h) {
        var p = caster(h);
        var rear = FEET.north().above();
        var front = FEET.south(4).above();
        h.setBlock(rear, Blocks.STONE);
        h.setBlock(front, Blocks.GLASS);
        var centre = p.position();
        for (double offset : new double[]{0, -.18}) {
            p.setPos(centre.add(0, 0, offset));
            var shot = launch(h, p);
            h.assertTrue(shot.impactTime() < 0 && Math.abs(shot.getZ() - p.getZ() - 1) < .001,
                    "Ice shattered against the rear wall while flying away");
            fly(h, shot, 4);
            h.assertTrue(shot.impactTime() >= 0 && shot.normal().z < -.99
                    && Math.abs(shot.getZ() - h.absolutePos(front).getZ()) < .001,
                    "Ignoring rear contact let ice cross the front wall");
            shot.discard();
            p.setYRot(180);
            var reverse = launch(h, p);
            h.assertTrue(reverse.impactTime() >= 0 && reverse.normal().z > .99,
                    "The same rear wall must block when facing it");
            reverse.discard();
            p.setYRot(0);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void iceSmashChecksTheVeryFirstStep(GameTestHelper h) {
        var p = caster(h);
        var face = FEET.south().above();
        h.setBlock(face, Blocks.STONE);
        var shot = launch(h, p);
        h.assertTrue(shot.impactTime() >= 0 && Math.abs(shot.getZ() - h.absolutePos(face).getZ()) < .001
                && shot.normal().z < -.99, "Ice skipped wall between eye and palm");
        shot.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true)
    public static void iceSmashStopsExactlyAtTwentyFour(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        var target = h.spawn(EntityType.VILLAGER, FEET.above());
        target.setNoAi(true);
        target.setNoGravity(true);
        for (double distance : new double[]{24.001, 24}) {
            target.setPos(p.getEyePosition().add(0, distance, 0));
            var shot = launch(h, p);
            fly(h, shot, 22);
            h.assertTrue(!shot.isRemoved() && shot.impactTime() < 0
                    && Math.abs(shot.getBoundingBox().getCenter().y - p.getEyeY() - 23) < .001,
                    "Wrong speed or early stop");
            fly(h, shot, 1);
            if (distance > 24) {
                h.assertTrue(shot.isRemoved() && shot.impactTime() < 0 && target.getHealth() == target.getMaxHealth()
                        && Math.abs(shot.getBoundingBox().maxY - p.getEyeY() - 24) < .0001,
                        "Overran 24 blocks or bloomed on miss");
            } else {
                h.assertTrue(shot.impactTime() >= 0 && target.getHealth() == target.getMaxHealth() - 6,
                        "Ice missed target at exactly 24 blocks");
                shot.discard();
            }
        }
        h.succeed();
    }
}
