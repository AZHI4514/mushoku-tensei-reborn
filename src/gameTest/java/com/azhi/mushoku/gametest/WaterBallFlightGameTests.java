package com.azhi.mushoku.gametest;

import com.azhi.mushoku.Mushoku;
import static com.azhi.mushoku.magic.core.WaterBallFlight.SPEED;
import com.azhi.mushoku.magic.runtime.WaterBallEntity;
import com.azhi.mushoku.registry.ModEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Mushoku.MOD_ID)
@PrefixGameTestTemplate(false)
public class WaterBallFlightGameTests {
    private static WaterBallEntity ball(GameTestHelper h, Vec3 origin, Vec3 motion) {
        return ball(h.getLevel(), origin, motion);
    }

    private static WaterBallEntity ball(ServerLevel level, Vec3 origin, Vec3 motion) {
        var b = ModEntities.WATER_BALL.get().create(level);
        b.setPos(origin);
        b.setDeltaMovement(motion);
        level.addFreshEntity(b);
        return b;
    }

    @GameTest(template = "gametest_empty")
    public static void quenchOnlyTheFirstCell(GameTestHelper h) {
        var target = new BlockPos(1, 1, 1);
        var start = Vec3.atCenterOf(h.absolutePos(target)).add(-1, 0, 0);
        for (var fire : List.of(Blocks.FIRE, Blocks.SOUL_FIRE)) {
            h.setBlock(target.below(), fire == Blocks.FIRE ? Blocks.NETHERRACK : Blocks.SOUL_SOIL);
            h.setBlock(target, fire);
            h.setBlock(target.east(), Blocks.LAVA);
            var shot = ball(h, start, new Vec3(SPEED, 0, 0));
            shot.tick();
            h.assertTrue(shot.isRemoved(), "Fire should stop the shot");
            h.assertBlockPresent(Blocks.AIR, target);
            h.assertBlockPresent(Blocks.LAVA, target.east());
        }
        h.setBlock(target, Blocks.LAVA);
        var shot = ball(h, start, new Vec3(SPEED, 0, 0));
        shot.tick();
        h.assertTrue(shot.isRemoved(), "Source should stop the shot");
        h.assertBlockPresent(Blocks.OBSIDIAN, target);
        h.assertBlockPresent(Blocks.LAVA, target.east());
        h.setBlock(target.east(), Blocks.AIR);
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void flowingLavaAndWaterDoNotStopShots(GameTestHelper h) {
        var target = new BlockPos(1, 1, 1);
        var start = Vec3.atCenterOf(h.absolutePos(target)).add(-1, 0, 0);
        for (var state : List.of(Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 1),
                Blocks.WATER.defaultBlockState())) {
            h.setBlock(target, state);
            var shot = ball(h, start, new Vec3(SPEED, 0, 0));
            shot.tick();
            h.assertTrue(!shot.isRemoved() && h.getBlockState(target) == state, "Unexpected fluid interaction");
            shot.discard();
        }
        h.setBlock(target, Blocks.AIR);
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void netherStopsShotWithoutQuenching(GameTestHelper h) {
        var nether = h.getLevel().getServer().getLevel(Level.NETHER);
        var pos = new BlockPos(8, nether.getMaxBuildHeight() - 4, 8);
        var original = nether.getBlockState(pos);
        var support = nether.getBlockState(pos.below());
        try {
            nether.setBlockAndUpdate(pos.below(), Blocks.NETHERRACK.defaultBlockState());
            for (var block : List.of(Blocks.FIRE, Blocks.LAVA)) {
                nether.setBlockAndUpdate(pos, block.defaultBlockState());
                var shot = ball(nether, Vec3.atCenterOf(pos).add(-1, 0, 0), new Vec3(SPEED, 0, 0));
                shot.tick();
                h.assertTrue(shot.isRemoved() && nether.getBlockState(pos).is(block), "Nether impact on " + block);
            }
        } finally {
            nether.setBlockAndUpdate(pos, original);
            nether.setBlockAndUpdate(pos.below(), support);
        }
        h.succeed();
    }

    private static Pig pig(GameTestHelper h, Vec3 pos) {
        var pig = EntityType.PIG.create(h.getLevel());
        pig.setPos(pos);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        h.getLevel().addFreshEntity(pig);
        return pig;
    }

    @GameTest(template = "gametest_empty")
    public static void captureCommandHonorsModeAndPermission(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var node = server.getCommands().getDispatcher().getRoot().getChild("mushoku").getChild("vfx");
        if (com.azhi.mushoku.magic.runtime.vfx.VfxCapture.ENABLED) {
            h.assertTrue(node != null && node.getChild("capture") != null && node.getChild("report") != null,
                    "Missing acceptance commands");
            h.assertTrue(!node.canUse(server.createCommandSourceStack().withPermission(1)), "Level 1 accepted");
            h.assertTrue(node.canUse(server.createCommandSourceStack().withPermission(2)), "Level 2 refused");
        } else {
            h.assertTrue(node == null, "Acceptance commands present in a normal run");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void bothEndpointsOutsidePane(GameTestHelper h) {
        var block = new BlockPos(1, 1, 1);
        h.setBlock(block, Blocks.GLASS_PANE);
        Vec3 start = Vec3.atCenterOf(h.absolutePos(block)).add(-0.45, 0, 0);
        var target = pig(h, start.add(1.1, -0.25, 0));
        var b = ball(h, start, new Vec3(SPEED, 0, 0));
        b.tick();
        h.assertTrue(b.isRemoved() && target.getHealth() == 10 && h.getBlockState(block).is(Blocks.GLASS_PANE),
                "Pane must stop shot before pig");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void surfaceHitPreservesStoneAndReportsOnce(GameTestHelper h) {
        var origin = new BlockPos(1, 1, 1);
        h.setBlock(origin, Blocks.STONE);
        h.setBlock(origin.above(), Blocks.STONE);
        h.setBlock(origin.south(), Blocks.AIR);
        Runnable states = () -> {
            h.assertBlockPresent(Blocks.STONE, origin);
            h.assertBlockPresent(Blocks.STONE, origin.above());
            h.assertBlockPresent(Blocks.AIR, origin.south());
        };
        var center = Vec3.atCenterOf(h.absolutePos(origin));
        var b = ball(h, center.add(0,0,1.2), new Vec3(0,0,-SPEED));
        var miss = ball(h,center.add(0,16,0),new Vec3(0,SPEED,0));
        var hits = new java.util.ArrayList<com.azhi.mushoku.magic.runtime.vfx.WaterImpact>();
        java.util.function.Consumer<com.azhi.mushoku.magic.runtime.vfx.WaterImpact.Hit> observe =
                event -> hits.add(event.impact);
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(com.azhi.mushoku.magic.runtime.vfx.WaterImpact.Hit.class, observe);
        try {
            b.tick();
            for (int i = 0; i < 27; i++) miss.tick();
        } finally {
            bus.unregister(observe);
        }
        h.assertTrue(hits.size() == 1 && hits.getFirst().id().equals(b.getUUID())
                && hits.getFirst().face() == net.minecraft.core.Direction.SOUTH
                && hits.getFirst().point().distanceTo(center.add(0,0,.5)) < 1e-6, "Expected one south-face impact");
        states.run();
        h.runAfterDelay(20, () -> { states.run(); h.succeed(); });
    }

    @GameTest(template = "gametest_empty")
    public static void rangeBoundary(GameTestHelper h) {
        Vec3 origin = Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 16, 1)));
        for (double distance : new double[] {23.99, 24, 24.01}) {
            var target = pig(h, origin.add(0, distance, 0));
            var b = ball(h, origin, new Vec3(0, SPEED, 0));
            for (int i = 0; i < 27 && !b.isRemoved(); i++) b.tick();
            h.assertTrue(b.isRemoved() && target.getHealth() == (distance <= 24 ? 4 : 10),
                    "Distance " + distance + " health " + target.getHealth() + " delta " + b.position().subtract(origin) + " removed " + b.isRemoved());
            target.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void stationaryExpiresOnFortiethWorldTick(GameTestHelper h) {
        var b = ball(h, Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 16, 1))), Vec3.ZERO);
        boolean[] observed39 = {false};
        h.onEachTick(() -> {
            // The level stops ticking discarded entities.
            if (b.tickCount == 39) observed39[0] = !b.isRemoved();
            if (b.isRemoved()) {
                h.assertTrue(observed39[0] && b.tickCount == 40, "Expired at tick " + b.tickCount);
                h.succeed();
            }
        });
    }

    @GameTest(template = "gametest_empty")
    public static void playerAttackLeavesFlightUnchanged(GameTestHelper h) {
        Vec3 origin = Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 16, 1)));
        Vec3 motion = new Vec3(0, SPEED, 0);
        var projectile = ball(h, origin, motion);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(origin);
        player.attack(projectile);
        projectile.tick();
        h.assertTrue(!projectile.isRemoved() && projectile.getDeltaMovement().equals(motion)
                && projectile.position().distanceTo(origin.add(motion)) < 1e-8, "Attack altered flight");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void ignoresOwnerAndOnlyHitsFirstTarget(GameTestHelper h) {
        Vec3 origin = Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 16, 1)));
        var owner = pig(h, origin);
        var first = pig(h, origin.add(0, 0.7, 0));
        var second = pig(h, origin.add(0, 0.8, 0));
        var b = ball(h, origin, new Vec3(0, SPEED, 0));
        b.setOwner(owner);
        b.tick();
        h.assertTrue(owner.getHealth() == 10 && first.getHealth() == 4 && second.getHealth() == 10
                && b.isRemoved(), "Health " + owner.getHealth() + "/" + first.getHealth() + "/" + second.getHealth() + " removed " + b.isRemoved());
        h.assertTrue(first.getLastDamageSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                && first.getLastDamageSource().getEntity() == owner, "Expected projectile tag and caster attribution");
        h.succeed();
    }
}
