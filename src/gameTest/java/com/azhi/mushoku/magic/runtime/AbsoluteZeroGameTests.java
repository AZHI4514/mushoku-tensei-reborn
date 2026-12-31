package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.registry.ModBlocks;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class AbsoluteZeroGameTests {
    // The 39-block side of gametest_exodus is Z. Keep even the out-of-range control on it.
    private static final BlockPos CENTRE = new BlockPos(12, 4, 18);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = player(h, Vec3.atBottomCenterOf(h.absolutePos(CENTRE)), Spell.ABSOLUTE_ZERO, SILENT);
        PlayerMana.setCap(p, 300);
        PlayerMana.fill(p);
        return p;
    }

    private static Villager target(GameTestHelper h, BlockPos pos) {
        var mob = h.spawn(EntityType.VILLAGER, pos);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(pos)));
        h.assertTrue(h.getLevel().getEntity(mob.getId()) == mob, "Target missing from level index");
        return mob;
    }

    @GameTest(template = "gametest_exodus", batch = "zero", timeoutTicks = 130)
    public static void freezesNearAndFarTogetherAndReleasesAt120(GameTestHelper h) {
        var p = caster(h);
        var near = target(h, CENTRE.south(4));
        var far = target(h, CENTRE.south(15));
        var late = target(h, CENTRE.north(17));
        var corner = target(h, CENTRE.offset(11, 0, 12));
        for (int y = 0; y < 3; y++) h.setBlock(CENTRE.south(8).above(y), Blocks.OBSIDIAN);
        PlayerChants.start(p);
        advance(p, 19);
        h.assertTrue(!FieldFreeze.trapped(near) && !FieldFreeze.trapped(far) && p.getData(PlayerMana.MANA) == 300,
                "Silent Absolute Zero fired before its 20th tick");
        advance(p, 1);
        h.assertTrue(p.getData(PlayerMana.MANA) == 150 && !FieldFreeze.trapped(p)
                && FieldFreeze.trapped(near) && FieldFreeze.trapped(far)
                && !FieldFreeze.trapped(late) && !FieldFreeze.trapped(corner), "Same-tick sphere, wall or cost");
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Silent cooldown missing");
        var start = h.getLevel().getGameTime();
        var a = near.position();
        var b = far.position();
        near.setDeltaMovement(.2, 0, 0);
        far.setDeltaMovement(.2, 0, 0);
        h.runAfterDelay(30, () -> late.setPos(p.position().add(-3, 0, 0)));
        h.runAfterDelay(119, () -> {
            h.assertTrue(h.getLevel().getGameTime() == start + 119 && FieldFreeze.trapped(near)
                    && FieldFreeze.trapped(far) && !FieldFreeze.trapped(late), "Early thaw or late entry frozen");
            h.assertTrue(a.equals(near.position()) && b.equals(far.position()), "Frozen mob moved");
            h.assertTrue(near.getHealth() == near.getMaxHealth() && far.getHealth() == far.getMaxHealth(),
                    "Standalone freeze added injury");
            h.assertTrue(!near.isInWater() && !far.isInWater(), "Expected dry targets");
            // Other tests can own ice in this same level. Inspect this cast's actual footprint.
            var level = h.getLevel();
            var centre = p.getBoundingBox().getCenter();
            var ice = FieldIceData.get(level);
            for (var pos : BlockPos.betweenClosed(p.blockPosition().offset(-16, -16, -16),
                    p.blockPosition().offset(16, 16, 16))) {
                if (pos.getCenter().distanceToSqr(centre) > 16 * 16 || !level.hasChunkAt(pos)) continue;
                if (ice.owns(pos) || level.getBlockState(pos).is(ModBlocks.FIELD_ICE.get()))
                    h.fail("Standalone freeze placed field ice " + pos);
            }
        });
        h.runAfterDelay(120, () -> {
            for (var mob : List.of(near, far)) {
                h.assertTrue(h.getLevel().getGameTime() == start + 120 && !FieldFreeze.trapped(mob),
                        "Freeze did not end at 120 ticks");
                mob.setNoAi(false);
                mob.setDeltaMovement(.25, .1, 0);
                var at = mob.position();
                h.getLevel().tickNonPassenger(mob);
                h.assertTrue(mob.getX() > at.x, "Mob could not move after 120 ticks");
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "zero", timeoutTicks = 190)
    public static void secondCastExtendsWithoutAddingDurations(GameTestHelper h) {
        var p = caster(h);
        var mob = target(h, CENTRE.east(5));
        h.assertTrue(AbsoluteZeroCast.activate(p) && FieldFreeze.trapped(mob), "Initial freeze missing");
        h.runAfterDelay(60, () -> {
            h.assertTrue(AbsoluteZeroCast.activate(caster(h)), "Overlapping freeze failed");
            // Even a stale deadline must not undo the recast.
            FieldIceData.get(h.getLevel()).freeze.direct(mob, h.getLevel().getGameTime() + 2);
        });
        h.runAfterDelay(120, () -> h.assertTrue(FieldFreeze.trapped(mob), "Overlap ended on first deadline"));
        h.runAfterDelay(179, () -> h.assertTrue(FieldFreeze.trapped(mob), "Lost last tick of second cast"));
        h.runAfterDelay(180, () -> {
            h.assertTrue(!FieldFreeze.trapped(mob) && mob.getHealth() == mob.getMaxHealth(),
                    "Overlapping casts added time or damage");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "zero", timeoutTicks = 135)
    public static void fieldDamagesOnceAndOnlyWhileEncased(GameTestHelper h) {
        var p = caster(h);
        p.setPos(p.position().add(0, 0, -10));
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 10)));
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
            h.setBlock(CENTRE.offset(x, -1, z), Blocks.STONE);
        var rescued = target(h, CENTRE);
        var retained = target(h, CENTRE.east(3));
        var full = rescued.getHealth();
        h.assertTrue(AbsoluteZeroCast.activate(p) && IcicleFieldCast.activate(p), "Cannot overlap with Icicle Field");
        h.runAfterDelay(5, () -> h.assertTrue(FieldFreeze.trapped(retained) && retained.getHealth() == full
                && rescued.getHealth() == full - 1, "Premature or duplicate field damage"));
        h.runAfterDelay(21, () -> {
            h.assertTrue(rescued.getHealth() == full - 2 && retained.getHealth() == full - 1
                    && h.getBlockState(CENTRE).is(ModBlocks.FIELD_ICE.get()), "Field pulse at tick 20");
            for (int y = 0; y < 3; y++) h.getLevel().destroyBlock(h.absolutePos(CENTRE.above(y)), false);
            h.assertTrue(FieldFreeze.trapped(rescued), "Mining field ice ended Absolute Zero early");
        });
        h.runAfterDelay(119, () -> h.assertTrue(FieldFreeze.trapped(rescued)
                && rescued.getHealth() == full - 2 && retained.getHealth() == full - 6,
                "Field damage leaked past rescue or changed cadence"));
        h.runAfterDelay(120, () -> {
            h.assertTrue(!FieldFreeze.trapped(rescued) && FieldFreeze.trapped(retained),
                    "The later of the two independent restraints must win");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "zero_seal")
    public static void nearestOriginLockedThroughWallOnlyOnSuccess(GameTestHelper h) {
        var p = caster(h);
        var spell = SpellData.catalog().find(Spell.ABSOLUTE_ZERO);
        var lower = new Spell("test:low_zero", "test", spell.school(), Spell.Rank.SAINT, spell.mana(),
                spell.chantTicks(), spell.recoveryTicks(), spell.activation(), spell.effect());
        var centre = p.getBoundingBox().getCenter();
        var data = ConfinementData.get(h.getLevel());
        var boundary = seal(h, centre.add(0, 0, 16), UUID.randomUUID());
        var behind = seal(h, centre.add(0, 0, -10), UUID.randomUUID());
        try {
            h.setBlock(CENTRE.north(4).above(), Blocks.OBSIDIAN);
            h.assertTrue(ConfinementCast.attackTarget(p, lower) == null, "Lower rank bypassed King gate");
            h.assertTrue(behind.id().equals(ConfinementCast.attackTarget(p, spell)), "Did not lock nearest through wall");
            PlayerChants.start(p);
            advance(p, 10);
            PlayerChants.interrupt(p);
            h.assertTrue(data.find(behind.id()) != null && p.getData(PlayerMana.MANA) == 300,
                    "Cancelled cast broke seal or charged mana");
            PlayerChants.start(p);
            advance(p, 19);
            PlayerMana.set(p, 149);
            advance(p, 1);
            h.assertTrue(data.find(behind.id()) != null, "Out-of-mana cast broke seal");
            PlayerMana.fill(p);
            PlayerChants.start(p);
            advance(p, 19);
            h.assertTrue(data.find(behind.id()) != null, "Broke seal before release");
            p.setPos(p.position().add(0, 0, 5));
            advance(p, 1);
            h.assertTrue(data.find(behind.id()) == null && data.find(boundary.id()) != null
                    && p.getData(PlayerMana.MANA) == 150, "Completion retargeted or removed both seals");
            p.setPos(p.position().add(0, 0, -5));
            h.assertTrue(boundary.id().equals(ConfinementCast.attackTarget(p, spell)), "Missed origin at 16");
            p.setPos(p.position().add(0, 0, -.001));
            h.assertTrue(ConfinementCast.attackTarget(p, spell) == null, "Origin beyond 16 incorrectly selected");
        } finally {
            remove(h, behind);
            remove(h, boundary);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "zero_seal")
    public static void emperorCanBreakFromInside(GameTestHelper h) {
        var p = caster(h);
        var prison = seal(h, p.position(), UUID.randomUUID());
        try {
            h.assertTrue(ConfinementData.inside(p) != null, "Missing prison");
            PlayerChants.start(p);
            advance(p, 20);
            h.assertTrue(ConfinementData.get(h.getLevel()).find(prison.id()) == null
                    && p.getData(PlayerMana.MANA) == 150, "Inside Emperor attack failed to break King seal");
        } finally {
            remove(h, prison);
        }
        h.succeed();
    }
}
