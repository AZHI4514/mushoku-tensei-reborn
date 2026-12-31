package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class HealingTrunkGameTests {
    @GameTest(template = "gametest_fortress")
    public static void diagonalBaseOfDarkOakSpanningFourChunks(GameTestHelper h) {
        var level = h.getLevel();
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Forester"));
        var root = new ChunkPos(h.absolutePos(new BlockPos(8, 4, 8))).getBlockAt(15, 200, 15);
        var diagonal = root.south().east();
        for (var pos : BlockPos.betweenClosed(root, diagonal)) {
            level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(pos, Blocks.DARK_OAK_SAPLING.defaultBlockState());
        }
        h.assertTrue(TreeGrower.DARK_OAK.growTree(level, level.getChunkSource().getGenerator(), root,
                level.getBlockState(root), RandomSource.create(37)), "Missing 2x2 oak");
        p.setPos(Vec3.atBottomCenterOf(diagonal.north(4)));
        p.setYRot(0);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 4)));
        h.assertTrue(p.gameMode.destroyBlock(root), "Missing first cut");
        var states = TreeHistory.get(level, root);
        h.assertTrue(states != null && states.size() > 80 && states.get(diagonal).is(Blocks.DARK_OAK_LOG)
                && states.keySet().stream().map(ChunkPos::new).distinct().count() == 4, "Missing cross-chunk sample");
        try {
            states.keySet().forEach(pos -> level.removeBlock(pos, false));
            h.assertTrue(HealingCast.cast(p, SpellMode.TREE, false), "Missed diagonal base of four-chunk tree");
            h.assertTrue(states.entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()) == e.getValue()),
                    "Incomplete dark oak restoration");
        } finally {
            states.keySet().forEach(pos -> level.removeBlock(pos, false));
            for (var pos : BlockPos.betweenClosed(root, diagonal)) level.removeBlock(pos.below(), false);
            TreeHistory.forget(level, root);
        }
        h.succeed();
    }
}
