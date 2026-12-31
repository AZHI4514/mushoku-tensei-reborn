package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.registry.ModEntities;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ConfinementProjectileGameTests {
    private static final BlockPos CENTRE = new BlockPos(13, 5, 15);

    @GameTest(template = "gametest_exodus")
    public static void rockBulletHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.ROCK_BULLET, 6);
    }

    @GameTest(template = "gametest_exodus")
    public static void iceSmashHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.ICE_SMASH, 6);
    }

    @GameTest(template = "gametest_exodus")
    public static void waterArrowHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.WATER_ARROW, 6);
    }

    @GameTest(template = "gametest_exodus")
    public static void waterBallAimsAndHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.WATER, 6);
    }

    @GameTest(template = "gametest_exodus")
    public static void waterCannonHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.WATER_CANNON, 14);
    }

    @GameTest(template = "gametest_exodus")
    public static void fireballHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.FIREBALL, 5);
    }

    @GameTest(template = "gametest_exodus")
    public static void sonicBoomHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.SONIC_BOOM, 11);
    }

    @GameTest(template = "gametest_exodus")
    public static void flameSliceHitsInsideAndBeyond(GameTestHelper h) {
        checkHits(h, Spell.FLAME_SLICE, 5);
    }

    private static Projectile shot(GameTestHelper h, ServerPlayer caster) {
        var shots = h.getLevel().getEntitiesOfClass(Projectile.class, caster.getBoundingBox().inflate(3),
                projectile -> projectile.getOwner() == caster);
        h.assertTrue(shots.size() == 1, "Expected one projectile, got " + shots.size());
        return shots.getFirst();
    }

    // The near and far walls are 6 and 14 blocks from release. Each shot has only one target.
    private static void checkHits(GameTestHelper h, String id, int damage) {
        var centre = Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
        var seal = seal(h, centre, UUID.randomUUID());
        try {
            for (int offset : new int[]{0, 6}) {
                var caster = player(h, centre.add(0, 0, -10), id, SILENT);
                var target = h.spawn(EntityType.VILLAGER, CENTRE.south(offset));
                target.setNoAi(true);
                target.setNoGravity(true);
                h.assertTrue(SpellEffects.cast(SpellData.catalog().find(id), caster), "Could not cast " + id);
                var shot = shot(h, caster);
                try {
                    // The caster entering after release must not turn the far wall back on.
                    caster.setPos(centre.add(2, 0, 0));
                    h.assertTrue(seal.equals(ConfinementData.inside(caster)), "Caster never entered the seal");
                    for (int i = 0; i < 22 && !shot.isRemoved(); ++i) {
                        target.invulnerableTime = 0;
                        h.getLevel().tickNonPassenger(shot);
                    }
                    h.assertTrue(target.getHealth() == 20 - damage, id + " failed to hit "
                            + (offset == 0 ? "inside" : "beyond") + " once, health " + target.getHealth()
                            + " at shot offset " + (shot.getZ() - centre.z));
                    h.assertTrue(seal.equals(ConfinementData.inside(caster)), id + " removed the seal");
                } finally {
                    shot.discard();
                    target.discard();
                }
            }
        } finally {
            remove(h, seal);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void hedgehogPassesBothWallsButStillHitsStone(GameTestHelper h) {
        var centre = Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
        var caster = player(h, centre.add(0, 0, -10), Spell.HEDGEHOG, SILENT);
        h.setBlock(CENTRE.south(7).above(), Blocks.STONE);
        var seal = seal(h, centre, UUID.randomUUID());
        try {
            h.assertTrue(EarthHedgehogEntity.launch(caster), "No stone");
            var stone = (EarthHedgehogEntity) shot(h, caster);
            for (int i = 0; i < 13 && stone.field() == null && !stone.isRemoved(); ++i)
                h.getLevel().tickNonPassenger(stone);
            double z = stone.getZ() - centre.z;
            h.assertTrue(stone.field() != null && z > 6.4 && z < 6.5,
                    "Hedgehog failed to reach stone behind seal, offset " + z);
            stone.discard();
        } finally {
            remove(h, seal);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void lateTrackingAndWaterReloadKeepTheOriginalSideOfEachSeal(GameTestHelper h) {
        var level = h.getLevel();
        var centre = Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
        var caster = player(h, centre.add(0, 0, -10), Spell.WATER, SILENT);
        var source = caster.position();
        var distant = seal(h, centre, UUID.randomUUID());
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        try {
            h.assertTrue(WaterBallEntity.launch(caster), "No water ball");
            var original = (WaterBallEntity) shot(h, caster);
            caster.setPos(centre);
            var tag = new CompoundTag();
            original.addAdditionalSaveData(tag);
            var loaded = new WaterBallEntity(ModEntities.WATER_BALL.get(), level);
            loaded.readAdditionalSaveData(tag);
            loaded.writeSpawnData(buffer);
            var tracked = new WaterBallEntity(ModEntities.WATER_BALL.get(), level);
            tracked.readSpawnData(buffer);
            h.assertTrue(!buffer.isReadable(), "Trailing attack spawn data");
            var ray = new ClipContext(source.add(0, 1, 0), centre.add(0, 1, 6),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, tracked);
            h.assertTrue(level.clip(ray).getType() == HitResult.Type.MISS, "Lost external origin on reload or tracking");
            var surrounding = seal(h, source, UUID.randomUUID());
            try {
                h.assertTrue(level.clip(ray).getType() == HitResult.Type.BLOCK,
                        "Skipped the wall of a seal surrounding the release point");
            } finally {
                remove(h, surrounding);
            }
            original.discard();
        } finally {
            buffer.release();
            remove(h, distant);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void ordinaryProjectilesAndDisplayShotsStillStopAtTheNearWall(GameTestHelper h) {
        var level = h.getLevel();
        var centre = Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
        var caster = player(h, centre.add(0, 0, -10), Spell.FIREBALL, SILENT);
        var seal = seal(h, centre, UUID.randomUUID());
        var ray = new ClipContext(caster.getEyePosition(), centre.add(0, 1, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, EntityType.ARROW.create(level));
        try {
            var hit = level.clip(ray);
            h.assertTrue(hit.getType() == HitResult.Type.BLOCK && Math.abs(hit.getLocation().z - centre.z + 4) < .2,
                    "Arrow passed the seal");
            PlayerChants.start(caster, SpellMode.FIREWORKS);
            advance(caster, 5);
            var display = shot(h, caster);
            for (int i = 0; i < 9 && !display.isRemoved(); ++i) level.tickNonPassenger(display);
            h.assertTrue(display.isRemoved() && Math.abs(display.getZ() - centre.z + 4.375) < .1,
                    "Display shot bypassed the seal");
        } finally {
            remove(h, seal);
        }
        h.assertTrue(level.clip(ray).getType() == HitResult.Type.MISS, "Arrow still blocked after unsealing");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void sliceCrossesBothWallsThroughOffCentreHoleButNotItsJambs(GameTestHelper h) {
        var centre = Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
        var seal = seal(h, centre, UUID.randomUUID());
        // Put the one-block opening between the two invisible walls. Both side targets
        // are within blade width, but have solid stone between them and the caster.
        var gap = CENTRE.north(2).above();
        for (int x = -3; x <= 3; x++) for (int y = -1; y <= 1; y++)
            if (x != 0 || y != 0) h.setBlock(gap.offset(x, y, 0), Blocks.STONE);
        var caster = player(h, centre.add(.35, 0, -10), Spell.FLAME_SLICE, SILENT);
        var front = h.spawn(EntityType.VILLAGER, CENTRE.south(6));
        var side = h.spawn(EntityType.VILLAGER, CENTRE.south(6).east());
        var other = h.spawn(EntityType.VILLAGER, CENTRE.south(6).west());
        try {
            h.assertTrue(FlameSliceEntity.launch(caster), "Missing blade");
            var blade = (FlameSliceEntity) shot(h, caster);
            caster.setPos(centre.add(2, 0, 0));
            for (int i = 0; i < 15 && !blade.isRemoved(); i++) h.getLevel().tickNonPassenger(blade);
            h.assertTrue(blade.distance() == 20 && front.getHealth() == 15,
                    "Blade lost 1x1 passage or attack origin crossing both walls at " + blade.distance());
            h.assertTrue(side.getHealth() == 20 && other.getHealth() == 20 && seal.equals(ConfinementData.inside(caster)),
                    "Passing a seal bypassed solid jambs or removed the seal");
            blade.discard();
        } finally {
            remove(h, seal);
        }
        h.succeed();
    }
}
