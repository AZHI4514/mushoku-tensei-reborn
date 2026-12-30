package com.azhi.mushoku.magic.runtime;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class FloodOriginGameTests {
    private static final BlockPos FEET = new BlockPos(13, 4, 8);

    private static FakePlayer onFlatGround(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "FloodOrigin"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        player.setYRot(0);
        // Leave room behind the caster too. A drop there changes vanilla's choice of flow direction.
        for (int x = -10; x <= 10; x++) for (int z = -7; z <= 22; z++)
            h.setBlock(FEET.offset(x, -1, z), Blocks.STONE);
        return player;
    }

    private static void dry(GameTestHelper h, BlockPos feet) {
        for (int y = 0; y < 2; y++) {
            var state = h.getBlockState(feet.above(y));
            h.assertTrue(state.isAir(), "Flood entered launch footprint at " + feet.above(y)
                    + " tick " + h.getTick() + " state " + state);
        }
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 430)
    public static void floodLeavesLaunchDryThroughRunoff(GameTestHelper h) {
        var caster = onFlatGround(h);
        h.assertTrue(FloodFlush.launch(caster), "Launch failed");
        h.assertTrue(h.getBlockState(FEET.south()).getFluidState().isSource()
                && h.getBlockState(FEET.south(2)).isAir(), "Wave must start exactly one block ahead");
        h.onEachTick(() -> dry(h, FEET));
        h.runAfterDelay(15, () -> {
            var side = h.getBlockState(FEET.east()).getFluidState();
            h.assertTrue(!side.isEmpty() && !side.isSource(), "No ordinary runoff beside the caster");
        });
        h.runAfterDelay(123, () -> h.assertTrue(!h.getBlockState(FEET.south()).getFluidState().isSource(),
                "Near source outlived its lease"));
        // Removing the last source does not instantly clear the falling and flowing levels around it.
        h.runAfterDelay(400, () -> {
            for (var pos : new BlockPos[]{FEET.south(), FEET.east(), FEET.west(), FEET.north()}) {
                var state = h.getBlockState(pos);
                h.assertTrue(state.getFluidState().isEmpty(), "Runoff did not recede at " + pos + " " + state);
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void floodStartsBeyondOccupiedCorner(GameTestHelper h) {
        var caster = onFlatGround(h);
        caster.setPos(caster.position().add(.45, 0, .45));
        caster.setYRot(-45);
        h.assertTrue(FloodFlush.launch(caster), "Diagonal launch failed");
        Runnable check = () -> {
            dry(h, FEET);
            dry(h, FEET.east());
            dry(h, FEET.south());
            dry(h, FEET.south().east());
        };
        check.run();
        h.assertTrue(h.getBlockState(FEET.south(2).east(2)).getFluidState().isSource(),
                "First free diagonal cell did not receive a source");
        // Moving away must not move the protected area or stop the wave.
        caster.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET.south(3).east(3))));
        h.onEachTick(check);
        h.runAfterDelay(25, () -> {
            h.assertTrue(h.getBlockState(FEET.south(3).east(3)).getFluidState().isSource(),
                    "Protection followed the caster");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void floodDoesNotBlockUnrelatedWater(GameTestHelper h) {
        var caster = onFlatGround(h);
        h.assertTrue(FloodFlush.launch(caster), "Launch failed");
        h.runAfterDelay(12, () -> {
            dry(h, FEET);
            h.setBlock(FEET.north(), Blocks.WATER);
        });
        h.runAfterDelay(24, () -> {
            h.assertTrue(!h.getBlockState(FEET).getFluidState().isEmpty()
                    && !FloodWater.get(h.getLevel()).owns(h.absolutePos(FEET)),
                    "An independent source must still flow into the same spot");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 180)
    public static void thawedIceIsNotRunoffOrLeasedWater(GameTestHelper h) {
        var caster = onFlatGround(h);
        var ice = FEET.north();
        h.setBlock(ice, Blocks.BLUE_ICE);
        h.assertTrue(FloodFlush.launch(caster), "Launch failed");
        var level = h.getLevel();
        var water = FloodWater.get(level);
        var spring = h.absolutePos(ice);
        h.runAfterDelay(12, () -> {
            dry(h, FEET);
            caster.setYRot(180);
            caster.setXRot(45);
            h.assertTrue(HeatHandCast.melt(caster).orElseThrow().equals(spring)
                    && !water.owns(spring), "Thaw was claimed by an active wave");
        });
        h.runAfterDelay(24, () -> h.assertTrue(!h.getBlockState(FEET).getFluidState().isEmpty(),
                "The wave blocked independent meltwater from the other side"));
        h.runAfterDelay(130, () -> {
            h.assertTrue(h.getBlockState(ice).getFluidState().isSource() && !water.owns(spring)
                    && !water.owns(h.absolutePos(FEET.south())), "Draining the wave lost meltwater or retained leases");
            h.succeed();
        });
    }
}
