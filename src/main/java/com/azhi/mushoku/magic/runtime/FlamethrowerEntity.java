package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.fire.Flamethrower;
import com.azhi.mushoku.registry.ModEntities;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Stationary launch point. The server advances the single front even when its owner turns. */
public final class FlamethrowerEntity extends SpellProjectile {
    private static final EntityDataAccessor<Float> YAW =
            SynchedEntityData.defineId(FlamethrowerEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH =
            SynchedEntityData.defineId(FlamethrowerEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(FlamethrowerEntity.class, EntityDataSerializers.INT);
    private final Set<UUID> struck = new HashSet<>();

    public FlamethrowerEntity(EntityType<? extends FlamethrowerEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(YAW, 0f).define(PITCH, 0f).define(AGE, 0);
    }

    public int age() { return entityData.get(AGE); }

    public record Aim(Vec3 forward, Vec3 right, Vec3 up) {
        /** Unit ray at horizontal angle theta and vertical fraction of the radial distance. */
        public Vec3 ray(double theta, double rise) {
            double flat = Math.sqrt(1 - rise * rise);
            return forward.scale(flat * Math.cos(theta)).add(right.scale(flat * Math.sin(theta))).add(up.scale(rise));
        }
    }

    public Aim aim() {
        float yaw = entityData.get(YAW);
        var forward = Vec3.directionFromRotation(entityData.get(PITCH), yaw).normalize();
        var right = Vec3.directionFromRotation(0, yaw + 90).normalize();
        return new Aim(forward, right, right.cross(forward).normalize());
    }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var wave = new FlamethrowerEntity(ModEntities.FLAMETHROWER.get(), level);
        wave.attackFrom(caster);
        wave.setPos(caster.getEyePosition());
        wave.entityData.set(YAW, caster.getYRot());
        wave.entityData.set(PITCH, caster.getXRot());
        if (!level.addFreshEntity(wave)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1, .62f);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!(getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.isSpectator()
                || owner.level() != level || age() >= Flamethrower.FLIGHT + Flamethrower.FADE) {
            discard();
            return;
        }
        int tick = age() + 1;
        entityData.set(AGE, tick);
        if (tick > Flamethrower.FLIGHT) return;
        var axes = aim();
        var bounds = new AABB(position(), position()).inflate(Flamethrower.distance(tick) + .001);
        var fire = new DamageSource(level.damageSources().inFire().typeHolder(), this, owner);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == owner || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || target.fireImmune() || target.hasEffect(MobEffects.FIRE_RESISTANCE) || owner.isAlliedTo(target)
                    || target instanceof Player p && (p.isCreative() || !owner.canHarmPlayer(p))
                    || struck.contains(target.getUUID())) continue;
            if (!reaches(axes, tick, target.getBoundingBox())) continue;
            struck.add(target.getUUID());
            if (target.hurt(fire, Flamethrower.DAMAGE))
                level.playSound(null, target.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .32f, 1.7f);
        }
    }

    // Check the nearest surface first, then the centre, faces, edges and corners. A blocked ray
    // cannot shadow a different part of the fan. Geometry and visibility use the same point.
    private boolean reaches(Aim axes, int tick, AABB box) {
        double front = Flamethrower.distance(tick);
        if (box.distanceToSqr(position()) > front * front + 1e-6) return false;
        if (clear(axes, tick, Math.clamp(getX(), box.minX, box.maxX),
                Math.clamp(getY(), box.minY, box.maxY), Math.clamp(getZ(), box.minZ, box.maxZ))) return true;
        Vec3 c = box.getCenter();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            if (clear(axes, tick, c.x + x * box.getXsize() * .5, c.y + y * box.getYsize() * .5,
                    c.z + z * box.getZsize() * .5)) return true;
        }
        return false;
    }

    private boolean clear(Aim axes, int tick, double x, double y, double z) {
        Vec3 point = new Vec3(x, y, z);
        Vec3 offset = point.subtract(position());
        return Flamethrower.crosses(tick, offset.dot(axes.forward()), offset.dot(axes.right()), offset.dot(axes.up()))
                && obstruction(point) == Double.POSITIVE_INFINITY;
    }

    /** Damage and client visibility use the same launch position and cover rules. */
    public double obstruction(Vec3 point) {
        var path = new AABB(position(), point);
        if (!level().hasChunksAt(BlockPos.containing(path.getMinPosition()), BlockPos.containing(path.getMaxPosition())))
            return 0;
        var hit = level().clip(new ClipContext(position(), point, ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER, this));
        double terrain = hit.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : position().distanceTo(hit.getLocation());
        return Math.min(terrain, WaterShieldEntity.obstruction(level(), position(), point));
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
