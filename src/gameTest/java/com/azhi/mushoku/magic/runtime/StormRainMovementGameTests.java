package com.azhi.mushoku.magic.runtime;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class StormRainMovementGameTests {
    /** Measure actual AI travel. Attribute values alone cannot detect a second slowdown in forward input. */
    @GameTest(template = "gametest_empty", batch = "storm_rain_walking")
    public static void exposedWalkerCoversHalfTheShelteredDistance(GameTestHelper h) {
        var level = h.getLevel();
        var start = StormRainGameTests.rainSite(h);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RainTrack"));
        var storm = CumulonimbusEntity.summonLightning(caster, Vec3.atBottomCenterOf(start), 222);
        var floor = BlockPos.betweenClosed(start.offset(-2, -1, -1), start.offset(2, -1, 10));
        var roof = BlockPos.betweenClosed(start.offset(1, 3, -1), start.offset(1, 3, 10));
        floor.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        roof.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState()));
        var wet = EntityType.PIG.create(level);
        var dry = EntityType.PIG.create(level);
        for (var pig : List.of(wet, dry)) {
            pig.setPos(Vec3.atBottomCenterOf(start).add(pig == wet ? -1 : 1, 0, 0));
            pig.removeFreeWill();
            pig.setPersistenceRequired();
            level.addFreshEntity(pig);
        }
        double origin = wet.getZ();
        h.onEachTick(() -> {
            if (storm.ageTicks() < 30) return;
            if (storm.ageTicks() < 60) {
                for (var pig : List.of(wet, dry))
                    pig.getMoveControl().setWantedPosition(pig.getX(), start.getY(), origin + 9, 1);
                return;
            }
            try {
                double exposed = wet.getZ() - origin, sheltered = dry.getZ() - origin;
                h.assertTrue(sheltered > 2 && exposed > 0 && dry.onGround() && wet.onGround(), "Missing ground travel: "
                        + wet.position() + " / " + dry.position());
                h.assertTrue(wet.getSpeed() == dry.getSpeed() / 2 && dry.getSpeed() > 0, "AI speed should be halved once");
                h.assertTrue(Math.abs(exposed / sheltered - 0.5) < 0.001,
                        "Rain walking ratio expected 0.5, got " + exposed / sheltered + " (" + exposed + "/" + sheltered + ")");
                h.succeed();
            } finally {
                storm.discard();
                wet.discard();
                dry.discard();
                floor.forEach(pos -> level.removeBlock(pos, false));
                roof.forEach(pos -> level.removeBlock(pos, false));
            }
        });
    }
}
