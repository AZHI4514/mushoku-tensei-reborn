package com.azhi.mushoku.magic.runtime;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** At release, lock the nearest body's feet or the first solid surface. A tied block wins. */
final class EarthTarget {
    private EarthTarget() {}

    static Vec3 acquire(ServerPlayer caster, double range) {
        var level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        // Both block and AABB clips exclude the far endpoint. Include first contact at the exact range.
        Vec3 end = eye.add(caster.getLookAngle().normalize().scale(range + 1e-7));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)));
        Vec3 limit = block.getLocation();
        Vec3 aim = block.getType() == HitResult.Type.MISS ? null : limit;
        double nearest = eye.distanceToSqr(limit);
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, limit).inflate(.5),
                e -> e != caster && e.isAlive() && e.isPickable() && !e.isSpectator() && !(e instanceof ArmorStand))) {
            var hit = mob.getBoundingBox().clip(eye, limit);
            if (hit.isPresent() && eye.distanceToSqr(hit.get()) < nearest) {
                nearest = eye.distanceToSqr(hit.get());
                aim = mob.position();
            }
        }
        return aim;
    }
}
