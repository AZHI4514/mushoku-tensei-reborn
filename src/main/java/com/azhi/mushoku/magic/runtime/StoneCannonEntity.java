package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SphereSweep;
import com.azhi.mushoku.magic.core.earth.StoneCannon;
import com.azhi.mushoku.registry.ModEntities;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3f;

import static com.azhi.mushoku.magic.core.earth.StoneCannon.RADIUS;

/** A fixed shot axis with live, per-step collision. Only the server resolves hits. */
public final class StoneCannonEntity extends SpellProjectile {
    private static final EntityDataAccessor<Long> IMPACT =
            SynchedEntityData.defineId(StoneCannonEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> STOP =
            SynchedEntityData.defineId(StoneCannonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3f> NORMAL =
            SynchedEntityData.defineId(StoneCannonEntity.class, EntityDataSerializers.VECTOR3);

    private final Set<UUID> struck = new HashSet<>();
    private Vec3 origin = Vec3.ZERO;
    private Vec3 direction = Vec3.ZERO;
    private long released;

    public StoneCannonEntity(EntityType<? extends StoneCannonEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(IMPACT, -1L);
        builder.define(STOP, 0f);
        builder.define(NORMAL, new Vector3f(0, 1, 0));
    }

    // The vanilla velocity packet clamps each component to 3.9. Preserve the actual
    // axis and origin, also for clients that begin tracking partway through the shot.
    @Override public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        super.writeSpawnData(buf);
        buf.writeVec3(origin);
        buf.writeVec3(direction);
        buf.writeLong(released);
    }

    @Override public void readSpawnData(RegistryFriendlyByteBuf buf) {
        super.readSpawnData(buf);
        origin = buf.readVec3();
        direction = buf.readVec3();
        released = buf.readLong();
    }

    public Vec3 origin() { return origin; }
    public Vec3 direction() { return direction; }
    public long released() { return released; }
    public long impactTime() { return entityData.get(IMPACT); }
    public Vec3 normal() { return new Vec3(entityData.get(NORMAL)); }
    public Vec3 contact() {
        return origin.add(direction.scale(entityData.get(STOP))).subtract(normal().scale(RADIUS));
    }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var shot = new StoneCannonEntity(ModEntities.STONE_CANNON.get(), level);
        shot.attackFrom(caster);
        shot.origin = caster.getEyePosition();
        shot.direction = caster.getLookAngle().normalize();
        shot.released = level.getGameTime();
        shot.setPos(shot.origin.add(0, -RADIUS, 0));
        if (!level.addFreshEntity(shot)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1, .78f);
        shot.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (impactTime() >= 0) {
            if (level.getGameTime() - impactTime() >= StoneCannon.DUST_TICKS) discard();
        } else if (getOwner() instanceof ServerPlayer caster && caster.level() == level && !caster.isRemoved()) {
            advance(level, caster);
        } else discard();
    }

    private static double entry(Vec3 start, Vec3 delta, AABB box) {
        return SphereSweep.contact(RADIUS, delta.x, delta.y, delta.z,
                box.minX - start.x, box.minY - start.y, box.minZ - start.z,
                box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
    }

    private void advance(ServerLevel level, ServerPlayer caster) {
        double distance = StoneCannon.distance(tickCount + 1);
        var start = getBoundingBox().getCenter();
        var end = origin.add(direction.scale(distance));
        var delta = end.subtract(start);
        var bounds = getBoundingBox().expandTowards(delta).inflate(1e-6);
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max)) {
            discard();
            return;
        }

        double stop = Double.POSITIVE_INFINITY;
        AABB wall = null;
        var context = CollisionContext.of(this);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos, context);
            for (var part : shape.toAabbs()) {
                var box = part.move(pos);
                double t = entry(start, delta, box);
                if (t < stop) {
                    stop = t;
                    wall = box;
                }
            }
        }

        // Every eligible contact strictly before cover counts, even in the same tick.
        // Keep the UUID set across sweeps for large or moving targets.
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == caster || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || caster.isAlliedTo(target) || !canHitEntity(target)) continue;
            if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) continue;
            double t = entry(start, delta, target.getBoundingBox());
            if (t < stop && struck.add(target.getUUID())
                    && target.hurt(level.damageSources().thrown(this, caster), StoneCannon.DAMAGE)) {
                level.playSound(null, target.blockPosition(), SoundEvents.STONE_HIT, SoundSource.PLAYERS, .8f, 1.15f);
            }
        }
        if (wall == null) {
            setPos(end.add(0, -RADIUS, 0));
            if (distance >= StoneCannon.RANGE - RADIUS) discard();
            return;
        }

        var centre = start.lerp(end, stop);
        var surface = new Vec3(Math.clamp(centre.x, wall.minX, wall.maxX),
                Math.clamp(centre.y, wall.minY, wall.maxY), Math.clamp(centre.z, wall.minZ, wall.maxZ));
        var normal = centre.subtract(surface).normalize();
        if (normal.lengthSqr() < .5) normal = direction.reverse();
        setPos(centre.add(0, -RADIUS, 0));
        entityData.set(STOP, (float) centre.distanceTo(origin));
        entityData.set(NORMAL, normal.toVector3f());
        entityData.set(IMPACT, level.getGameTime());
        level.playSound(null, blockPosition(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.4f, .62f);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
