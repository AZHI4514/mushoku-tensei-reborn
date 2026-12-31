package com.azhi.mushoku.magic.runtime;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/** Keep the caster's position at release, even for delayed hits and late-tracking clients. */
abstract class SpellProjectile extends Projectile implements IEntityWithComplexSpawn {
    private Vec3 attackOrigin;

    SpellProjectile(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    final void attackFrom(ServerPlayer caster) {
        setOwner(caster);
        attackOrigin = caster.getBoundingBox().getCenter();
    }

    // Only for damage types tagged no_knockback. Apply the spell impulse exactly once.
    static void drive(LivingEntity target, Vec3 forward, double impulse, double liftSpeed) {
        var push = CommonHooks.onLivingKnockBack(target, (float) impulse, -forward.x, -forward.z);
        if (push.isCanceled()) return;
        double strength = push.getStrength() * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (strength <= 0) return;
        // A resting mob retains a negative vertical velocity from its last gravity tick.
        // Cancel only that ground reaction. Keep jumps and the momentum of falling targets.
        double down = target.onGround() ? Math.min(0, target.getDeltaMovement().y) : 0;
        double lift = (forward.y + liftSpeed / impulse) * strength;
        target.push(-push.getRatioX() * strength, lift - down, -push.getRatioZ() * strength);
        target.hurtMarked = true;
    }

    final boolean crosses(ConfinementView seal) {
        return attackOrigin != null && !seal.contains(attackOrigin);
    }

    /** Point projectiles test the whole segment. A solid face wins an exact tie. */
    final HitResult firstContact(ServerLevel level, Vec3 start, Vec3 end, Entity excluded, HitResult nearest) {
        double limit = nearest.getType() == HitResult.Type.MISS
                ? Double.POSITIVE_INFINITY : start.distanceToSqr(nearest.getLocation());
        // Pad only the broad phase so targets touching the endpoint are considered.
        AABB candidates = new AABB(start, end).inflate(1.0E-7);
        for (Entity target : level.getEntities(this, candidates, e -> e != excluded && canHitEntity(e))) {
            AABB box = target.getBoundingBox();
            Vec3 point = box.contains(start) ? start : box.clip(start, end).orElse(null);
            if (point == null && box.distanceToSqr(end) == 0) point = end;
            if (point == null) continue;
            double distance = start.distanceToSqr(point);
            if (distance < limit) {
                nearest = new EntityHitResult(target, point);
                limit = distance;
            }
        }
        return nearest;
    }

    // Water balls can be saved in flight. Older saves and non-attacking shots have no origin.
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (attackOrigin != null) tag.put("AttackOrigin", newDoubleList(attackOrigin.x, attackOrigin.y, attackOrigin.z));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        var point = tag.getList("AttackOrigin", CompoundTag.TAG_DOUBLE);
        attackOrigin = point.size() == 3 ? new Vec3(point.getDouble(0), point.getDouble(1), point.getDouble(2)) : null;
    }

    @Override public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(attackOrigin != null);
        if (attackOrigin != null) buf.writeVec3(attackOrigin);
    }

    @Override public void readSpawnData(RegistryFriendlyByteBuf buf) {
        attackOrigin = buf.readBoolean() ? buf.readVec3() : null;
    }
}
