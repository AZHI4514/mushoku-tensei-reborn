package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.azhi.mushoku.magic.core.earth.StoneCannon;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class StoneCannonGameTests {
    private static final BlockPos FEET = new BlockPos(8, 5, 3);

    private static ServerPlayer caster(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "StoneCaster"));
        SpellTestContent.prepareCaster(player);
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        player.setYRot(0);
        player.setXRot(0);
        return player;
    }

    private static LivingEntity target(GameTestHelper h, Vec3 feet) {
        var mob = EntityType.VILLAGER.create(h.getLevel());
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPos(feet);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        h.assertTrue(h.getLevel().addFreshEntity(mob), "Missing target");
        return mob;
    }

    private static List<StoneCannonEntity> shots(ServerPlayer p) {
        return p.level().getEntitiesOfClass(StoneCannonEntity.class, p.getBoundingBox().inflate(55), s -> s.getOwner() == p);
    }

    private static StoneCannonEntity launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(StoneCannonEntity.launch(p), "Cannon failed to launch");
        var shots = shots(p);
        h.assertTrue(shots.size() == 1, "Expected one tracked shot");
        return shots.getFirst();
    }

    private static void fly(GameTestHelper h, StoneCannonEntity shot, int steps) {
        for (int i = 0; i < steps && !shot.isRemoved(); ++i) h.getLevel().tickNonPassenger(shot);
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void stoneCannonModesAndCosts(GameTestHelper h) {
        for (int time : new int[]{160, 60, 6}) {
            var p = caster(h);
            p.setXRot(-90);
            var spell = SpellData.catalog().find(Spell.STONE_CANNON);
            h.assertTrue(SpellCommands.grant(p, spell), "Grant failed");
            var progress = PlayerSpells.current(p);
            var entry = SpellView.of(SpellData.catalog(), progress).find(Spell.STONE_CANNON).orElseThrow();
            h.assertTrue(entry.learned() && entry.rank() == Spell.Rank.INTERMEDIATE && entry.school() == Spell.School.EARTH
                    && entry.mana() == 12 && entry.chantTicks() == 160 && entry.recoveryTicks() == 10
                    && progress.bar().equals(List.of(Spell.STONE_CANNON)) && Spell.STONE_CANNON.equals(progress.selected()),
                    "Wrong Stone Cannon entry or starter bar");
            var mastery = time == 160 ? ChantMastery.EMPTY
                    : new ChantMastery(THRESHOLD, THRESHOLD, time == 60 ? 0 : THRESHOLD);
            p.setData(PlayerSpells.KNOWN, progress.withMastery(Spell.School.EARTH, mastery));
            PlayerMana.set(p, 11);
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Cast for less than 12 mana");
            PlayerMana.fill(p);
            PlayerChants.start(p);
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            PlayerChants.interrupt(p);
            h.assertTrue(p.getData(PlayerMana.MANA) == 100 && shots(p).isEmpty()
                    && PlayerSpells.current(p).mastery(Spell.School.EARTH).equals(mastery), "Charged a cancellation");
            PlayerChants.start(p);
            for (int i = 1; i < time; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(PlayerChants.active(p) && shots(p).isEmpty(), "Early cast " + time);
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            var trained = PlayerSpells.current(p).mastery(Spell.School.EARTH);
            h.assertTrue(shots(p).size() == 1 && p.getData(PlayerMana.MANA) == 88
                    && trained.total() == mastery.total() + 1
                    && trained.full() == mastery.full() + (time == 160 ? 1 : 0)
                    && trained.shortened() == mastery.shortened() + (time == 60 ? 1 : 0),
                    "Expected one shot and one practice at " + time);
            shots(p).getFirst().discard();
            int cooldown = time == 6 ? 20 : 10;
            h.runAfterDelay(cooldown - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Short cooldown " + time);
            });
            h.runAfterDelay(cooldown, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Long cooldown " + time);
                PlayerChants.interrupt(p, false);
            });
        }
        h.runAfterDelay(21, h::succeed);
    }

    @GameTest(template = "gametest_exodus")
    public static void stoneCannonPiercesOnceAcrossSteps(GameTestHelper h) {
        var p = caster(h);
        var near = target(h, p.position().add(0, 0, 1.3));
        var middle = target(h, p.position().add(0, 0, 2.5));
        var across = target(h, p.position().add(0, 0, 4));
        var far = target(h, p.position().add(0, 0, 6));
        var stone = launch(h, p);
        h.assertTrue(near.getHealth() == 86 && middle.getHealth() == 86 && across.getHealth() == 86
                && far.getHealth() == 100, "Sweep must damage all three contacts in the first four blocks");
        h.assertTrue(stone.getBbWidth() == .5f && stone.getBbHeight() == .5f
                && Math.abs(stone.getZ() - p.getZ() - 4) < 1e-6, "Wrong speed or diameter");
        p.setYRot(155);
        across.invulnerableTime = 0;
        fly(h, stone, 1);
        h.assertTrue(across.getHealth() == 86, "Repeated hit across a tick boundary: " + across.getHealth());
        h.assertTrue(far.getHealth() == 86 && p.getHealth() == 20, "Turned after release or hit caster");
        stone.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void stoneCannonNewWallCutsSameSweep(GameTestHelper h) {
        var p = caster(h);
        var before = target(h, p.position().add(1.5, 0, 5));
        var after = target(h, p.position().add(0, 0, 7.6));
        var stone = launch(h, p);
        before.setPos(p.position().add(0, 0, 5));
        var wall = FEET.above().south(7);
        h.setBlock(wall, Blocks.GLASS_PANE);
        fly(h, stone, 1);
        h.assertTrue(before.getHealth() == 86, "Missed target entering lane");
        h.assertTrue(after.getHealth() == 100, "Pierced new glass pane in same sweep");
        h.assertTrue(stone.impactTime() >= 0 && stone.normal().z < -.99
                && Math.abs(stone.contact().z - h.absolutePos(wall).getZ() - .4375) < 1e-5,
                "Thin face not captured: " + stone.contact());
        h.assertTrue(h.getBlockState(wall).is(Blocks.GLASS_PANE), "Changed terrain");
        h.runAfterDelay(StoneCannon.DUST_TICKS + 1, () -> {
            h.assertTrue(stone.isRemoved() && after.getHealth() == 100 && h.getBlockState(wall).is(Blocks.GLASS_PANE),
                    "Dust damaged target, terrain or failed to retire");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void stoneCannonPassesOnlyWhenDiameterFits(GameTestHelper h) {
        var p = caster(h);
        var gap = FEET.above().south(3);
        for (var pos : List.of(gap.east(), gap.west(), gap.above(), gap.below())) h.setBlock(pos, Blocks.STONE);
        var victim = target(h, p.position().add(0, 0, 3.8));
        var open = launch(h, p);
        h.assertTrue(open.impactTime() < 0 && victim.getHealth() == 86, "Failed to pass a 1x1 opening");
        open.discard();
        victim.invulnerableTime = 0;
        p.setPos(p.position().add(.27, 0, 0));
        var blocked = launch(h, p);
        h.assertTrue(blocked.impactTime() >= 0 && victim.getHealth() == 86, "Ignored radius along edge of aperture");
        blocked.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void stoneCannonRangeStopsAtFrontSurface(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        var end = target(h, p.getEyePosition().add(0, 48, 0));
        var past = target(h, p.getEyePosition().add(0, 48.001, 0));
        var stone = launch(h, p);
        fly(h, stone, 10);
        h.assertTrue(!stone.isRemoved() && end.getHealth() == 100
                && Math.abs(stone.getBoundingBox().getCenter().y - p.getEyeY() - 44) < 1e-5, "Step 11 must reach 44");
        fly(h, stone, 1);
        h.assertTrue(stone.isRemoved() && end.getHealth() == 86 && past.getHealth() == 100,
                "Range endpoint 48 and 48.001: " + end.getHealth() + " / " + past.getHealth());
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void stoneCannonCrossesBothWallsAndRetainsOrigin(GameTestHelper h) {
        var p = caster(h);
        var seal = ConfinementGameTests.seal(h, p.position().add(0, 0, 10), UUID.randomUUID());
        var level = h.getLevel();
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        try {
            var inside = target(h, p.position().add(0, 0, 10));
            var outside = target(h, p.position().add(0, 0, 16));
            var stone = launch(h, p);
            p.setPos(p.position().add(2, 0, 10));
            h.assertTrue(seal.equals(ConfinementData.inside(p)), "Caster did not enter");
            fly(h, stone, 2);
            h.assertTrue(inside.getHealth() == 86 && outside.getHealth() == 100, "Did not cross near wall on step three");
            stone.writeSpawnData(buf);
            var tracked = new StoneCannonEntity(ModEntities.STONE_CANNON.get(), level);
            tracked.readSpawnData(buf);
            h.assertTrue(tracked.crosses(seal) && tracked.origin().equals(stone.origin())
                    && tracked.direction().equals(stone.direction()) && tracked.released() == stone.released()
                    && buf.readableBytes() == 0, "Late observer lost launch axis or origin");
            fly(h, stone, 1);
            h.assertTrue(outside.getHealth() == 86 && seal.equals(ConfinementData.inside(p)),
                    "Far wall blocked the attack or seal broke");
            stone.discard();
        } finally {
            buf.release();
            ConfinementGameTests.remove(h, seal);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void stoneCannonChecksThePalmAndRisingEarth(GameTestHelper h) {
        var p = caster(h);
        var face = FEET.south().above();
        h.setBlock(face, Blocks.STONE);
        var behind = target(h, p.position().add(0, 0, 2));
        var immediate = launch(h, p);
        h.assertTrue(immediate.impactTime() >= 0 && Math.abs(immediate.contact().z - p.getZ() - .5) < 1e-6
                && behind.getHealth() == 100 && h.getBlockState(face).is(Blocks.STONE), "Skipped face beside palm");
        immediate.discard();
        h.setBlock(face, Blocks.AIR);
        behind.setPos(p.position().add(0, 0, 8));
        var shot = launch(h, p);
        var base = FEET.south(6);
        var rise = new EarthRise(h.getLevel().dimension().location(), UUID.randomUUID(), h.absolutePos(base),
                Direction.SOUTH, EarthRise.Form.LANCE, 0, LancePlan.COLUMNS, 0, LancePlan.TICKS, ChantPackets.Phase.CHANTING);
        var shield = new EarthCollision(h.getLevel(), rise);
        try {
            shield.update(LancePlan.TICKS - 1);
            fly(h, shot, 2);
            h.assertTrue(h.getBlockState(base.above()).isAir() && shot.impactTime() >= 0
                    && Math.abs(shot.contact().z - h.absolutePos(base.north()).getZ()) < .001
                    && behind.getHealth() == 100, "Cannon crossed temporary earth rising during flight");
        } finally {
            shield.close();
            shot.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void stoneCannonSkipsAlliesAndStands(GameTestHelper h) {
        var p = caster(h);
        var ally = target(h, p.position().add(0, 0, 1.5));
        var stand = h.spawn(EntityType.ARMOR_STAND, FEET.south(3));
        var enemy = target(h, p.position().add(0, 0, 5));
        var board = h.getLevel().getScoreboard();
        var team = board.addPlayerTeam("cannon" + p.getId());
        try {
            board.addPlayerToTeam(p.getScoreboardName(), team);
            board.addPlayerToTeam(ally.getScoreboardName(), team);
            h.assertTrue(p.isAlliedTo(ally) && !p.isAlliedTo(enemy), "Expected ally and enemy");
            var shot = launch(h, p);
            fly(h, shot, 1);
            h.assertTrue(ally.getHealth() == 100 && stand.isAlive() && stand.getHealth() == stand.getMaxHealth()
                    && enemy.getHealth() == 86, "Protected entities must remain unharmed without stopping flight");
            shot.discard();
        } finally {
            board.removePlayerTeam(team);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void stoneCannonDiagonalFlightMissesOffAxisAndExpires(GameTestHelper h) {
        var p = caster(h);
        p.setYRot(-45);
        p.setXRot(-82);
        var dir = p.getLookAngle().normalize();
        var aim = p.getEyePosition().add(dir.scale(14));
        var hit = target(h, aim);
        var miss = target(h, aim.add(1.2, 0, -1.2));
        var stone = launch(h, p);
        p.setXRot(0);
        p.setYRot(0);
        fly(h, stone, 3);
        var expected = p.getEyePosition().add(dir.scale(16));
        h.assertTrue(stone.getBoundingBox().getCenter().closerThan(expected, 1e-5)
                && hit.getHealth() == 86 && miss.getHealth() == 100, "Pitch, speed or off-axis contact changed");
        fly(h, stone, 8);
        h.assertTrue(stone.isRemoved() && stone.impactTime() < 0, "Empty sky caused a false impact");
        h.succeed();
    }
}
