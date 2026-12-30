package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.storm.StormParams;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class StormRainGameTests {
    // Only chunks touched by the template are guaranteed to tick entities. The
    // 5 x 12 track and the bee must stay in the same one as the template centre.
    private static BlockPos origin(BlockPos centre) {
        return new ChunkPos(centre).getBlockAt(8, 120, 3);
    }

    static BlockPos rainSite(GameTestHelper h) {
        var start = origin(h.absolutePos(new BlockPos(1, 1, 1)));
        for (var pos : new BlockPos[]{start.offset(-2, 0, -1), start.offset(2, 0, 10), start.south(2)}) {
            h.assertTrue(h.getLevel().isPositionEntityTicking(pos), "Rain sample outside ticking chunks: " + pos);
        }
        return start;
    }

    @GameTest(template = "gametest_empty")
    public static void rainFixturesStayInTheTemplateChunkAtEveryOffset(GameTestHelper h) {
        // Cover all horizontal offsets without depending on GameTestServer's random test grid.
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            var centre = new BlockPos(x - 16, 0, z);
            var start = origin(centre);
            var chunk = new ChunkPos(centre);
            h.assertTrue(chunk.equals(new ChunkPos(start.offset(-2, 0, -1)))
                    && chunk.equals(new ChunkPos(start.offset(2, 0, 10))),
                    "Rain track crosses the template chunk at offset " + x + "," + z);
        }
        h.succeed();
    }

    private static FakePlayer player(ServerLevel level, Vec3 at, String name) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), name));
        player.setPos(at);
        player.setGameMode(GameType.SURVIVAL);
        level.addNewPlayer(player);
        return player;
    }

    private static Mob mob(ServerLevel level, Vec3 at, EntityType<? extends Mob> type) {
        var mob = type.create(level);
        mob.setPos(at);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static void speed(GameTestHelper h, LivingEntity entity, double expected, String sample) {
        double actual = entity.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(Math.abs(actual - expected) < 1e-8, sample + " expected " + expected + ", got " + actual);
        h.assertTrue(entity.getActiveEffects().isEmpty(), sample + " added a potion effect");
    }

    @GameTest(template = "gametest_empty", batch = "storm_rain_exposure")
    public static void lightningRainFollowsExposureAndCreativeChanges(GameTestHelper h) {
        var level = h.getLevel();
        var at = Vec3.atBottomCenterOf(rainSite(h));
        var caster = player(level, at, "RainCaster");
        var other = player(level, at.add(2, 0, 0), "RainVisitor");
        var pig = mob(level, at.add(-2, 0, 0), EntityType.PIG);
        var rider = mob(level, pig.position(), EntityType.CHICKEN);
        h.assertTrue(rider.startRiding(pig, true), "Missing mounted rain sample");
        var bee = mob(level, at.add(0, 2, 2), EntityType.BEE);
        var roof = pig.blockPosition().above(4);
        var playerSpeed = caster.getAttribute(Attributes.MOVEMENT_SPEED);
        double walking = playerSpeed.getValue();
        double pigSpeed = pig.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double riderSpeed = rider.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double flight = bee.getAttributeValue(Attributes.FLYING_SPEED);
        caster.setSprinting(true);
        double sprinting = playerSpeed.getValue();
        var saved = playerSpeed.save();
        var storm = CumulonimbusEntity.summonLightning(caster, at, 4514);
        h.assertTrue(storm != null && sprinting > walking, "Missing storm or sprint bonus");

        h.runAfterDelay(23, () -> speed(h, caster, sprinting, "Before Lightning rain"));
        h.runAfterDelay(27, () -> {
            speed(h, caster, sprinting / 2, "Lightning rain on sprinting caster");
            speed(h, other, walking / 2, "Other survival player");
            speed(h, pig, pigSpeed / 2, "Exposed pig");
            speed(h, rider, riderSpeed / 2, "Mounted chicken");
            h.assertTrue(bee.getAttributeValue(Attributes.FLYING_SPEED) == flight / 2, "Bee still flies at full speed");
            h.assertTrue(saved.equals(playerSpeed.save()), "Rain changed the saved speed");
            level.setBlockAndUpdate(roof, Blocks.GLASS.defaultBlockState());
            caster.setGameMode(GameType.CREATIVE);
            other.setPos(at.x, storm.base(), at.z);
        });
        h.runAfterDelay(30, () -> {
            speed(h, caster, sprinting, "Creative caster");
            speed(h, other, walking, "Above rain");
            speed(h, pig, pigSpeed, "Glass roof");
            speed(h, rider, riderSpeed, "Sheltered rider");
            level.removeBlock(roof, false);
            caster.setGameMode(GameType.SURVIVAL);
            caster.setSprinting(false);
            other.setPos(at.add(2, 0, 0));
            level.setBlockAndUpdate(other.blockPosition(), Blocks.WATER.defaultBlockState());
            other.baseTick(); // FakePlayer.tick is empty. Refresh its real fluid contact.
        });
        h.runAfterDelay(32, () -> {
            speed(h, caster, walking / 2, "Survival again without sprint");
            speed(h, pig, pigSpeed / 2, "Roof removed");
            h.assertTrue(other.isInWater() && other.getAttributeValue(NeoForgeMod.SWIM_SPEED) == 0.5,
                    "Wading with head exposed should halve swim speed");
            level.setBlockAndUpdate(other.blockPosition().above(), Blocks.WATER.defaultBlockState());
        });
        h.runAfterDelay(34, () -> {
            h.assertTrue(other.getAttributeValue(NeoForgeMod.SWIM_SPEED) == 1, "Submerged player still slowed");
            level.removeBlock(other.blockPosition().above(), false);
            level.removeBlock(other.blockPosition(), false);
            storm.discard();
        });
        h.runAfterDelay(36, () -> {
            speed(h, caster, walking, "Removed cloud");
            h.assertTrue(bee.getAttributeValue(Attributes.FLYING_SPEED) == flight, "Flight not restored");
            rider.discard();
            pig.discard();
            bee.discard();
            level.removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
            level.removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty", batch = "lightning_late_rain", timeoutTicks = 160)
    public static void lightningSlowsThroughTheFadeAndReleasesAtTick140(GameTestHelper h) {
        var level = h.getLevel();
        var at = Vec3.atBottomCenterOf(rainSite(h));
        var caster = player(level, at, "LateRain");
        double normal = caster.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var cloud = CumulonimbusEntity.summonLightning(caster, at, 4514);
        h.assertTrue(cloud != null, "Missing Lightning cloud");
        h.onEachTick(() -> {
            int age = cloud.ageTicks();
            if (age < 80) return;
            h.assertTrue(cloud.strikes().size() == 1, "Expected one Lightning strike at S+" + age);
            if (age < 140) {
                h.assertTrue(!cloud.isRemoved(), "Lightning vanished during fade at S+" + age);
                speed(h, caster, normal / 2, "Lightning during fade at S+" + age);
                return;
            }
            speed(h, caster, normal, "Lightning slowdown outlived the rain at S+" + age);
            h.assertTrue(age == 140 && cloud.isRemoved(), "Lightning must clear at S+140, checked S+" + age);
            level.removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty", batch = "storm_rain_overlap", timeoutTicks = 1000)
    public static void overlappingStormsShareOneMultiplierUntilTheLastRainStops(GameTestHelper h) {
        var level = h.getLevel();
        var at = Vec3.atBottomCenterOf(rainSite(h));
        var caster = player(level, at, "RainEdge");
        double normal = caster.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var storm = CumulonimbusEntity.summon(caster, at.add(StormParams.DEFAULT.radius() - 1, 0, 0), 1234);
        caster.setXRot(90);
        var lightning = CumulonimbusEntity.beginLightning(caster, 600);
        h.assertTrue(storm != null && lightning != null, "Missing overlapping clouds");
        h.runAfterDelay(55, () -> speed(h, caster, normal, "Condensation and pre-rain wind"));
        h.runAfterDelay(60, () -> h.assertTrue(lightning.activate(caster), "Lightning did not activate"));
        h.runAfterDelay(83, () -> speed(h, caster, normal / 2, "Cumulonimbus rain at inner edge"));
        h.runAfterDelay(88, () -> speed(h, caster, normal / 2, "Two rains must not stack"));
        h.runAfterDelay(170, () -> speed(h, caster, normal / 2, "Lightning fading under Cumulonimbus"));
        h.runAfterDelay(201, () -> {
            h.assertTrue(lightning.isRemoved(), "Lightning still present after its own fade");
            speed(h, caster, normal / 2, "Cumulonimbus rain remains after Lightning clears");
            caster.setPos(at.add(-2, 0, 0));
        });
        h.runAfterDelay(204, () -> {
            speed(h, caster, normal, "Outside despite visible rain");
            caster.setPos(at);
        });
        h.runAfterDelay(207, () -> speed(h, caster, normal / 2, "Re-entered rain"));
        h.runAfterDelay(958, () -> speed(h, caster, normal / 2, "Rain after the final bolt"));
        h.runAfterDelay(962, () -> {
            speed(h, caster, normal, "Rain and slowdown must end with cloud clearance");
            storm.discard();
            level.removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
            h.succeed();
        });
    }
}
