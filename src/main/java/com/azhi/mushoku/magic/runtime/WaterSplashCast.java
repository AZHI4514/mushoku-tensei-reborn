package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.WaterSplash;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A single pulse. Only the water film follows the target, never a lingering area trigger. */
final class WaterSplashCast {
    private WaterSplashCast() {}

    static boolean activate(ServerPlayer caster) {
        var level = caster.serverLevel();
        var center = IcicleFieldCast.aim(caster);
        if (center == null || level.isOutsideBuildHeight(center) || !level.hasChunkAt(center)) {
            PlayerSpells.message(caster, "splash_aim");
            return false;
        }
        var source = Vec3.atBottomCenterOf(center).add(0, .1, 0);
        int radius = WaterSplash.RADIUS;
        var area = AABB.ofSize(source, 2 * radius, 2 * radius, 2 * radius).inflate(1e-6);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == caster || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand) continue;
            var box = target.getBoundingBox();
            if (box.distanceToSqr(source) > radius * radius) continue;
            var middle = box.getCenter();
            if (!level.hasChunksAt(center, BlockPos.containing(middle))) continue;
            var ray = new ClipContext(source, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster));
            if (level.clip(ray).getType() != HitResult.Type.MISS) continue;
            WaterFilm.soak(target);
        }
        level.playSound(null, center, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.2f, .9f);
        SplashBurst.send(level, center);
        return true;
    }
}
