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
        h.assertTrue(shot.volley().paths().size() == 7 && !shot.volley().last(), "Missing first seven icicles");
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
    public static void iceTwoPaidHitsKeepFocusAndDoNotSplash(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        var mob = dummy(h, START.south(9));
        var neighbour = dummy(h, START.south(9).east(2));
        var shot = fire(h, p, 160);
        var first = shot.volley();
        h.assertTrue(first.paths().stream().allMatch(IcicleBreakEntity.Path::hit) && mob.getHealth() == 13,
                "First seven icicles must do exactly 7 damage, got health " + mob.getHealth());
        p.setYRot(110);
        p.setXRot(-37);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Missing full recovery");
        h.runAfterDelay(9, () -> h.assertTrue(shot.volley() == first && mob.getHealth() == 13, "Early second volley"));
        h.runAfterDelay(11, () -> {
            var second = shot.volley();
            h.assertTrue(second.last() && second.fired() == first.fired() + 10 && second.paths().size() == 7,
                    "Second volley must fire at S+10");
            h.assertTrue(second.impact() != null && second.impact().closerThan(first.impact(), .0001)
                    && mob.getHealth() == 6, "Lost fixed aim or wrong damage after release, health " + mob.getHealth());
            h.assertTrue(neighbour.getHealth() == 20 && !neighbour.isOnFire() && !mob.isOnFire(),
                    "Blast added damage or fire");
            h.assertTrue(PlayerSpells.current(p).practice(Spell.School.WATER) == 1
                    && p.getData(PlayerMana.MANA) == 88, "Volley charged twice");
        });
        h.runAfterDelay(21, () -> {
            h.assertTrue(shot.isRemoved() && mob.getHealth() == 6, "Burst did not stop at one second");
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
        h.assertTrue(blasts.isEmpty() && h.getBlockState(wall).is(Blocks.GLASS), "First ice volley exploded");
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
    public static void iceMissingLastVolleyCannotBlastOldHitOrChase(GameTestHelper h) {
        var p = caster(h, new ChantMastery(ChantMastery.THRESHOLD, ChantMastery.THRESHOLD, 0));
        var block = START.south(6).above();
        h.setBlock(block, Blocks.GLASS);
        var shot = fire(h, p, 60);
        h.assertTrue(shot.volley().impact() != null, "No initial contact");
        h.setBlock(block, Blocks.AIR);
        var beyond = dummy(h, START.south(9));
        var mark = block.below();
        h.setBlock(mark, Blocks.GLASS);
        h.runAfterDelay(12, () -> {
            h.assertTrue(shot.volley().last() && shot.volley().impact() == null
                    && beyond.getHealth() == 20 && h.getBlockState(mark).is(Blocks.GLASS),
                    "Missing last volley exploded or passed the original aim point");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "ice_cover")
    public static void iceRechecksNewCoverOnEveryRay(GameTestHelper h) {
        var p = caster(h, SILENT);
        var mob = dummy(h, START.south(10));
        var shot = fire(h, p, 6);
        h.assertTrue(mob.getHealth() == 13, "No initial hit");
        var near = START.south().above();
        h.setBlock(near, Blocks.OBSIDIAN);
        h.runAfterDelay(12, () -> {
            h.assertTrue(shot.volley().last() && shot.volley().paths().stream().allMatch(path ->
                    path.hit() && path.end().distanceTo(shot.position()) < 1) && mob.getHealth() == 13,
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
        h.assertTrue(on.volley().impact() != null && Math.abs(on.volley().impact().distanceTo(on.position()) - 32) < 1e-5,
                "Exact 32-block contact missed, path " + on.volley().paths().getFirst() + " from " + on.position());
        on.discard();
        p = player(h, p.position().add(0, -.001, 0), Spell.ICICLE_BREAK, SILENT);
        p.setXRot(-90);
        var off = fire(h, p, 6);
        h.assertTrue(off.volley().impact() == null, "Accepted a hit beyond 32 blocks");
        h.runAfterDelay(12, () -> {
            boolean untouched = level.getBlockState(wall).is(Blocks.GLASS);
            level.removeBlock(wall, false);
            h.assertTrue(off.volley().last() && off.volley().impact() == null && untouched,
                    "Empty-air ice burst destroyed the range marker");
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
        var first = shot.volley();
        float initialHealth = mob.getHealth();
        p.setPos(at.add(2, 0, 0));
        h.runAfterDelay(12, () -> {
            var intact = seal.equals(ConfinementData.get(h.getLevel()).at(at));
            remove(h, seal);
            h.assertTrue(intact && shot.volley().last() && initialHealth == 13 && mob.getHealth() == 6
                    && List.of(first, shot.volley()).stream().flatMap(v -> v.paths().stream())
                    .allMatch(path -> path.hit() && seal.contains(path.end())),
                    "Icicles missed the prisoner or broke confinement, health " + initialHealth + "/" + mob.getHealth());
            h.succeed();
        });
    }
}
