package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class IcicleEdgeGameTests {
    private static final BlockPos START = new BlockPos(7, 4, 2);

    private static ServerPlayer caster(GameTestHelper h, ChantMastery mastery) {
        return player(h, Vec3.atBottomCenterOf(h.absolutePos(START)), Spell.ICICLE_EDGE, mastery);
    }

    private static Villager dummy(GameTestHelper h, BlockPos pos) {
        var mob = h.spawn(EntityType.VILLAGER, pos);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return mob;
    }

    private static List<IcicleEdgeEntity> shots(ServerPlayer p) {
        return p.level().getEntitiesOfClass(IcicleEdgeEntity.class, p.getBoundingBox().inflate(3),
                shot -> shot.getOwner() == p);
    }

    private static IcicleEdgeEntity cast(GameTestHelper h, ServerPlayer p, int duration) {
        PlayerChants.start(p);
        advance(p, duration - 1);
        h.assertTrue(PlayerChants.active(p) && shots(p).isEmpty(), "Premature Icicle Edge or rejected input");
        advance(p, 1);
        h.assertTrue(shots(p).size() == 1 && p.getData(PlayerMana.MANA) == 88, "Expected one 12 mana blade");
        PlayerChants.interrupt(p);
        return shots(p).getFirst();
    }

    private static int drops(GameTestHelper h, BlockPos pos, net.minecraft.world.item.Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(pos)).inflate(4),
                e -> e.isAlive() && e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    @GameTest(template = "gametest_fortress", batch = "edge_cost")
    public static void edgeCancellationAndManaRecheck(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        PlayerChants.start(p);
        advance(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(shots(p).isEmpty() && p.getData(PlayerMana.MANA) == 100, "Cancelled edge paid or fired");
        PlayerChants.start(p);
        advance(p, 159);
        PlayerMana.set(p, 11);
        advance(p, 1);
        h.assertTrue(shots(p).isEmpty() && p.getData(PlayerMana.MANA) == 11
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Unaffordable edge fired or trained");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "edge_clock")
    public static void edgeThreeClocksAndRecovery(GameTestHelper h) {
        var full = caster(h, ChantMastery.EMPTY);
        var shorter = caster(h, new ChantMastery(ChantMastery.THRESHOLD, ChantMastery.THRESHOLD, 0));
        var silent = caster(h, SILENT);
        for (var p : List.of(full, shorter, silent)) {
            int duration = p == full ? 160 : p == shorter ? 60 : 6;
            var mode = PlayerSpells.current(p).mastery(Spell.School.WATER).automatic();
            h.assertTrue(mode.timing(SpellData.catalog().find(Spell.ICICLE_EDGE)).chantTicks() == duration,
                    "Wrong automatic edge clock in test fixture " + mode);
            cast(h, p, duration).discard();
            int cd = p == silent ? 20 : 10;
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Early edge recast " + cd);
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Too late edge recast " + cd);
                PlayerChants.interrupt(p);
                if (p == silent) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_exodus", batch = "edge_range")
    public static void edgeWaistFlightTipsPierceOnceAndExpire(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        p.setXRot(-90);
        var waist = p.getBoundingBox().getCenter();
        var first = dummy(h, START.south(4));
        var left = dummy(h, START.south(7).west(2));
        var right = dummy(h, START.south(8).east(2));
        var outside = dummy(h, START.south(7).west(3));
        var over = dummy(h, START.south(9).above());
        var end = dummy(h, START.south(32));
        var beyond = dummy(h, START.south(33));
        var shot = cast(h, p, 160);
        long fired = h.getLevel().getGameTime();
        h.assertTrue(shot.position().equals(waist) && shot.distance() == 0, "Expected launch at waist");
        p.setYRot(90);
        p.setXRot(90);
        h.runAfterDelay(4, () -> {
            h.assertTrue(first.getHealth() == 9, "Missing 11 damage before redirect");
            first.invulnerableTime = 0;
            first.setPos(waist.add(0, -.8, 11));
        });
        h.runAfterDelay(19, () -> {
            h.assertTrue(h.getLevel().getGameTime() - fired == 19, "Edge sample must precede tick 20");
            h.assertTrue(shot.stopped() < 0 && end.getHealth() == 20 && Math.abs(shot.distance() - 30.4) < .001,
                    "Edge should be at 30.4 on tick 19, got " + shot.distance());
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(shot.stopped() - fired == 20 && shot.position().closerThan(waist.add(0, 0, 32), .0001)
                    && shot.distance() == 32, "Edge missed exact one-second endpoint " + shot.distance());
            for (var mob : List.of(first, left, right, end))
                h.assertTrue(mob.getHealth() == 9 && !mob.isOnFire(), "Edge must hit each target once at waist height");
            for (var mob : List.of(outside, over, beyond))
                h.assertTrue(mob.getHealth() == 20, "Edge exceeded the sweep");
            h.assertTrue(PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Wrong school or repeated training");
        });
        h.runAfterDelay(31, () -> {
            h.assertTrue(shot.isRemoved(), "Edge fragments outlived the fade");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_drops")
    public static void edgeCutsFiveSoftCellsAndDropsAcrossAirGaps(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = START.south(4);
        var materials = List.of(Blocks.DIRT, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_LEAVES, Blocks.GRAVEL);
        for (int i = -3; i <= 3; i++) {
            var pos = wall.offset(i, 0, 0);
            h.setBlock(pos.below(), Blocks.STONE);
            h.setBlock(pos, Math.abs(i) > 2 ? Blocks.STONE : materials.get(i + 2));
            h.setBlock(pos.above(), Blocks.OAK_PLANKS);
        }
        h.setBlock(wall.south(2), Blocks.SPRUCE_PLANKS);
        var target = dummy(h, wall.south(4));
        h.setBlock(wall.south(6), Blocks.STONE);
        var shot = cast(h, p, 6);
        h.runAfterDelay(7, () -> {
            for (int x = -2; x <= 2; x++) {
                var pos = wall.offset(x, 0, 0);
                h.assertTrue(h.getBlockState(pos).isAir() && h.getBlockState(pos.above()).is(Blocks.OAK_PLANKS)
                        && h.getBlockState(pos.below()).is(Blocks.STONE), "Wrong waist cut at column " + x);
            }
            h.assertTrue(h.getBlockState(wall.south(2)).isAir() && shot.distance() == 9.5 && target.getHealth() == 9,
                    "Failed to cross a second single wall or hit the target");
            for (var item : List.of(Items.DIRT, Items.OAK_LOG, Items.OAK_PLANKS, Items.SPRUCE_PLANKS))
                h.assertTrue(drops(h, wall, item) == 1, "Single-wall cut missing or doubled drop " + item);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_thickness")
    public static void edgeNeverShavesTheFrontOfAThickWall(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = START.south(5);
        for (int i = -2; i <= 2; i++) {
            h.setBlock(wall.offset(i, 0, 0), Blocks.OAK_PLANKS);
            h.setBlock(wall.offset(i, 0, 1), Blocks.DIRT);
        }
        var after = dummy(h, START.south(8));
        var shot = cast(h, p, 6);
        h.runAfterDelay(6, () -> {
            for (int i = -2; i <= 2; i++)
                h.assertTrue(h.getBlockState(wall.offset(i, 0, 0)).is(Blocks.OAK_PLANKS)
                        && h.getBlockState(wall.offset(i, 0, 1)).is(Blocks.DIRT), "Thick wall lost a layer");
            h.assertTrue(shot.distance() == 4.5 && shot.stopped() >= 0 && after.getHealth() == 20
                    && drops(h, wall, Items.OAK_PLANKS) == 0, "Thick wall did not stop the whole edge");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_diagonal")
    public static void edgeDiagonalBackerAndSingleLayer(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setYRot(-45);
        var thin = START.offset(2, 0, 2);
        var wall = START.offset(4, 0, 4);
        h.setBlock(thin, Blocks.DIRT);
        h.setBlock(wall, Blocks.BIRCH_LOG);
        h.setBlock(wall.offset(1, 0, 1), Blocks.OAK_PLANKS);
        var shot = cast(h, p, 6);
        h.runAfterDelay(6, () -> {
            h.assertTrue(h.getBlockState(thin).isAir() && h.getBlockState(wall).is(Blocks.BIRCH_LOG)
                    && h.getBlockState(wall.offset(1, 0, 1)).is(Blocks.OAK_PLANKS)
                    && Math.abs(shot.distance() - 3.5 * Math.sqrt(2)) < .0001, "Diagonal layer count was axis-aligned");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_tip")
    public static void edgeBlockedTipStopsBothWingsAndNewCoverWins(GameTestHelper h) {
        var p = caster(h, SILENT);
        var near = dummy(h, START.south(5));
        var after = dummy(h, START.south(7).east(2));
        h.setBlock(START.south(7), Blocks.OAK_LOG);
        var shot = cast(h, p, 6);
        h.runAfterDelay(2, () -> h.setBlock(START.south(6).west(2), Blocks.STONE));
        h.runAfterDelay(6, () -> {
            h.assertTrue(shot.stopped() >= 0 && shot.distance() == 5.5 && near.getHealth() == 9
                    && after.getHealth() == 20 && h.getBlockState(START.south(7)).is(Blocks.OAK_LOG),
                    "Stone at one tip failed to stop both wings");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_barrier")
    public static void edgeCrossesBothSealWallsFromTheReleasePoint(GameTestHelper h) {
        var p = caster(h, SILENT);
        var at = p.position().add(0, 0, 9);
        var seal = seal(h, at, UUID.randomUUID());
        var inside = dummy(h, START.south(9));
        var outside = dummy(h, START.south(15));
        h.setBlock(START.south(17), Blocks.DIAMOND_ORE);
        var shot = cast(h, p, 6);
        p.setPos(at.add(2, 0, 0));
        h.runAfterDelay(12, () -> {
            boolean kept = seal.equals(ConfinementData.inside(p));
            remove(h, seal);
            h.assertTrue(kept && inside.getHealth() == 9 && outside.getHealth() == 9 && shot.distance() == 16.5
                    && h.getBlockState(START.south(17)).is(Blocks.DIAMOND_ORE),
                    "Cast origin lost, seal opened, or ore cut");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_claim")
    public static void edgeCancelledBreakStopsBeforeAnyLaterDrop(GameTestHelper h) {
        protectedBlock(h, false);
    }

    @GameTest(template = "gametest_fortress", batch = "edge_claim")
    public static void edgeEventCannotSwapInAnUnapprovedBlock(GameTestHelper h) {
        protectedBlock(h, true);
    }

    private static void protectedBlock(GameTestHelper h, boolean swap) {
        var p = caster(h, SILENT);
        var wall = START.south(5).west(2);
        h.setBlock(wall, Blocks.DIRT);
        h.setBlock(START.south(6), Blocks.OAK_LOG);
        var target = dummy(h, START.south(7));
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        Consumer<BlockEvent.BreakEvent> guard = e -> {
            if (e.getPlayer() != p || !e.getPos().equals(h.absolutePos(wall))) return;
            calls.incrementAndGet();
            if (swap) h.setBlock(wall, Blocks.STONE);
            else e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(guard);
        var shot = cast(h, p, 6);
        h.runAfterDelay(6, () -> {
            NeoForge.EVENT_BUS.unregister(guard);
            h.assertTrue(calls.get() == 1 && h.getBlockState(wall).is(swap ? Blocks.STONE : Blocks.DIRT)
                    && h.getBlockState(START.south(6)).is(Blocks.OAK_LOG) && target.getHealth() == 20
                    && shot.distance() == 4.5 && drops(h, wall, Items.DIRT) == 0,
                    "Ignored break veto or replaced state");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_container")
    public static void edgeCannotCutStorageOrBypassBuildPermission(GameTestHelper h) {
        var a = caster(h, SILENT);
        var b = player(h, a.position().add(0, 3, 0), Spell.ICICLE_EDGE, SILENT);
        b.getAbilities().mayBuild = false;
        var chest = START.south(4);
        h.setBlock(chest, Blocks.BARREL);
        h.setBlock(chest.above(3), Blocks.DIRT);
        var s = cast(h, a, 6);
        var denied = cast(h, b, 6);
        h.runAfterDelay(6, () -> {
            h.assertTrue(h.getBlockState(chest).is(Blocks.BARREL) && h.getBlockState(chest.above(3)).is(Blocks.DIRT)
                    && s.stopped() >= 0 && s.distance() < 4 && denied.distance() == 3.5
                    && drops(h, chest, Items.DIRT) == 0, "Container or build protection bypassed");
            h.succeed();
        });
    }
}
