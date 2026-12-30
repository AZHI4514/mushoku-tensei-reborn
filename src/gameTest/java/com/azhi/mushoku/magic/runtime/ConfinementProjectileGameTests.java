package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ConfinementProjectileGameTests {
    @GameTest(template = "gametest_exodus")
    public static void iceSmashHitsOnlyTheActiveShell(GameTestHelper h) {
        checkShell(h, Spell.ICE_SMASH, IceSmashEntity.class, ice -> ice.impactTime() >= 0);
    }

    @GameTest(template = "gametest_exodus")
    public static void fireballHitsOnlyTheActiveShell(GameTestHelper h) {
        checkShell(h, Spell.FIREBALL, FireballEntity.class, ball -> ball.impactTime() >= 0);
    }

    @GameTest(template = "gametest_exodus")
    public static void flameSliceHitsOnlyTheActiveShell(GameTestHelper h) {
        checkShell(h, Spell.FLAME_SLICE, FlameSliceEntity.class, blade -> blade.stopped() >= 0);
    }

    @GameTest(template = "gametest_exodus")
    public static void hedgehogStoneHitsOnlyTheActiveShell(GameTestHelper h) {
        checkShell(h, Spell.HEDGEHOG, EarthHedgehogEntity.class, stone -> stone.field() != null);
    }

    private static <T extends Projectile> void checkShell(GameTestHelper h, String id, Class<T> type,
                                                           Predicate<T> impacted) {
        var level = h.getLevel();
        var origin = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 5, 15)));
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Outside"));
        caster.setPos(origin.add(0, 0, -10));
        caster.setYRot(0);
        caster.setXRot(0);
        var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), UUID.randomUUID(),
                origin, level.getGameTime(), ConfinementView.Stage.SEALED, -1, 0);
        ConfinementData.publish(level, seal);
        try {
            shoot(h, caster, id, type, impacted, true);
            h.assertTrue(seal.equals(ConfinementData.get(level).find(seal.id())), id + " removed the seal");
        } finally {
            ConfinementData.publish(level, seal.stage(ConfinementView.Stage.REMOVE));
        }
        shoot(h, caster, id, type, impacted, false);
        h.succeed();
    }

    // From ten blocks away the near wall is six blocks ahead. All these projectiles
    // can pass it in seven steps without reaching their range limit. Only test the
    // stone's contact here, independently of where secondary spikes can grow.
    private static <T extends Projectile> void shoot(GameTestHelper h, ServerPlayer caster, String id,
                                                      Class<T> type, Predicate<T> impacted, boolean sealed) {
        h.assertTrue(SpellEffects.cast(SpellData.catalog().find(id), caster), "Could not cast " + id);
        var shots = h.getLevel().getEntitiesOfClass(type, caster.getBoundingBox().inflate(3),
                projectile -> projectile.getOwner() == caster);
        h.assertTrue(shots.size() == 1, id + " expected one " + type.getSimpleName());
        T shot = shots.getFirst();
        try {
            // Fireball derives its range from tickCount, which the level advances before Entity.tick().
            for (int i = 0; i < 6 && !impacted.test(shot) && !shot.isRemoved(); i++) {
                double before = shot.getZ();
                h.getLevel().tickNonPassenger(shot);
                h.assertTrue(shot.getZ() > before || impacted.test(shot), id + " stalled before reaching the seal");
            }
            double distance = shot.getZ() - caster.getZ();
            h.assertTrue(!shot.isRemoved(), id + " disappeared before contact");
            if (sealed) {
                h.assertTrue(impacted.test(shot) && distance > 5.5 && distance < 6,
                        id + " missed the near wall of the seal at distance " + distance);
            } else {
                h.assertTrue(!impacted.test(shot) && distance > 6.5,
                        id + " blocked after unsealing at distance " + distance);
            }
        } finally {
            shot.discard();
        }
    }
}
