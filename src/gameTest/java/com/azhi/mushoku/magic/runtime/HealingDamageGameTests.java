package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SpellMode;
import java.util.Comparator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.HealingTestSupport.BASE;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.cast;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.caster;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.grow;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.paid;

/** No whole-tree felling or synthetic break event as a prerequisite for Healing. */
@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class HealingDamageGameTests {
    private static BlockPos outerLeaf(Map<BlockPos, BlockState> states) {
        return states.keySet().stream().filter(pos -> states.get(pos).is(BlockTags.LEAVES))
                .min(Comparator.<BlockPos>comparingInt(BlockPos::getZ).thenComparing(BlockPos::compareTo)).orElseThrow();
    }

    private static void restored(GameTestHelper h, ServerPlayer p, Map<BlockPos, BlockState> states, int count) {
        for (var entry : states.entrySet())
            h.assertTrue(h.getLevel().getBlockState(entry.getKey()) == entry.getValue(),
                    "Healing did not restore " + entry.getValue() + " at " + entry.getKey());
        h.assertTrue(TreeHistory.get(h.getLevel(), h.absolutePos(BASE)) == null, "Spent tree history survived");
        paid(h, p, count);
    }

    private static void singleLoss(GameTestHelper h, GameType mode, boolean planted) {
        var p = caster(h);
        p.setGameMode(mode);
        h.assertTrue(p.gameMode.getGameModeForPlayer() == mode, "Wrong player mode");
        var states = grow(h, planted);
        var level = h.getLevel();
        var leaf = outerLeaf(states);
        var root = h.absolutePos(BASE);
        h.assertTrue(p.gameMode.destroyBlock(leaf) && level.isEmptyBlock(leaf), "Leaf sample did not break");
        h.assertTrue(states.equals(TreeHistory.get(level, root)),
                mode + " single leaf did not record the original " + (planted ? "sapling tree" : "generated tree"));
        // Aim horizontally at the surviving trunk. No other block was removed.
        cast(p, SpellMode.TREE);
        restored(h, p, states, 1);

        h.assertTrue(p.gameMode.destroyBlock(root) && level.isEmptyBlock(root), "Log sample did not break");
        h.assertTrue(states.equals(TreeHistory.get(level, root)), mode + " single log lost the original tree");
        // Heal through the leaf just restored. Its provenance must have been reattached.
        p.setPos(Vec3.atBottomCenterOf(leaf.north(3)).add(0, -1, 0));
        cast(p, SpellMode.TREE);
        restored(h, p, states, 2);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void survivalGeneratedSingleLeafAndLog(GameTestHelper h) {
        singleLoss(h, GameType.SURVIVAL, false);
    }

    @GameTest(template = "gametest_fortress")
    public static void survivalPlantedSingleLeafAndLog(GameTestHelper h) {
        singleLoss(h, GameType.SURVIVAL, true);
    }

    @GameTest(template = "gametest_fortress")
    public static void creativeGeneratedSingleLeafAndLog(GameTestHelper h) {
        singleLoss(h, GameType.CREATIVE, false);
    }

    @GameTest(template = "gametest_fortress")
    public static void creativePlantedSingleLeafAndLog(GameTestHelper h) {
        singleLoss(h, GameType.CREATIVE, true);
    }

    @GameTest(template = "gametest_fortress")
    public static void naturalDecayThenLogKeepsFirstLoss(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, true);
        var level = h.getLevel();
        var root = h.absolutePos(BASE);
        var leaf = outerLeaf(states);
        var decay = states.get(leaf).setValue(LeavesBlock.DISTANCE, LeavesBlock.DECAY_DISTANCE);
        level.setBlockAndUpdate(leaf, decay);
        states.put(leaf, decay);
        h.assertTrue(TreeHistory.get(level, root) == null, "Distance update started a repair window");
        decay.randomTick(level, leaf, RandomSource.create(1));
        h.assertTrue(level.isEmptyBlock(leaf), "Leaf did not decay");
        var first = TreeHistory.get(level, root);
        h.assertTrue(states.equals(first), "Natural leaf decay did not record the original tree");
        level.removeBlock(root, false);
        h.assertTrue(first == TreeHistory.get(level, root), "Later loss replaced the first snapshot");
        cast(p, SpellMode.TREE);
        restored(h, p, states, 1);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void fireOnlyInsideMissingBlocks(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, false);
        var level = h.getLevel();
        var root = h.absolutePos(BASE);
        var outside = root.east();
        level.setBlockAndUpdate(outside.below(), Blocks.NETHERRACK.defaultBlockState());
        level.setBlockAndUpdate(outside, Blocks.FIRE.defaultBlockState());
        level.setBlockAndUpdate(root, Blocks.FIRE.defaultBlockState());
        h.assertTrue(level.getBlockState(root).is(Blocks.FIRE) && level.getBlockState(outside).is(Blocks.FIRE),
                "Missing inside or outside fire");
        h.assertTrue(states.equals(TreeHistory.get(level, root)), "Burned log did not record the original tree");
        cast(p, SpellMode.TREE);
        restored(h, p, states, 1);
        h.assertTrue(level.getBlockState(outside).is(Blocks.FIRE), "Healing put out an unrelated fire");
        level.removeBlock(outside, false);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void explosionDamagesCanopy(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, false);
        var level = h.getLevel();
        var leaf = outerLeaf(states);
        var centre = Vec3.atCenterOf(leaf);
        level.explode(null, centre.x, centre.y, centre.z, 1.0F, Level.ExplosionInteraction.TNT);
        h.assertTrue(level.isEmptyBlock(leaf), "Explosion missed the sample leaf");
        h.assertTrue(states.equals(TreeHistory.get(level, h.absolutePos(BASE))),
                "Explosion did not record the original tree");
        cast(p, SpellMode.TREE);
        restored(h, p, states, 1);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void gapAndWallAreNotTargets(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, false);
        var level = h.getLevel();
        var gap = h.absolutePos(BASE.above());
        h.assertTrue(p.gameMode.destroyBlock(gap) && level.isEmptyBlock(gap), "Missing trunk gap");
        cast(p, SpellMode.TREE);
        paid(h, p, 0);
        h.assertTrue(level.isEmptyBlock(gap), "Aiming through empty space healed the tree");
        var root = gap.below();
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight() - .5, 3)));
        level.setBlockAndUpdate(root.north(), Blocks.GLASS.defaultBlockState());
        cast(p, SpellMode.TREE);
        paid(h, p, 0);
        level.removeBlock(root.north(), false);
        cast(p, SpellMode.TREE);
        restored(h, p, states, 1);
        h.succeed();
    }
}
