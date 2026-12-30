package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class IcicleBreakGameTests {
    private static final BlockPos START = new BlockPos(7, 4, 2);

    private static ServerPlayer caster(GameTestHelper h, ChantMastery mastery) {
        return player(h, Vec3.atBottomCenterOf(h.absolutePos(START)), Spell.ICICLE_BREAK, mastery);
    }

    private static Villager dummy(GameTestHelper h, BlockPos pos) {
        var mob = h.spawn(EntityType.VILLAGER, pos);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return mob;
    }

    private static List<IcicleBreakEntity> shots(ServerPlayer p) {
        return p.level().getEntitiesOfClass(IcicleBreakEntity.class, p.getBoundingBox().inflate(3),
                shot -> shot.getOwner() == p);
    }

    private static IcicleBreakEntity fire(GameTestHelper h, ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        advance(p, ticks - 1);
        h.assertTrue(PlayerChants.active(p) && shots(p).isEmpty(), "Ice fired early or chant rejected");
        advance(p, 1);
        h.assertTrue(shots(p).size() == 1 && p.getData(PlayerMana.MANA) == 88, "Expected one 12-mana cast");
        var shot = shots(p).getFirst();
        h.assertTrue(shot.volley().paths().size() == 7 && shot.volley().finished() < 0, "Missing seven airborne icicles");
        PlayerChants.interrupt(p);
        return shot;
    }

    @GameTest(template = "gametest_fortress", batch = "ice_cost")
    public static void iceCancelAndLostManaLeaveNoShot(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        PlayerChants.start(p);
        advance(p, 159);
        h.assertTrue(PlayerChants.active(p), "Full ice chant ended early");
        PlayerChants.interrupt(p);
        h.assertTrue(shots(p).isEmpty() && p.getData(PlayerMana.MANA) == 100, "Cancelled ice settled");
        PlayerChants.start(p);
        advance(p, 159);
        PlayerMana.set(p, 11);
        advance(p, 1);
        h.assertTrue(shots(p).isEmpty() && p.getData(PlayerMana.MANA) == 11
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Unaffordable ice settled");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", batch = "ice_hits")
    public static void iceOneFlyingVolleyKeepsFocusWithoutRepeatOrSplash(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        var mob = dummy(h, START.south(9));
        var neighbour = dummy(h, START.south(9).east(2));
        var shot = fire(h, p, 160);
        var launch = shot.volley();
        h.assertTrue(launch.impact() == null && mob.getHealth() == 20, "Ice hit before flight");
        var tips = launch.paths().stream().map(path -> path.point(shot.position(), launch.focus(), 2)).toList();
        h.assertTrue(tips.stream().distinct().count() == 7 && tips.stream()
                .allMatch(tip -> Math.abs(tip.z - shot.getZ() - 4) < .001), "Expected seven tips at four blocks");
        p.setYRot(110);
        p.setXRot(-37);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Missing full recovery");
        h.runAfterDelay(3, () -> h.assertTrue(shot.volley() == launch && mob.getHealth() == 20, "Hit faster than 40 m/s"));
        h.runAfterDelay(6, () -> {
            var hit = shot.volley();
            h.assertTrue(hit.finished() - launch.fired() == 5 && hit.paths().stream().allMatch(IcicleBreakEntity.Path::hit),
                    "Expected one seven-icicle hit on tick five after turning");
            h.assertTrue(hit.impact().closerThan(launch.focus(), .0001) && mob.getHealth() == 6,
                    "Seven icicles must do exactly 14 damage, got health " + mob.getHealth());
            h.assertTrue(neighbour.getHealth() == 20 && !neighbour.isOnFire() && !mob.isOnFire(),
                    "Blast added damage or fire");
            h.assertTrue(PlayerSpells.current(p).practice(Spell.School.WATER) == 1
                    && p.getData(PlayerMana.MANA) == 88, "Volley charged twice");
        });
        h.runAfterDelay(12, () -> h.assertTrue(shot.volley().fired() == launch.fired() && mob.getHealth() == 6,
                "Second volley after ten ticks"));
        h.runAfterDelay(17, () -> {
            h.assertTrue(shot.isRemoved() && mob.getHealth() == 6 && shots(p).isEmpty(), "Lingering or repeated burst");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "ice_wall")
    public static void iceFinalBlastOnlyOnceWithCoverAndProtection(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = START.south(8).above();
        var mob = dummy(h, START.south(10));
        for (int x = -2; x <= 2; x++) for (int y = -1; y <= 1; y++)
            h.setBlock(wall.offset(x, y, 0), Blocks.GLASS);
        h.setBlock(wall.west(), Blocks.CHEST);
        for (var pos : BlockPos.betweenClosed(wall.offset(-4, -2, -4), wall.offset(4, -2, 4)))
            h.setBlock(pos.immutable(), Blocks.OBSIDIAN);
        List<Explosion> blasts = new ArrayList<>();
        Consumer<ExplosionEvent.Detonate> record = e -> {
            if (e.getExplosion().getIndirectSourceEntity() == p) blasts.add(e.getExplosion());
        };
        Consumer<BlockEvent.BreakEvent> protect = e -> {
            if (e.getPlayer() == p && e.getPos().equals(h.absolutePos(wall.east()))) e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(record);
        NeoForge.EVENT_BUS.addListener(protect);
        h.runAfterDelay(12, () -> {
            NeoForge.EVENT_BUS.unregister(record);
            NeoForge.EVENT_BUS.unregister(protect);
        });
        var shot = fire(h, p, 6);
        h.assertTrue(blasts.isEmpty() && h.getBlockState(wall).is(Blocks.GLASS), "Ice exploded before arriving");
        h.runAfterDelay(13, () -> {
            h.assertTrue(blasts.size() == 1, "Expected exactly one terminal ice blast, got " + blasts.size());
            var blast = blasts.getFirst();
            h.assertTrue(blast.radius() == 3 && blast.interactsWithBlocks() && blast.getDirectSourceEntity() == shot
                    && blast.center().closerThan(shot.volley().impact(), .0001), "Wrong ice power or centre");
            h.assertTrue(h.getBlockState(wall).isAir() && h.getBlockState(wall.east()).is(Blocks.GLASS)
                    && h.getBlockState(wall.west()).is(Blocks.CHEST), "Ice blast lost destruction or protection");
            h.assertTrue(mob.getHealth() == 20, "Ice damaged a target behind cover");
            for (var pos : BlockPos.betweenClosed(wall.offset(-4, -1, -4), wall.offset(4, 3, 4)))
                h.assertTrue(!h.getBlockState(pos).is(Blocks.FIRE), "Ice lit a fire at " + pos);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "ice_miss")
    public static void iceDoesNotChaseOrBlastVanishedCover(GameTestHelper h) {
        var p = caster(h, new ChantMastery(ChantMastery.THRESHOLD, ChantMastery.THRESHOLD, 0));
        var block = START.south(6).above();
        h.setBlock(block, Blocks.GLASS);
        var shot = fire(h, p, 60);
        h.assertTrue(shot.volley().focus().distanceTo(shot.position()) == 5.5, "Did not lock initial cover");
        h.setBlock(block, Blocks.AIR);
        var beyond = dummy(h, START.south(9));
        var mark = block.below();
        h.setBlock(mark, Blocks.GLASS);
        h.runAfterDelay(12, () -> {
            h.assertTrue(shot.isRemoved() && shot.volley().impact() == null
                    && beyond.getHealth() == 20 && h.getBlockState(mark).is(Blocks.GLASS),
                    "Miss exploded or passed the original aim point");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "ice_cover")
    public static void iceRechecksNewCoverOnEveryRay(GameTestHelper h) {
        var p = caster(h, SILENT);
        var mob = dummy(h, START.south(10));
        var shot = fire(h, p, 6);
        h.assertTrue(mob.getHealth() == 20 && shot.volley().focus().distanceTo(shot.position()) > 9, "Invalid launch");
        var near = START.south().above();
        h.setBlock(near, Blocks.OBSIDIAN);
        h.runAfterDelay(12, () -> {
            h.assertTrue(shot.volley().finished() - shot.volley().fired() == 1 && shot.volley().paths().stream().allMatch(path ->
                    path.hit() && path.end().distanceTo(shot.position()) < 1) && mob.getHealth() == 20,
                    "A side icicle skipped cover at the hand");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky", batch = "ice_range")
    public static void iceIncludesExactlyThirtyTwoBlocksAndNeverExplodesOnEmptyAir(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setXRot(-90);
        var origin = p.getEyePosition();
        var wall = BlockPos.containing(origin).above(33);
        var level = h.getLevel();
        level.setBlockAndUpdate(wall, Blocks.GLASS.defaultBlockState());
        double adjust = wall.getY() - origin.y - 32;
        p.setPos(p.position().add(0, adjust, 0));
        h.assertTrue(wall.getY() - p.getEyeY() == 32, "Incorrect range sample");
        for (int i = 1; i <= 32; i++)
            h.assertTrue(level.getBlockState(wall.below(i)).isAir(), "Ice range lane blocked " + i + " below mark");
        var on = fire(h, p, 6);
        h.assertTrue(on.volley().focus().distanceTo(on.position()) == 32, "Failed to lock range marker");
        h.runAfterDelay(14, () -> h.assertTrue(level.getBlockState(wall).is(Blocks.GLASS)
                && on.volley().impact() == null, "Reached marker before tick 16"));
        h.runAfterDelay(17, () -> {
            h.assertTrue(on.volley().impact() != null && on.volley().finished() - on.volley().fired() == 16
                    && Math.abs(on.volley().impact().distanceTo(on.position()) - 32) < 1e-5,
                    "Exact 32-block contact missed or wrong flight time");
            level.setBlockAndUpdate(wall, Blocks.GLASS.defaultBlockState());
            var other = player(h, p.position().add(0, -.001, 0), Spell.ICICLE_BREAK, SILENT);
            other.setXRot(-90);
            var off = fire(h, other, 6);
            h.runAfterDelay(18, () -> {
                boolean untouched = level.getBlockState(wall).is(Blocks.GLASS);
                level.removeBlock(wall, false);
                h.assertTrue(off.isRemoved() && off.volley().impact() == null && untouched,
                        "Empty-air ice burst destroyed the range marker");
                h.succeed();
            });
        });
    }

    @GameTest(template = "gametest_exodus", batch = "ice_ground")
    public static void iceAllSevenReachAWallOverFlatGround(GameTestHelper h) {
        var p = caster(h, SILENT);
        var level = h.getLevel();
        var start = p.blockPosition();
        for (int z = 0; z <= 16; z++) for (int x = -2; x <= 2; x++)
            level.setBlockAndUpdate(start.offset(x, -1, z), Blocks.STONE.defaultBlockState());
        var wall = start.south(16).above();
        level.setBlockAndUpdate(wall, Blocks.OBSIDIAN.defaultBlockState());
        var shot = fire(h, p, 6);
        h.assertTrue(Math.abs(shot.volley().focus().distanceTo(shot.position()) - 15.5) < .001,
                "Flat trajectory must be clear to the wall");
        h.runAfterDelay(9, () -> {
            var hit = shot.volley();
            h.assertTrue(hit.finished() - hit.fired() == 8 && hit.paths().size() == 7
                    && hit.paths().stream().allMatch(path -> path.hit() && path.end().closerThan(hit.focus(), .001)),
                    "Lower icicles clipped the flat ground before reaching the wall");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "ice_intercept")
    public static void iceReadsMovingTargetsInFlight(GameTestHelper h) {
        var p = caster(h, SILENT);
        var original = dummy(h, START.south(10));
        var crossing = dummy(h, START.south(7).east(4));
        var shot = fire(h, p, 6);
        h.runAfterDelay(2, () -> {
            original.setPos(original.position().add(3, 0, 0));
            crossing.setPos(crossing.position().add(-4, 0, 0));
        });
        h.runAfterDelay(7, () -> {
            h.assertTrue(shot.volley().impact() != null && crossing.getHealth() == 6 && original.getHealth() == 20,
                    "Flight ignored a new target or hit the departed one");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "ice_seal")
    public static void iceHitsThroughConfinementWithoutBreakingIt(GameTestHelper h) {
        var p = caster(h, SILENT);
        var at = p.position().add(0, 0, 9);
        var seal = seal(h, at, UUID.randomUUID());
        var mob = dummy(h, START.south(9));
        var shot = fire(h, p, 6);
        var launch = shot.volley();
        h.assertTrue(mob.getHealth() == 20 && seal.contains(launch.focus()),
                "Icicles must lock the prisoner through the near wall before dealing damage");
        p.setPos(at.add(2, 0, 0));
        h.runAfterDelay(12, () -> {
            var intact = seal.equals(ConfinementData.get(h.getLevel()).at(at));
            remove(h, seal);
            var hit = shot.volley();
            h.assertTrue(intact && hit.fired() == launch.fired() && hit.finished() - launch.fired() == 5
                    && hit.paths().size() == 7 && hit.paths().stream().allMatch(path -> path.hit()
                    && seal.contains(path.end()) && path.end().closerThan(launch.focus(), .001))
                    && mob.getHealth() == 6,
                    "Expected one seven-icicle hit through the intact seal after caster moved, health " + mob.getHealth());
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "ice_seal_far")
    public static void iceCrossesFarWallButClipsFreshCover(GameTestHelper h) {
        var p = caster(h, SILENT);
        var at = p.position().add(0, 0, 9);
        var seal = seal(h, at, UUID.randomUUID());
        var mob = dummy(h, START.south(17));
        var shot = fire(h, p, 6);
        h.assertTrue(shot.volley().focus().z > at.z + 7, "Icicles failed to aim beyond the far wall");
        p.setPos(at.add(2, 0, 0));
        // Add cover after release and behind the second wall. All seven tips must
        // cross the cylinder before the real obstacle stops them.
        var wall = START.south(15).above();
        h.runAfterDelay(3, () -> {
            for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++)
                h.setBlock(wall.offset(x, y, 0), Blocks.OBSIDIAN);
        });
        h.runAfterDelay(10, () -> {
            var hit = shot.volley();
            var intact = seal.equals(ConfinementData.inside(p));
            remove(h, seal);
            h.assertTrue(intact && hit.finished() - hit.fired() == 8 && hit.paths().size() == 7
                    && hit.paths().stream().allMatch(path -> path.hit()
                    && Math.abs(path.end().z - h.absolutePos(wall).getZ()) < .001)
                    && mob.getHealth() == 20 && h.getBlockState(wall).is(Blocks.OBSIDIAN),
                    "Icicles lost the release position or skipped new cover beyond the far wall");
            h.succeed();
        });
    }
}
