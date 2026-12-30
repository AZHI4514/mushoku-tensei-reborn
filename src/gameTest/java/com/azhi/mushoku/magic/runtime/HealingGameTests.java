package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SpellMode;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.HealingTestSupport.BASE;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.cast;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.caster;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.grow;
import static com.azhi.mushoku.magic.runtime.HealingTestSupport.paid;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class HealingGameTests {
    @GameTest(template = "gametest_fortress")
    public static void selfCapsAndRejectsEmptyCasts(GameTestHelper h) {
        var p = caster(h);
        cast(p, SpellMode.SELF);
        p.setHealth(11);
        cast(p, SpellMode.FIREWORKS);
        cast(p, SpellMode.OTHER);
        PlayerChants.start(p, SpellMode.SELF);
        PlayerChants.interrupt(p);
        paid(h, p, 0);
        cast(p, SpellMode.SELF);
        h.assertTrue(p.getHealth() == 17, "Self must heal exactly six");
        cast(p, SpellMode.SELF);
        h.assertTrue(p.getHealth() == 20, "Health must cap at maximum");
        p.setHealth(1);
        cast(p, SpellMode.SELF);
        h.assertTrue(p.getHealth() == 1, "Cast below mana cost");
        paid(h, p, 2);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void otherStopsAtWallAndFiveBlocks(GameTestHelper h) {
        var p = caster(h);
        var mob = h.spawn(EntityType.ZOMBIE, BASE);
        mob.setHealth(2);
        mob.setNoAi(true);
        var eye = p.getEyePosition();
        mob.setPos(eye.x, p.getY(), eye.z + 5.001 + mob.getBbWidth() / 2);
        cast(p, SpellMode.OTHER);
        paid(h, p, 0);
        mob.setPos(eye.x, p.getY(), eye.z + 5 + mob.getBbWidth() / 2);
        h.setBlock(BASE.above(), Blocks.GLASS);
        cast(p, SpellMode.OTHER);
        paid(h, p, 0);
        h.setBlock(BASE.above(), Blocks.AIR);
        cast(p, SpellMode.OTHER);
        h.assertTrue(mob.getHealth() == 8, "Hostile at exactly five blocks was missed");
        var pig = h.spawn(EntityType.PIG, BASE.above());
        pig.setHealth(1);
        cast(p, SpellMode.OTHER);
        h.assertTrue(pig.getHealth() == 7 && mob.getHealth() == 8, "Nearest animal not healed");
        paid(h, p, 2);
        h.succeed();
    }

    private static void fell(GameTestHelper h, ServerPlayer p, Map<BlockPos, BlockState> states) {
        var root = h.absolutePos(BASE);
        h.assertTrue(p.gameMode.destroyBlock(root) && h.getLevel().isEmptyBlock(root), "First chop failed");
        var original = TreeHistory.get(h.getLevel(), root);
        h.assertTrue(states.equals(original), "Snapshot did not cover generated tree " + states.size()
                + " got " + (original == null ? "none" : original.size()));
        states.forEach((pos, state) -> {
            if (state.is(BlockTags.LOGS)) p.gameMode.destroyBlock(pos);
            else h.getLevel().removeBlock(pos, false);
        });
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 3)));
    }

    private static void roundTrip(GameTestHelper h, boolean planted) {
        var p = caster(h);
        var states = grow(h, planted);
        var root = h.absolutePos(BASE);
        var added = root.east();
        h.getLevel().setBlockAndUpdate(added, Blocks.OAK_LOG.defaultBlockState());
        fell(h, p, states);
        p.gameMode.destroyBlock(added);
        cast(p, SpellMode.TREE);
        paid(h, p, 1);
        h.assertTrue(h.getLevel().isEmptyBlock(added), "Attached hand-built log was cloned");
        states.forEach((pos, state) -> h.assertTrue(h.getLevel().getBlockState(pos).equals(state),
                "Restored shape or state mismatch at " + pos));
        h.assertTrue(TreeHistory.get(h.getLevel(), root) == null, "Repair left active snapshot");
        p.gameMode.destroyBlock(root.above());
        cast(p, SpellMode.TREE);
        h.assertTrue(h.getLevel().getBlockState(root.above()).is(Blocks.OAK_LOG), "Second harvest failed");
        paid(h, p, 2);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void generatedTreeAndSecondHarvest(GameTestHelper h) { roundTrip(h, false); }

    @GameTest(template = "gametest_fortress")
    public static void plantedTreeAndSecondHarvest(GameTestHelper h) { roundTrip(h, true); }

    @GameTest(template = "gametest_fortress")
    public static void handBuiltLookalikeHasNoHistory(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(BASE.below(), Blocks.DIRT);
        for (int y = 0; y < 4; y++) h.setBlock(BASE.above(y), Blocks.OAK_LOG);
        h.setBlock(BASE.above(4), Blocks.OAK_LEAVES);
        var root = h.absolutePos(BASE);
        p.gameMode.destroyBlock(root);
        cast(p, SpellMode.TREE);
        h.assertTrue(h.getLevel().isEmptyBlock(root) && TreeHistory.get(h.getLevel(), root) == null, "Hand-built tree acquired provenance");
        paid(h, p, 0);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void replacedLogCannotBecomeNatural(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, false);
        var root = h.absolutePos(BASE);
        h.getLevel().removeBlock(root, false);
        h.assertTrue(states.equals(TreeHistory.get(h.getLevel(), root)), "Non-player loss was not recorded");
        h.setBlock(BASE, Blocks.OAK_LOG);
        // End the original repair window. Removing the hand-built copy cannot open a new one.
        TreeHistory.forget(h.getLevel(), root);
        p.gameMode.destroyBlock(root);
        h.assertTrue(TreeHistory.get(h.getLevel(), root) == null, "Replacement log inherited provenance");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void occupiedAndProtectedTreesFailAtomically(GameTestHelper h) {
        var p = caster(h);
        var states = grow(h, false);
        fell(h, p, states);
        var root = h.absolutePos(BASE);
        h.setBlock(BASE.above(), Blocks.OAK_LOG);
        cast(p, SpellMode.TREE);
        paid(h, p, 0);
        h.assertTrue(h.getLevel().isEmptyBlock(root) && h.getLevel().getBlockState(root.above()).is(Blocks.OAK_LOG),
                "Identical player log was adopted or overwritten");
        h.setBlock(BASE.above(), Blocks.AIR);
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
            if (event.getEntity() == p) {
                seen[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try { cast(p, SpellMode.TREE); }
        finally { NeoForge.EVENT_BUS.unregister(deny); }
        paid(h, p, 0);
        h.assertTrue(seen[0] && states.keySet().stream().allMatch(h.getLevel()::isEmptyBlock),
                "Veto must roll back every log and leaf");
        cast(p, SpellMode.TREE);
        paid(h, p, 1);
        h.succeed();
    }
}
