package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.azhi.mushoku.magic.core.earth.PillarPlan;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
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
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class EarthPillarGameTests {
    private static final BlockPos TARGET = new BlockPos(8, 6, 8);
    private static final ResourceLocation ID = ResourceLocation.parse(Spell.PILLAR);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "PillarCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(TARGET.north(6))));
        p.setYRot(0);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight() - .5, 6)));
        h.setBlock(TARGET.below(), Blocks.STONE);
        return p;
    }

    private static LivingEntity pig(GameTestHelper h, BlockPos pos) {
        var mob = h.spawn(EntityType.PIG, pos);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        return mob;
    }

    private static List<EarthPillarEntity> rocks(ServerPlayer p) {
        return p.level().getEntitiesOfClass(EarthPillarEntity.class,
                p.getBoundingBox().inflate(60), b -> b.getOwner() == p);
    }

    private static EarthPillarEntity launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(EarthPillarEntity.launch(p), "Missing Earth Pillar");
        return rocks(p).getFirst();
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; ++i) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static void land(GameTestHelper h, EarthPillarEntity rock) {
        for (int i = 0; i <= PillarPlan.LAST_FALL && rock.impactAge() < 0 && !rock.isRemoved(); ++i) rock.tick();
        h.assertTrue(rock.impactAge() > PillarPlan.GATHER, "Missing solid impact");
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarGrantCancelAndShortenedWindow(GameTestHelper h) {
        var p = caster(h);
        pig(h, TARGET);
        var catalog = SpellData.catalog();
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH, new ChantMastery(THRESHOLD, 0, 0)));
        SpellCommands.grant(p, catalog.find(Spell.LANCE));
        SpellCommands.grant(p, catalog.find(Spell.PILLAR));
        PlayerSpells.editBar(p, ID, true);
        PlayerSpells.select(p, Optional.empty());
        var view = SpellView.of(catalog, PlayerSpells.current(p));
        var entry = view.find(Spell.PILLAR).orElseThrow();
        h.assertTrue(view.selected().orElseThrow().equals(Spell.PILLAR) && entry.learned()
                && entry.school() == Spell.School.EARTH && entry.rank() == Spell.Rank.INTERMEDIATE
                && entry.mana() == 12 && entry.chantTicks() == 160 && entry.recoveryTicks() == 10, "Wrong K entry");
        chant(p, 59);
        PlayerChants.interrupt(p);
        h.assertTrue(rocks(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == THRESHOLD, "Cancelled cast settled");
        chant(p, 60);
        PlayerChants.interrupt(p);
        h.assertTrue(rocks(p).size() == 1 && p.getData(PlayerMana.MANA) == 88
                && PlayerSpells.current(p).mastery(Spell.School.EARTH).shortened() == 1, "Missed shortened window");
        h.runAfterDelay(9, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Ended recovery before 10 ticks");
        });
        h.runAfterDelay(10, () -> {
            chant(p, 160);
            h.assertTrue(rocks(p).size() == 2 && p.getData(PlayerMana.MANA) == 76,
                    "Recast replaced the first rock or failed to pay");
            rocks(p).forEach(EarthPillarEntity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarNoTargetBlockedSpawnAndMana(GameTestHelper h) {
        var p = caster(h);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.PILLAR));
        p.setXRot(-90);
        chant(p, 160);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && rocks(p).isEmpty(), "Paid for empty sky");
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 6)));
        h.setBlock(TARGET.above(11), Blocks.GLASS);
        chant(p, 160);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && rocks(p).isEmpty(), "Formed inside glass");
        h.setBlock(TARGET.above(11), Blocks.AIR);
        PlayerMana.set(p, 11);
        chant(p, 160);
        h.assertTrue(p.getData(PlayerMana.MANA) == 11 && rocks(p).isEmpty()
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0, "Insufficient mana or invalid aim settled");
        PlayerMana.fill(p);
        chant(p, 159);
        h.assertTrue(PlayerChants.active(p) && rocks(p).isEmpty(), "Full chant finished early");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        var rock = rocks(p).getFirst();
        h.assertTrue(rock.getBbWidth() == 4 && rock.getBbHeight() == 4 && p.getData(PlayerMana.MANA) == 88
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 1, "Full chant did not settle once");
        land(h, rock);
        h.assertTrue(Math.abs(rock.stopY() - h.absolutePos(TARGET).getY()) < .001, "Failed to land on aimed surface");
        rock.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarVerticalSingleHitAndCleanup(GameTestHelper h) {
        var p = caster(h);
        var direct = pig(h, TARGET);
        var edge = pig(h, TARGET.east(2));
        var corner = pig(h, TARGET.east(2).north(2));
        var rock = launch(h, p);
        var start = rock.position();
        h.assertTrue(Math.abs(start.x - direct.getX()) < .001 && Math.abs(start.z - direct.getZ()) < .001,
                "Not directly overhead");
        for (int i = 0; i < PillarPlan.GATHER; ++i) rock.tick();
        h.assertTrue(rock.position().equals(start) && direct.getHealth() == 100, "No dodge window");
        for (int i = 0; i < 20 && rock.impactAge() < 0; ++i) {
            direct.invulnerableTime = edge.invulnerableTime = 0;
            rock.tick();
            h.assertTrue(start.x == rock.getX() && start.z == rock.getZ(), "Fell diagonally");
        }
        h.assertTrue(rock.impactAge() > 0 && direct.getHealth() == 89 && edge.getHealth() == 89
                && corner.getHealth() == 100, "Expected single sphere hits, got " + direct.getHealth() + "/"
                + edge.getHealth() + "/" + corner.getHealth());
        for (int i = 0; i < PillarPlan.DEBRIS; ++i) rock.tick();
        h.assertTrue(rock.isRemoved() && direct.getHealth() == 89 && h.getBlockState(TARGET.below()).is(Blocks.STONE)
                && h.getBlockState(TARGET).isAir(), "Impact repeated, persisted or changed terrain");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarLocksNearestAndCanBeDodged(GameTestHelper h) {
        var p = caster(h);
        var far = pig(h, TARGET);
        var near = pig(h, TARGET.north(2));
        h.setBlock(TARGET.north(2).below(), Blocks.STONE);
        var rock = launch(h, p);
        h.assertTrue(Math.abs(rock.getZ() - near.getZ()) < .001, "Ignored nearer target");
        p.setYRot(180);
        near.setPos(near.position().add(4, 0, 0));
        far.setPos(far.position().add(0, 0, 1));
        land(h, rock);
        h.assertTrue(near.getHealth() == 100 && far.getHealth() == 100 && Math.abs(rock.getX() - p.getX()) < .01,
                "Homing or remote damage after dodge");
        rock.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarFallsThroughSealOntoPrisonerButNotThroughRoof(GameTestHelper h) {
        var p = caster(h);
        var target = pig(h, TARGET);
        var seal = ConfinementGameTests.seal(h, target.position(), UUID.randomUUID());
        try {
            var rock = launch(h, p);
            land(h, rock);
            h.assertTrue(Math.abs(rock.stopY() - target.getY()) < .001 && target.getHealth() == 89,
                    "Pillar missed sealed floor or prisoner, height " + (rock.stopY() - target.getY())
                            + ", health " + target.getHealth());
            rock.discard();
            target.invulnerableTime = 0;
            h.setBlock(TARGET.above(2), Blocks.STONE);
            var covered = launch(h, p);
            land(h, covered);
            h.assertTrue(Math.abs(covered.stopY() - target.getY() - 3) < .001 && target.getHealth() == 89,
                    "Pillar ignored the real roof inside the seal");
            h.assertTrue(seal.equals(ConfinementData.inside(target)), "Pillar broke confinement");
            covered.discard();
        } finally {
            ConfinementGameTests.remove(h, seal);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarThinRoofWinsSameStep(GameTestHelper h) {
        var p = caster(h);
        var target = pig(h, TARGET);
        var rock = launch(h, p);
        // The final sweep crosses both the trapdoor and the pig's back in the same tick.
        h.setBlock(TARGET.above(), Blocks.OAK_TRAPDOOR);
        land(h, rock);
        h.assertTrue(target.getHealth() == 100, "Earth Pillar damaged a pig through a thin roof");
        h.assertTrue(Math.abs(rock.stopY() - h.absolutePos(TARGET).getY() - 1.1875) < .001
                && h.getBlockState(TARGET.above()).is(Blocks.OAK_TRAPDOOR), "Skipped or destroyed trapdoor");
        rock.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarStoppedByTemporaryLance(GameTestHelper h) {
        var p = caster(h);
        var pig = pig(h, TARGET);
        var rock = launch(h, p);
        var base = h.absolutePos(TARGET.above(2));
        var rise = new EarthRise(h.getLevel().dimension().location(), UUID.randomUUID(),
                base, Direction.SOUTH, EarthRise.Form.LANCE, 0, LancePlan.COLUMNS, 0, 20, ChantPackets.Phase.CHANTING);
        var shield = new EarthCollision(h.getLevel(), rise);
        try {
            shield.update(20);
            land(h, rock);
            h.assertTrue(Math.abs(rock.stopY() - base.getY() - 4) < .001 && pig.getHealth() == 100,
                    "Passed through rising Earth Lance");
        } finally {
            shield.close();
            rock.discard();
        }
        h.succeed();
    }

    // Aim vertically so the complete 48-block ray stays in the template's ticking chunks.
    @GameTest(template = "gametest_exodus_sky")
    public static void pillarIncludesCreatureAtRangeLimit(GameTestHelper h) {
        var p = caster(h);
        var target = pig(h, TARGET.above(50));
        p.setXRot(-90);
        var start = target.position().subtract(0, 48.0 + p.getEyeHeight(), 0);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.PILLAR));
        p.setPos(start.subtract(0, .001, 0));
        chant(p, 160);
        h.assertTrue(rocks(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0, "Paid for creature beyond 48 blocks");
        p.setPos(start);
        h.assertTrue(target.getY() - p.getEyeY() == 48, "Creature fixture must touch the endpoint");
        chant(p, 160);
        h.assertTrue(rocks(p).size() == 1, "Earth Pillar missed creature touching the 48-block endpoint");
        var rock = rocks(p).getFirst();
        h.assertTrue(Math.abs(rock.originY() - target.getY() - PillarPlan.HEIGHT) < .001
                && p.getData(PlayerMana.MANA) == 88 && PlayerSpells.current(p).practice(Spell.School.EARTH) == 1,
                "Endpoint cast did not lock and settle once");
        rock.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarIncludesSurfaceAtRangeLimit(GameTestHelper h) {
        var p = caster(h);
        var surface = TARGET.above(50);
        h.setBlock(surface, Blocks.GLASS);
        p.setXRot(-90);
        var start = Vec3.atBottomCenterOf(h.absolutePos(surface)).subtract(0, 48.0 + p.getEyeHeight(), 0);
        p.setPos(start.subtract(0, .001, 0));
        h.assertTrue(!EarthPillarEntity.launch(p), "Acquired surface beyond 48 blocks");
        p.setPos(start);
        h.assertTrue(h.absolutePos(surface).getY() - p.getEyeY() == 48, "Block fixture must touch the endpoint");
        h.assertTrue(EarthPillarEntity.launch(p), "Earth Pillar missed surface touching the 48-block endpoint");
        var rock = rocks(p).getFirst();
        h.assertTrue(Math.abs(rock.originY() - h.absolutePos(surface).getY() - PillarPlan.HEIGHT) < .001,
                "Locked the wrong surface");
        rock.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarRangeAndOcclusion(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        // Vertical placement keeps both endpoints inside the loaded structure.
        var base = TARGET.north(6);
        h.setBlock(base.above(50), Blocks.STONE);
        h.assertTrue(!EarthPillarEntity.launch(p) && rocks(p).isEmpty(), "Acquired a block farther than 48");
        h.setBlock(base.above(49), Blocks.GLASS);
        var rock = launch(h, p);
        h.assertTrue(Math.abs(rock.originY() - h.absolutePos(base).getY() - 49 - PillarPlan.HEIGHT) < .001,
                "Missed the nearer block within 48");
        rock.discard();
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight() - .5, 6)));
        var hidden = pig(h, TARGET);
        var screen = TARGET.north(4).above();
        h.setBlock(screen, Blocks.GLASS);
        var intercepted = launch(h, p);
        land(h, intercepted);
        h.assertTrue(intercepted.getZ() < hidden.getZ() - 3 && hidden.getHealth() == 100,
                "Acquired a target behind glass");
        intercepted.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarProtectsAlliesAndDisplayStands(GameTestHelper h) {
        var p = caster(h);
        var direct = pig(h, TARGET);
        var teamMate = pig(h, TARGET.east());
        var stand = h.spawn(EntityType.ARMOR_STAND, TARGET.west());
        var board = h.getLevel().getScoreboard();
        var team = board.addPlayerTeam("pillar" + p.getId());
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(teamMate.getScoreboardName(), team);
        try {
            var rock = launch(h, p);
            land(h, rock);
            h.assertTrue(direct.getHealth() == 89 && teamMate.getHealth() == 100
                    && stand.isAlive() && stand.getHealth() == stand.getMaxHealth(), "Hit ally or display stand");
            rock.discard();
        } finally {
            board.removePlayerTeam(team);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void pillarSilentCooldown(GameTestHelper h) {
        var p = caster(h);
        pig(h, TARGET);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.PILLAR));
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        chant(p, 5);
        h.assertTrue(rocks(p).isEmpty() && PlayerChants.active(p), "Silent cast fired early");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(rocks(p).size() == 1 && p.getData(PlayerMana.MANA) == 88, "Silent cast missed tick six");
        h.runAfterDelay(19, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Silent recovery under 20 ticks");
        });
        h.runAfterDelay(20, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Silent recovery over 20 ticks");
            PlayerChants.interrupt(p);
            rocks(p).forEach(EarthPillarEntity::discard);
            h.succeed();
        });
    }
}
