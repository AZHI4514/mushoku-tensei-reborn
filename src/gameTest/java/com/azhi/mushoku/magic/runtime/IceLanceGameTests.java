package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.IceLance;
import com.azhi.mushoku.magic.core.Spell;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class IceLanceGameTests {
    private static final BlockPos BASE = new BlockPos(12, 4, 12);

    private static Vec3 base(GameTestHelper h) {
        return Vec3.atBottomCenterOf(h.absolutePos(BASE));
    }

    private static ServerPlayer caster(GameTestHelper h, ChantMastery mastery) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
            h.setBlock(BASE.offset(x, -1, z), Blocks.STONE);
        var p = player(h, base(h).add(0, 0, -8), Spell.ICE_LANCE, mastery);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 8)));
        return p;
    }

    // Minecraft quantizes the look vector. Intersect that ray, not the ideal pitch used to set up the fixture.
    private static Vec3 crosshair(ServerPlayer p, double surfaceY) {
        var eye = p.getEyePosition();
        var ray = p.getLookAngle();
        return eye.add(ray.scale((surfaceY - eye.y) / ray.y));
    }

    private static Villager target(GameTestHelper h, double x, double y) {
        var mob = h.spawn(EntityType.VILLAGER, BASE);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setPos(base(h).add(x, y, 0));
        return mob;
    }

    private static List<IceLanceEntity> lances(ServerPlayer p) {
        return p.level().getEntitiesOfClass(IceLanceEntity.class, p.getBoundingBox().inflate(IceLance.RANGE + 2),
                shot -> shot.isAlive() && shot.getOwner() == p);
    }

    private static IceLanceEntity cast(GameTestHelper h, ServerPlayer p, int duration) {
        PlayerChants.start(p);
        advance(p, duration - 1);
        h.assertTrue(PlayerChants.active(p) && lances(p).isEmpty(), "Ice Lance fired early");
        advance(p, 1);
        h.assertTrue(lances(p).size() == 1 && p.getData(PlayerMana.MANA) == 88, "Expected one 12 mana lance");
        return lances(p).getFirst();
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_clocks")
    public static void threeClocksAndRecovery(GameTestHelper h) {
        var full = caster(h, ChantMastery.EMPTY);
        var shorter = caster(h, new ChantMastery(ChantMastery.THRESHOLD, ChantMastery.THRESHOLD, 0));
        var silent = caster(h, SILENT);
        for (var p : List.of(full, shorter, silent)) {
            int duration = p == full ? 160 : p == shorter ? 60 : 6;
            var lance = cast(h, p, duration);
            var expected = crosshair(p, base(h).y);
            h.assertTrue(lance.position().closerThan(expected, 1e-6),
                    "Lance missed ground crosshair " + expected + " actual " + lance.position());
            lance.discard();
            int cooldown = p == silent ? 20 : 10;
            h.runAfterDelay(cooldown - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Early Ice Lance recast " + cooldown);
            });
            h.runAfterDelay(cooldown, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Late Ice Lance recast " + cooldown);
                PlayerChants.interrupt(p);
                if (p == silent) h.succeed();
            });
        }
        h.assertTrue(PlayerSpells.current(full).practice(Spell.School.WATER) == 1,
                "Ice Lance must count one water practice");
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_cancel")
    public static void cancelledAndUnderfunded(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        PlayerChants.start(p);
        advance(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(lances(p).isEmpty() && p.getData(PlayerMana.MANA) == 100, "Cancelled lance fired or paid");
        PlayerChants.start(p);
        advance(p, 159);
        PlayerMana.set(p, 11);
        advance(p, 1);
        h.assertTrue(lances(p).isEmpty() && p.getData(PlayerMana.MANA) == 11
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Unaffordable lance fired or trained");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_center")
    public static void locksAtCompletionHitsOnlyCenterAndCleansUp(GameTestHelper h) {
        var p = caster(h, SILENT);
        var edge = target(h, .39, 0);
        var middle = target(h, 0, 0);
        var high = target(h, 0, 3);
        p.setXRot(-65);
        PlayerChants.start(p);
        advance(p, 5);
        p.setXRot(5);
        advance(p, 1);
        h.assertTrue(lances(p).size() == 1, "Must lock when the chant completes");
        var lance = lances(p).getFirst();
        h.assertTrue(lance.position().closerThan(base(h), .001), "Did not lock the target's feet");
        p.setYRot(180);
        h.runAfterDelay(8, () -> h.assertTrue(middle.getHealth() == 20, "Frost dealt early damage"));
        h.runAfterDelay(11, () -> {
            h.assertTrue(middle.getHealth() == 6 && edge.getHealth() == 20, "Expected a single centered 14 point hit");
            middle.invulnerableTime = 0;
        });
        h.runAfterDelay(IceLance.END + 3, () -> {
            h.assertTrue(middle.getHealth() == 6 && high.getHealth() == 20 && edge.getHealth() == 20,
                    "Second target or shatter damage");
            h.assertTrue(lance.isRemoved() && lances(p).isEmpty(), "Leaked Ice Lance tracker");
            for (int y = 0; y < 5; y++) h.assertTrue(h.getBlockState(BASE.above(y)).isAir(), "Left blocking ice");
            h.assertTrue(h.getBlockState(BASE.below()).is(Blocks.STONE), "Ice Lance damaged the floor");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_dodge")
    public static void movingOffCenterDodgesEvenWhenTheShaftTouches(GameTestHelper h) {
        var p = caster(h, SILENT);
        var runner = target(h, 0, 0);
        p.setXRot(5);
        var lance = cast(h, p, 6);
        h.runAfterDelay(5, () -> runner.setPos(base(h).add(.4, 0, 0)));
        h.runAfterDelay(14, () -> {
            h.assertTrue(lance.position().closerThan(base(h), .001), "Locked point followed runner");
            h.assertTrue(runner.getHealth() == 20, "Shaft grazed runner outside the vertical tip");
            runner.setPos(base(h));
        });
        h.runAfterDelay(IceLance.END + 1, () -> {
            h.assertTrue(runner.getHealth() == 20, "Re-entering after the rise must be safe");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_replace")
    public static void replacementInThePathCanBeHit(GameTestHelper h) {
        var p = caster(h, SILENT);
        var runner = target(h, 0, 0);
        var other = target(h, 2, 0);
        p.setXRot(5);
        cast(h, p, 6);
        h.runAfterDelay(4, () -> {
            runner.setPos(base(h).add(-2, 0, 0));
            other.setPos(base(h));
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(runner.getHealth() == 20 && other.getHealth() == 6, "The original entity was retained");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_slab")
    public static void newSlabStopsTipAndProtectsUpperFloor(GameTestHelper h) {
        var p = caster(h, SILENT);
        var upper = target(h, 0, 3);
        var lance = cast(h, p, 6);
        h.assertTrue(lance.height() == 4, "Expected an unobstructed rise");
        h.runAfterDelay(5, () -> h.setBlock(BASE.above(2), Blocks.STONE_SLAB.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE,
                        net.minecraft.world.level.block.state.properties.SlabType.TOP)));
        h.runAfterDelay(15, () -> {
            h.assertTrue(lance.height() == 2.5 && upper.getHealth() == 20, "Lance pierced a new half-slab ceiling");
            h.assertTrue(h.getBlockState(BASE.above(2)).is(Blocks.STONE_SLAB), "Broken ceiling");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_miss")
    public static void missAndVerticalWallRejectWithoutPaymentOrRecovery(GameTestHelper h) {
        var p = caster(h, SILENT);
        h.setBlock(BASE.above(), Blocks.STONE);
        var before = PlayerSpells.current(p).mastery(Spell.School.WATER);
        for (float pitch : new float[]{-65, 0}) {
            p.setXRot(pitch);
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Invalid aim applied cooldown");
            advance(p, 6);
            h.assertTrue(lances(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                    && PlayerSpells.current(p).mastery(Spell.School.WATER).equals(before),
                    "Invalid aim fired, paid or trained");
        }
        h.setBlock(BASE.above(), Blocks.AIR);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 8)));
        cast(h, p, 6).discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_surface")
    public static void keepsFractionalGroundHitAndCancelsIfDugOut(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setPos(p.position().add(.24, 0, 0));
        h.setBlock(BASE, Blocks.STONE_SLAB);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight() - .5, 8.16)));
        var lance = cast(h, p, 6);
        var expected = crosshair(p, base(h).y + .5);
        h.assertTrue(lance.position().closerThan(expected, 1e-6) && expected.distanceTo(base(h).add(0, .5, 0)) > .2,
                "Rounded surface hit to a block " + expected + " actual " + lance.position());
        h.setBlock(BASE, Blocks.AIR);
        h.runAfterDelay(4, () -> {
            h.assertTrue(lance.isRemoved(), "Floating lance survived a missing support");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_range")
    public static void rangeIncludesFirstContactAndRejectsTargetBehindWall(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setPos(base(h).add(0, 0, -10));
        p.setXRot(0);
        var mob = target(h, 0, 0);
        var feet = p.position().add(0, 0, 32 + mob.getBbWidth() * .5);
        h.setBlock(BASE.south(22).below(), Blocks.STONE);
        mob.setPos(feet.add(0, 0, .001));
        h.assertTrue(!IceLanceEntity.launch(p), "Out of range entity accepted");
        mob.setPos(feet);
        h.setBlock(BASE.above(), Blocks.STONE);
        h.assertTrue(!IceLanceEntity.launch(p), "Target through wall accepted");
        h.setBlock(BASE.above(), Blocks.AIR);
        h.assertTrue(IceLanceEntity.launch(p) && lances(p).getFirst().position().closerThan(feet, .001),
                "Exact 32 block contact rejected");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "ice_lance_swap")
    public static void switchingAfterReleaseCannotTurnTheLanceIntoBlizzard(GameTestHelper h) {
        var p = caster(h, SILENT);
        var center = target(h, 0, 0);
        var bystander = target(h, 1.25, 0);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.BLIZZARD));
        var blizzard = ResourceLocation.parse(Spell.BLIZZARD);
        PlayerSpells.editBar(p, blizzard, true);
        var lance = cast(h, p, 6);
        PlayerSpells.select(p, Optional.of(blizzard));
        h.runAfterDelay(IceLance.END + 1, () -> {
            h.assertTrue(Spell.BLIZZARD.equals(PlayerSpells.current(p).selected())
                    && lance.isRemoved() && p.getData(PlayerMana.MANA) == 88
                    && center.getHealth() == 6 && bystander.getHealth() == 20,
                    "Swapping or firing Ice Lance triggered Blizzard or changed its hit");
            h.succeed();
        });
    }
}
