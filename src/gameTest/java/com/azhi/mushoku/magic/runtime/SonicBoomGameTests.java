package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.SonicBoom;
import com.azhi.mushoku.magic.core.Spell;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SonicBoomGameTests {
    private static final BlockPos FEET = new BlockPos(7, 4, 2);

    private static ServerPlayer caster(GameTestHelper h, ChantMastery mastery) {
        return player(h, Vec3.atBottomCenterOf(h.absolutePos(FEET)), Spell.SONIC_BOOM, mastery);
    }

    private static Villager target(GameTestHelper h, Vec3 at) {
        var mob = h.spawn(EntityType.VILLAGER, FEET);
        mob.setNoAi(true);
        mob.setPos(at);
        return mob;
    }

    private static List<SonicBoomEntity> blades(ServerPlayer caster) {
        return caster.level().getEntitiesOfClass(SonicBoomEntity.class, caster.getBoundingBox().inflate(4),
                shot -> shot.getOwner() == caster);
    }

    private static SonicBoomEntity fire(GameTestHelper h, ServerPlayer caster) {
        h.assertTrue(SpellEffects.cast(SpellData.catalog().find(Spell.SONIC_BOOM), caster), "Wind launch failed");
        var shots = blades(caster);
        h.assertTrue(shots.size() == 1, "Expected one wind blade, got " + shots.size());
        return shots.getFirst();
    }

    private static void fly(GameTestHelper h, SonicBoomEntity blade, int moreSteps) {
        for (int i = 0; i < moreSteps && blade.stopped() < 0; i++) h.getLevel().tickNonPassenger(blade);
        h.assertTrue(!blade.isRemoved(), "Wind blade vanished in flight");
    }

    @GameTest(template = "gametest_fortress")
    public static void windChantOnlySettlesOnSuccess(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        PlayerMana.set(p, 14);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p) && blades(p).isEmpty(), "14 mana paid for a 15-mana spell");
        PlayerMana.fill(p);
        PlayerChants.start(p);
        advance(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(blades(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.WIND) == 0, "Interrupted cast settled");
        PlayerChants.start(p);
        advance(p, 160);
        h.assertTrue(blades(p).size() == 1 && p.getData(PlayerMana.MANA) == 85
                && PlayerSpells.current(p).practice(Spell.School.WIND) == 1
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 0, "Lost wind practice, shot or price");
        blades(p).forEach(SonicBoomEntity::discard);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void windTimingsAreIndependentOfPower(GameTestHelper h) {
        for (int time : new int[]{160, 60, 6}) {
            var mastery = time == 160 ? ChantMastery.EMPTY :
                    time == 60 ? new ChantMastery(THRESHOLD, THRESHOLD, 0) : SILENT;
            var p = caster(h, mastery);
            PlayerChants.start(p);
            advance(p, time - 1);
            h.assertTrue(blades(p).isEmpty() && PlayerChants.active(p), "Wind fired early " + time);
            advance(p, 1);
            h.assertTrue(blades(p).size() == 1 && p.getData(PlayerMana.MANA) == 85, "Missing wind cast " + time);
            blades(p).forEach(SonicBoomEntity::discard);
            int cd = time == 6 ? 20 : 10;
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Wind cooldown ended early");
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Wind cooldown too long");
                PlayerChants.interrupt(p, false);
                if (time == 6) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void windSweepsFourBlocksAndPushesEachTargetOnce(GameTestHelper h) {
        var p = caster(h, SILENT);
        var direct = target(h, p.position().add(0, 0, 4));
        direct.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        var left = target(h, p.position().add(1.97, 0, 5));
        var right = target(h, p.position().add(-1.97, 0, 7));
        var outside = target(h, p.position().add(2.5, 0, 7));
        var steady = target(h, p.position().add(0, 0, 9));
        steady.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        var blade = fire(h, p);
        p.setYRot(90);
        p.setXRot(-80);
        for (int i = 1; i < 5; i++) {
            for (var mob : List.of(direct, left, right, steady)) mob.invulnerableTime = 0;
            fly(h, blade, 1);
        }
        h.assertTrue(blade.distance() == 10 && outside.getHealth() == 20 && p.getHealth() == 20,
                "Wind changed direction or struck outside the swept edge");
        for (var mob : List.of(direct, left, right)) {
            var v = mob.getDeltaMovement();
            h.assertTrue(mob.getHealth() == 9 && !mob.isOnFire() && Math.abs(v.x) < .001
                    && Math.abs(v.z - SonicBoom.IMPULSE) < .001 && Math.abs(v.y - SonicBoom.LIFT) < .001,
                    "Expected one forward impulse and one 11-point cut, got " + mob.getHealth() + " and " + v);
        }
        h.assertTrue(steady.getHealth() == 9 && steady.getDeltaMovement().length() < .001,
                "Resistance should suppress the impulse but not the cut");
        blade.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void windPassesOffsetHoleButNeverHitsThroughItsSides(GameTestHelper h) {
        var p = caster(h, SILENT);
        var gap = FEET.south(5).above();
        for (int x = -3; x <= 3; x++) for (int y = -1; y <= 1; y++)
            if (x != 0 || y != 0) h.setBlock(gap.offset(x, y, 0), Blocks.STONE);
        var left = target(h, p.position().add(-1, 0, 8));
        var right = target(h, p.position().add(1, 0, 8));
        p.setPos(p.position().add(.4, 0, 0));
        var open = target(h, p.position().add(0, 0, 8));
        var blade = fire(h, p);
        fly(h, blade, 4);
        h.assertTrue(blade.distance() == 10 && open.getHealth() == 9, "Missed off-centre 1x1 passage");
        h.assertTrue(left.getHealth() == 20 && right.getHealth() == 20 && left.getDeltaMovement().length() == 0
                && right.getDeltaMovement().length() == 0, "Wind hit through solid jambs");
        blade.discard();
        var wall = fire(h, p);
        h.setBlock(gap, Blocks.GLASS);
        var behind = target(h, p.position().add(0, 0, 6));
        fly(h, wall, 4);
        h.assertTrue(wall.stopped() >= 0 && Math.abs(wall.distance() - 4.5) < .001
                && behind.getHealth() == 20 && h.getBlockState(gap).is(Blocks.GLASS), "Wind crossed or broke new glass");
        wall.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void windAimsAboveAndBelowAndDoesNotRetarget(GameTestHelper h) {
        var p = caster(h, SILENT);
        var straight = target(h, p.position().add(0, 0, 5));
        for (int pitch : new int[]{-30, 30}) {
            p.setXRot(pitch);
            var target = target(h, p.getEyePosition().add(p.getLookAngle().scale(6)).add(0, -1, 0));
            var blade = fire(h, p);
            p.setXRot(0);
            fly(h, blade, 3);
            h.assertTrue(target.getHealth() == 9 && target.getDeltaMovement().z > .5
                    && Math.signum(target.getDeltaMovement().y) == -Math.signum(pitch) && straight.getHealth() == 20,
                    "Wind failed pitched shot " + pitch + " at " + blade.position());
            blade.discard();
            target.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void windEndsAtThirtyTwoAndFadesWithoutMoreDamage(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setXRot(-90);
        var edge = target(h, p.getEyePosition().add(0, 32, 0));
        var beyond = target(h, p.getEyePosition().add(0, 32.001, 0));
        edge.setNoGravity(true);
        beyond.setNoGravity(true);
        var blade = fire(h, p);
        fly(h, blade, 14);
        h.assertTrue(edge.getHealth() == 20 && blade.distance() == 30, "Wind hit range plane before step 16");
        fly(h, blade, 1);
        h.assertTrue(blade.stopped() >= 0 && blade.distance() == 32 && edge.getHealth() == 9
                && beyond.getHealth() == 20, "Wind must include 32 but not 32.001");
        edge.invulnerableTime = 0;
        h.runAfterDelay(8, () -> {
            h.assertTrue(blade.isRemoved() && edge.getHealth() == 9 && beyond.getHealth() == 20, "Wind did not fade");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "wind_travel")
    public static void windActuallyMovesAnUnarmouredTargetAboutFourBlocks(GameTestHelper h) {
        var p = caster(h, SILENT);
        for (int n = 1; n <= 12; n++) h.setBlock(FEET.south(n).below(), Blocks.STONE);
        var mob = target(h, p.position().add(0, 0, 3));
        // NoAI suppresses vanilla travel itself. Freeze walking, not gravity or friction.
        mob.setNoAi(false);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.setOnGround(true);
        h.assertTrue(mob.isEffectiveAi(), "Ground sample cannot run vanilla movement");
        var from = mob.position();
        var blade = fire(h, p);
        fly(h, blade, 1);
        h.assertTrue(mob.getHealth() == 9 && mob.getDeltaMovement().z > 0, "Missing wind launch sample");
        h.runAfterDelay(25, () -> {
            var travel = mob.position().subtract(from);
            System.out.println("Sonic Boom ground travel " + travel);
            h.assertTrue(Math.abs(travel.z - 4) <= .2 && Math.abs(travel.x) < .05 && Math.abs(travel.y) < .05,
                    "Wind pushed a grounded target " + travel + " instead of about four blocks");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "wind_settled")
    public static void settledWindTargetKeepsTheSameGroundTravel(GameTestHelper h) {
        var p = caster(h, SILENT);
        for (int n = 1; n <= 12; n++) h.setBlock(FEET.south(n).below(), Blocks.STONE);
        var mob = target(h, p.position().add(0, 0, 3));
        mob.setNoAi(false);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        var start = mob.position();
        h.runAfterDelay(6, () -> {
            h.assertTrue(mob.onGround() && mob.getDeltaMovement().y < -.07 && mob.position().distanceTo(start) < .01,
                    "Invalid settled target, expected ground contact and vanilla gravity");
            var blade = fire(h, p);
            fly(h, blade, 1);
            h.assertTrue(mob.getHealth() == 9, "Settled target never took the cut");
        });
        h.runAfterDelay(9, () -> {
            double lift = mob.getY() - start.y;
            h.assertTrue(lift > 0 && lift < .5, "Expected light lift, got " + lift);
        });
        h.runAfterDelay(31, () -> {
            var travel = mob.position().subtract(start);
            System.out.println("Settled wind travel " + travel);
            h.assertTrue(Math.abs(travel.z - 4) <= .2 && Math.abs(travel.y) < .05 && Math.abs(travel.x) < .05,
                    "Settled target lost ground travel " + travel);
            h.succeed();
        });
    }
}
