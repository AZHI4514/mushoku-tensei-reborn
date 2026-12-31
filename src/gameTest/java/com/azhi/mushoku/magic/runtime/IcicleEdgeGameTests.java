package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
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

    private static final BlockPos EYE_ROW = START.above();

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
    public static void edgeEyeLevelTipsPierceOnceAndExpire(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        var eye = p.getEyePosition();
        var first = dummy(h, START.south(4));
        var left = dummy(h, START.south(7).west(2));
        var right = dummy(h, START.south(8).east(2));
        var outside = dummy(h, START.south(7).west(3));
        var over = dummy(h, START.south(9).above(2));
        var end = dummy(h, START.south(32));
        var beyond = dummy(h, START.south(33));
        var shot = cast(h, p, 160);
        long fired = h.getLevel().getGameTime();
        h.assertTrue(shot.position().equals(eye) && shot.distance() == 0, "Expected launch at eye height");
        p.setYRot(90);
        p.setXRot(90);
        h.runAfterDelay(4, () -> {
            h.assertTrue(first.getHealth() == 9, "Missing 11 damage before redirect");
            first.invulnerableTime = 0;
            first.setPos(eye.add(0, -.8, 11));
        });
        h.runAfterDelay(19, () -> {
            h.assertTrue(h.getLevel().getGameTime() - fired == 19, "Edge sample must precede tick 20");
            h.assertTrue(shot.stopped() < 0 && end.getHealth() == 20 && Math.abs(shot.distance() - 30.4) < .001,
                    "Edge should be at 30.4 on tick 19, got " + shot.distance());
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(shot.stopped() - fired == 20 && shot.position().closerThan(eye.add(0, 0, 32), .0001)
                    && shot.distance() == 32, "Edge missed exact one-second endpoint " + shot.distance());
            for (var mob : List.of(first, left, right, end))
                h.assertTrue(mob.getHealth() == 9 && !mob.isOnFire(), "Edge must hit each target once at eye height");
            for (var mob : List.of(outside, over, beyond))
                h.assertTrue(mob.getHealth() == 20, "Edge exceeded the sweep");
            h.assertTrue(PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Wrong school or repeated training");
        });
        h.runAfterDelay(31, () -> {
            h.assertTrue(shot.isRemoved(), "Edge fragments outlived the fade");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_aim")
    public static void edgeLocksTheEyeRayAtRelease(GameTestHelper h) {
        for (int pitch : new int[]{-35, 25, -90, 90}) {
            var p = caster(h, SILENT);
            PlayerChants.start(p);
            advance(p, 5);
            p.setYRot(-37);
            p.setXRot(pitch);
            var eye = p.getEyePosition();
            var expected = eye.add(p.getLookAngle().scale(3.2));
            advance(p, 1);
            var edge = shots(p).getFirst();
            h.assertTrue(edge.position().equals(eye), "Icicle Edge did not launch from the eye");
            p.setXRot(0);
            p.setYRot(0);
            h.runAfterDelay(2, () -> {
                h.assertTrue(Math.abs(edge.distance() - 3.2) < .001 && edge.position().closerThan(expected, .001),
                        "Icicle Edge missed release crosshair at " + pitch + ": " + edge.position() + " vs " + expected);
                edge.discard();
                if (pitch == 90) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_exodus", batch = "edge_climb")
    public static void edgeCutsAboveEyeAndStopsAtRaisedTip(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setXRot((float) -Math.toDegrees(Math.atan(.5)));
        var thin = START.south(4).above(3);
        var tip = START.south(8).above(5).east(2);
        h.setBlock(thin, Blocks.OAK_PLANKS);
        h.setBlock(thin.below(), Blocks.STONE);
        h.setBlock(tip, Blocks.STONE);
        var low = dummy(h, START.south(6));
        var high = dummy(h, START.south(6).above(4));
        var behind = dummy(h, START.south(10).above(6));
        var edge = cast(h, p, 6);
        h.runAfterDelay(7, () -> {
            h.assertTrue(h.getBlockState(thin).isAir() && drops(h, thin, Items.OAK_PLANKS) == 1
                    && h.getBlockState(thin.below()).is(Blocks.STONE), "Missed the raised single layer");
            h.assertTrue(edge.stopped() >= 0 && Math.abs(edge.distance() - 7.5 * Math.sqrt(1.25)) < .001
                    && low.getHealth() == 20 && high.getHealth() == 9 && behind.getHealth() == 20,
                    "Tilted tip failed to stop the whole edge at " + edge.distance());
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_backing")
    public static void edgeCutsBothLayersAcrossHeightBoundaries(GameTestHelper h) {
        // At the shared face the ray is 3.915 blocks above the feet. Rounding the
        // direction to (+1 up, +1 south) would miss the second plank below that step.
        var p = caster(h, SILENT);
        p.setXRot((float) -Math.toDegrees(Math.atan(.51)));
        var wall = START.south(4).above(3);
        h.setBlock(wall, Blocks.OAK_PLANKS);
        h.setBlock(wall.south(), Blocks.OAK_PLANKS);
        var edge = cast(h, p, 6);
        // A shallower shot crosses the height boundary just inside the second cell.
        var other = caster(h, SILENT);
        other.setPos(other.position().add(9, 0, 0));
        other.setXRot((float) -Math.toDegrees(Math.atan(.3)));
        var step = wall.east(9).below();
        h.setBlock(step, Blocks.OAK_PLANKS);
        h.setBlock(step.south().above(), Blocks.OAK_PLANKS);
        var rising = cast(h, other, 6);
        h.runAfterDelay(5, () -> {
            h.assertTrue(h.getBlockState(step).isAir() && h.getBlockState(step.south().above()).isAir()
                    && rising.stopped() < 0 && drops(h, step, Items.OAK_PLANKS) == 2,
                    "Rising blade stopped at the step between successive planks");
            h.assertTrue(h.getBlockState(wall).isAir() && h.getBlockState(wall.south()).isAir()
                    && edge.stopped() < 0 && drops(h, wall, Items.OAK_PLANKS) == 2,
                    "Rising blade failed to cut both planks before crossing a height boundary");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_vertical")
    public static void edgeDivesThroughStackedFloorsToBedrock(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setPos(p.position().add(0, 4, 0));
        p.setXRot(90);
        var thin = START.above(3);
        var floor = START.east(2);
        h.setBlock(thin, Blocks.DIRT);
        h.setBlock(floor, Blocks.OAK_PLANKS);
        h.setBlock(floor.below(), Blocks.DIRT);
        h.setBlock(floor.below(2), Blocks.BEDROCK);
        var eye = p.getEyePosition();
        var edge = cast(h, p, 6);
        h.runAfterDelay(5, () -> {
            h.assertTrue(h.getBlockState(thin).isAir() && h.getBlockState(floor).isAir()
                    && h.getBlockState(floor.below()).isAir() && h.getBlockState(floor.below(2)).is(Blocks.BEDROCK)
                    && drops(h, floor, Items.DIRT) == 2 && drops(h, floor, Items.OAK_PLANKS) == 1
                    && edge.stopped() >= 0 && Math.abs(edge.getY() - h.absolutePos(floor.below()).getY()) < .001
                    && Math.abs(edge.getX() - eye.x) < .001 && Math.abs(edge.getZ() - eye.z) < .001,
                    "Vertical blade must cut both layers and stop at bedrock at " + edge.position());
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_drops")
    public static void edgeCutsFiveSoftCellsAndDropsAcrossAirGaps(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = EYE_ROW.south(4);
        var materials = List.of(Blocks.DIRT, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_LEAVES, Blocks.GRAVEL);
        for (int i = -3; i <= 3; i++) {
            var pos = wall.offset(i, 0, 0);
            h.setBlock(pos.below(), Blocks.STONE);
            h.setBlock(pos, Math.abs(i) > 2 ? Blocks.STONE : materials.get(i + 2));
            h.setBlock(pos.above(), Blocks.OAK_PLANKS);
        }
        h.setBlock(wall.south(2), Blocks.SPRUCE_PLANKS);
        var target = dummy(h, wall.south(4).below());
        h.setBlock(wall.south(6), Blocks.STONE);
        var shot = cast(h, p, 6);
        h.runAfterDelay(7, () -> {
            for (int x = -2; x <= 2; x++) {
                var pos = wall.offset(x, 0, 0);
                h.assertTrue(h.getBlockState(pos).isAir() && h.getBlockState(pos.above()).is(Blocks.OAK_PLANKS)
                        && h.getBlockState(pos.below()).is(Blocks.STONE), "Wrong eye-level cut at column " + x);
            }
            h.assertTrue(h.getBlockState(wall.south(2)).isAir() && shot.distance() == 9.5 && target.getHealth() == 9,
                    "Failed to cross a second single wall or hit the target");
            for (var item : List.of(Items.DIRT, Items.OAK_LOG, Items.OAK_PLANKS, Items.SPRUCE_PLANKS))
                h.assertTrue(drops(h, wall, item) == 1, "Single-wall cut missing or doubled drop " + item);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_thickness")
    public static void edgeCutsEveryRowAndStopsOnlyAtTheFirstStoneTip(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = EYE_ROW.south(3);
        for (int z = 0; z < 5; z++) for (int x = -2; x <= 2; x++)
            h.setBlock(wall.offset(x, 0, z), Blocks.OAK_PLANKS);
        var tip = wall.south(5).east(2);
        h.setBlock(tip, Blocks.STONE);
        h.setBlock(tip.west(4), Blocks.DIRT);
        h.setBlock(tip.south(), Blocks.OAK_LOG);
        var after = dummy(h, START.south(9));
        var shot = cast(h, p, 6);
        h.runAfterDelay(2, () -> {
            h.assertTrue(h.getBlockState(wall).isAir() && h.getBlockState(wall.south()).is(Blocks.OAK_PLANKS)
                    && shot.stopped() < 0, "Continuous wall must open one swept row at a time");
        });
        h.runAfterDelay(6, () -> {
            for (int z = 0; z < 5; z++) for (int x = -2; x <= 2; x++)
                h.assertTrue(h.getBlockState(wall.offset(x, 0, z)).isAir(), "Uncut plank at " + x + "/" + z);
            h.assertTrue(drops(h, wall.south(2), Items.OAK_PLANKS) == 25, "Expected exactly 25 plank drops");
            h.assertTrue(shot.distance() == 7.5 && shot.stopped() >= 0 && after.getHealth() == 20
                    && h.getBlockState(tip).is(Blocks.STONE) && h.getBlockState(tip.west(4)).is(Blocks.DIRT)
                    && h.getBlockState(tip.south()).is(Blocks.OAK_LOG), "Blocked tip let the opposite wing through");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_end")
    public static void edgeCutsFullWidthThroughTheExactRangeAndNoFarther(GameTestHelper h) {
        var p = caster(h, SILENT);
        // Align the eye with a grid plane so that the last front face lies exactly 32 blocks away.
        p.setPos(p.position().add(0, 0, .5));
        var first = EYE_ROW.south(2);
        for (int z = 0; z <= 32; z++) for (int x = -2; x <= 2; x++)
            h.setBlock(first.offset(x, 0, z), Blocks.GLASS);
        var shot = cast(h, p, 6);
        h.runAfterDelay(19, () -> {
            h.assertTrue(shot.stopped() < 0 && h.getBlockState(first.south(29)).isAir()
                    && h.getBlockState(first.south(30)).is(Blocks.GLASS), "Incorrect cut front before final tick");
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(shot.stopped() >= 0 && shot.distance() == 32, "The blade lost range in glass");
            for (int z = 0; z <= 32; z++) for (int x = -2; x <= 2; x++) {
                var state = h.getBlockState(first.offset(x, 0, z));
                h.assertTrue(z < 32 ? state.isAir() : state.is(Blocks.GLASS), "Wrong range at " + x + "/" + (z + 1));
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_yaw")
    public static void obliqueEdgeCutsBothPlanksOnTheSameRay(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setYRot(-30);
        // At the shared face z = 3.5 the centre ray is x = 2.02, inside both planks.
        var wall = EYE_ROW.offset(2, 0, 3);
        h.setBlock(wall, Blocks.OAK_PLANKS);
        h.setBlock(wall.south(), Blocks.OAK_PLANKS);
        var behind = dummy(h, START.offset(4, 0, 7));
        var edge = cast(h, p, 6);
        h.runAfterDelay(6, () -> {
            h.assertTrue(h.getBlockState(wall).isAir() && h.getBlockState(wall.south()).isAir()
                    && drops(h, wall, Items.OAK_PLANKS) == 2 && behind.getHealth() == 9
                    && edge.stopped() < 0, "Oblique shot failed to pierce both planks: "
                    + h.getBlockState(wall) + " / " + h.getBlockState(wall.south())
                    + ", drops=" + drops(h, wall, Items.OAK_PLANKS) + ", health=" + behind.getHealth());
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_yaw")
    public static void obliqueEdgeStillCutsThinRowsAcrossAnAirGap(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setYRot(-30);
        var wall = EYE_ROW.offset(2, 0, 3);
        h.setBlock(wall, Blocks.OAK_PLANKS);
        h.setBlock(wall.east(), Blocks.OAK_PLANKS);
        h.setBlock(wall.east().south(2), Blocks.OAK_PLANKS);
        var target = dummy(h, START.offset(4, 0, 7));
        var edge = cast(h, p, 6);
        h.runAfterDelay(6, () -> {
            h.assertTrue(h.getBlockState(wall).isAir() && h.getBlockState(wall.east()).isAir()
                    && h.getBlockState(wall.east().south(2)).isAir()
                    && drops(h, wall, Items.OAK_PLANKS) == 3 && target.getHealth() == 9
                    && edge.stopped() < 0, "Side-by-side planks or separated rows counted as a thick wall");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_diagonal")
    public static void edgeDiagonalCutsRightUpToObsidian(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setYRot(-45);
        var thin = EYE_ROW.offset(2, 0, 2);
        var wall = EYE_ROW.offset(4, 0, 4);
        h.setBlock(thin, Blocks.DIRT);
        h.setBlock(wall, Blocks.BIRCH_LOG);
        h.setBlock(wall.offset(1, 0, 1), Blocks.OAK_PLANKS);
        h.setBlock(wall.offset(2, 0, 2), Blocks.OBSIDIAN);
        var shot = cast(h, p, 6);
        h.runAfterDelay(6, () -> {
            h.assertTrue(h.getBlockState(thin).isAir() && h.getBlockState(wall).isAir()
                    && h.getBlockState(wall.offset(1, 0, 1)).isAir()
                    && h.getBlockState(wall.offset(2, 0, 2)).is(Blocks.OBSIDIAN) && shot.stopped() >= 0
                    && Math.abs(shot.distance() - 5.5 * Math.sqrt(2)) < .0001, "Wrong diagonal obsidian stop");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_hand")
    public static void edgeUsesBareHandsInSurvival(GameTestHelper h) { emptyHand(h, GameType.SURVIVAL); }

    @GameTest(template = "gametest_exodus", batch = "edge_hand")
    public static void edgeUsesBareHandsInCreative(GameTestHelper h) { emptyHand(h, GameType.CREATIVE); }

    private static void emptyHand(GameTestHelper h, GameType mode) {
        var p = caster(h, SILENT);
        p.gameMode.changeGameModeForPlayer(mode);
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        p.setItemInHand(InteractionHand.MAIN_HAND, pick);
        var glass = EYE_ROW.south(3);
        h.setBlock(glass, Blocks.GLASS);
        h.setBlock(glass.south(2), Blocks.CRAFTING_TABLE);
        h.setBlock(glass.south(3), Blocks.DIRT);
        h.setBlock(glass.south(4), Blocks.DIAMOND_ORE);
        h.setBlock(glass.south(5), Blocks.OAK_PLANKS);
        var shot = cast(h, p, 6);
        h.runAfterDelay(6, () -> {
            h.assertTrue(p.gameMode.getGameModeForPlayer() == mode && h.getBlockState(glass).isAir()
                    && drops(h, glass, Items.GLASS) == 0, "Glass must break without Silk Touch loot in " + mode);
            h.assertTrue(h.getBlockState(glass.south(2)).isAir() && h.getBlockState(glass.south(3)).isAir()
                    && drops(h, glass.south(2), Items.CRAFTING_TABLE) == 1 && drops(h, glass.south(2), Items.DIRT) == 1,
                    "Bare-hand drops lost before the ore in " + mode);
            h.assertTrue(shot.stopped() >= 0 && shot.distance() == 6.5 && pick.getDamageValue() == 0
                    && h.getBlockState(glass.south(4)).is(Blocks.DIAMOND_ORE)
                    && h.getBlockState(glass.south(5)).is(Blocks.OAK_PLANKS),
                    "Held pickaxe bypassed the ore stop in " + mode);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_shapes")
    public static void edgeCutsOutlinesAndWaterloggedWoodButPreservesWater(GameTestHelper h) {
        var p = caster(h, SILENT);
        var torch = EYE_ROW.south(2);
        h.setBlock(torch.below(), Blocks.STONE);
        h.setBlock(torch, Blocks.TORCH);
        var water = EYE_ROW.south(6);
        h.setBlock(water, Blocks.WATER);
        h.setBlock(water.south(), Blocks.OAK_SLAB.defaultBlockState()
                .setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP)
                .setValue(BlockStateProperties.WATERLOGGED, true));
        h.setBlock(water.south(2), Blocks.GLASS);
        var shot = cast(h, p, 6);
        h.runAfterDelay(5, () -> {
            h.assertTrue(h.getBlockState(torch).isAir() && drops(h, torch, Items.TORCH) == 1,
                    "Non-solid torch outline was missed");
            h.assertTrue(h.getBlockState(water).is(Blocks.WATER) && h.getBlockState(water.south()).is(Blocks.WATER)
                    && drops(h, water, Items.OAK_SLAB) == 1 && h.getBlockState(water.south(2)).isAir()
                    && shot.stopped() < 0, "Fluid or waterlogged slab stopped the blade");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_neighbors")
    public static void connectedPanesCannotStopTheBladeWhenTheirShapeChanges(GameTestHelper h) {
        var p = caster(h, SILENT);
        var row = EYE_ROW.south(4);
        for (int x = -2; x <= 2; ++x) h.setBlock(row.east(x), Blocks.GLASS_PANE);
        h.setBlock(row.south(), Blocks.DIRT);
        var shot = cast(h, p, 6);
        h.runAfterDelay(4, () -> {
            for (int x = -2; x <= 2; ++x)
                h.assertTrue(h.getBlockState(row.east(x)).isAir(), "Neighbour update stopped blade at pane " + x);
            h.assertTrue(shot.stopped() < 0 && h.getBlockState(row.south()).isAir()
                    && drops(h, row, Items.DIRT) == 1, "Changed pane blocked later cuts");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_neighbors")
    public static void edgeRechecksIronBarsAfterTheirConnectingPaneBreaks(GameTestHelper h) {
        var p = caster(h, SILENT);
        var bars = EYE_ROW.south(6);
        var plank = bars.east(2);
        h.setBlock(bars, Blocks.IRON_BARS);
        h.setBlock(bars.north(), Blocks.GLASS_PANE);
        h.setBlock(plank, Blocks.OAK_PLANKS);
        h.setBlock(plank.south(), Blocks.DIRT);
        h.assertTrue(h.getBlockState(bars).getValue(BlockStateProperties.NORTH), "Missing initial bars connection");
        var shot = cast(h, p, 6);
        h.runAfterDelay(5, () -> {
            h.assertTrue(h.getBlockState(bars.north()).isAir() && h.getBlockState(bars).is(Blocks.IRON_BARS)
                    && !h.getBlockState(bars).getValue(BlockStateProperties.NORTH), "Bars did not retract");
            // Both contacts occur in tick four. The arm at 5.5 has disappeared, leaving the post at 5 + 15/16.
            h.assertTrue(shot.stopped() >= 0 && Math.abs(shot.distance() - 5.9375) < .0001
                    && h.getBlockState(plank).isAir() && drops(h, plank, Items.OAK_PLANKS) == 1
                    && h.getBlockState(plank.south()).is(Blocks.DIRT),
                    "Edge stopped at a vanished iron bar arm: distance=" + shot.distance()
                            + ", plank=" + h.getBlockState(plank));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "edge_tip")
    public static void edgeBlockedTipStopsBothWingsAndNewCoverWins(GameTestHelper h) {
        var p = caster(h, SILENT);
        var near = dummy(h, START.south(5));
        var after = dummy(h, START.south(7).east(2));
        h.setBlock(EYE_ROW.south(7), Blocks.OAK_LOG);
        var shot = cast(h, p, 6);
        h.runAfterDelay(2, () -> h.setBlock(EYE_ROW.south(6).west(2), Blocks.STONE));
        h.runAfterDelay(6, () -> {
            h.assertTrue(shot.stopped() >= 0 && shot.distance() == 5.5 && near.getHealth() == 9
                    && after.getHealth() == 20 && h.getBlockState(EYE_ROW.south(7)).is(Blocks.OAK_LOG),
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
        h.setBlock(EYE_ROW.south(17), Blocks.DIAMOND_ORE);
        var shot = cast(h, p, 6);
        p.setPos(at.add(2, 0, 0));
        h.runAfterDelay(12, () -> {
            boolean kept = seal.equals(ConfinementData.inside(p));
            remove(h, seal);
            h.assertTrue(kept && inside.getHealth() == 9 && outside.getHealth() == 9 && shot.distance() == 16.5
                    && h.getBlockState(EYE_ROW.south(17)).is(Blocks.DIAMOND_ORE),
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
        var wall = EYE_ROW.south(5).west(2);
        h.setBlock(wall, Blocks.DIRT);
        h.setBlock(EYE_ROW.south(6), Blocks.OAK_LOG);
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
                    && h.getBlockState(EYE_ROW.south(6)).is(Blocks.OAK_LOG) && target.getHealth() == 20
                    && shot.distance() == 4.5 && drops(h, wall, Items.DIRT) == 0,
                    "Ignored break veto or replaced state");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_claim")
    public static void edgeVetoAtWestTipSparesTheOppositeWing(GameTestHelper h) {
        vetoAtTip(h, -2);
    }

    @GameTest(template = "gametest_fortress", batch = "edge_claim")
    public static void edgeVetoAtEastTipSparesTheOppositeWing(GameTestHelper h) {
        vetoAtTip(h, 2);
    }

    private static void vetoAtTip(GameTestHelper h, int offset) {
        var p = caster(h, SILENT);
        var row = EYE_ROW.south(5);
        h.setBlock(row.north(), Blocks.DIRT);
        h.setBlock(row.west(2), Blocks.OAK_PLANKS);
        h.setBlock(row.east(2), Blocks.OAK_PLANKS);
        Consumer<BlockEvent.BreakEvent> guard = e -> {
            if (e.getPlayer() == p && e.getPos().equals(h.absolutePos(row.east(offset)))) e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(guard);
        var shot = cast(h, p, 6);
        h.runAfterDelay(5, () -> {
            NeoForge.EVENT_BUS.unregister(guard);
            h.assertTrue(h.getBlockState(row.north()).isAir() && shot.distance() == 4.5
                    && h.getBlockState(row.west(2)).is(Blocks.OAK_PLANKS)
                    && h.getBlockState(row.east(2)).is(Blocks.OAK_PLANKS) && drops(h, row, Items.OAK_PLANKS) == 0,
                    "Protection veto cut the opposite wing at the same distance: " + h.getBlockState(row.east(-offset)));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "edge_container")
    public static void edgeCannotCutStorageOrBypassBuildPermission(GameTestHelper h) {
        var a = caster(h, SILENT);
        var b = player(h, a.position().add(0, 3, 0), Spell.ICICLE_EDGE, SILENT);
        b.getAbilities().mayBuild = false;
        var chest = EYE_ROW.south(4);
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
