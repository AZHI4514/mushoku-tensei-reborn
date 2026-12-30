package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.IceSmash;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3f;

/** The tracked projectile becomes a stationary, purely visual bloom on first contact. */
public final class IceSmashEntity extends Projectile {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private static final EntityDataAccessor<Long> IMPACT =
            SynchedEntityData.defineId(IceSmashEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> NORMAL =
            SynchedEntityData.defineId(IceSmashEntity.class, EntityDataSerializers.VECTOR3);
    private Vec3 origin;
    private Vec3 direction;

    public IceSmashEntity(EntityType<? extends IceSmashEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(IMPACT, -1L);
        builder.define(NORMAL, new Vector3f(0, 1, 0));
    }

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    public long impactTime() { return entityData.get(IMPACT); }
    public Vec3 normal() { return new Vec3(entityData.get(NORMAL)); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var ice = new IceSmashEntity(ModEntities.ICE_SMASH.get(), level);
        ice.setOwner(caster);
        ice.origin = caster.getEyePosition();
        ice.direction = caster.getLookAngle().normalize();
        ice.setPos(ice.origin.add(0, -IceSmash.RADIUS, 0));
        ice.setDeltaMovement(ice.direction.scale(IceSmash.SPEED));
        if (!level.addFreshEntity(ice)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, .8f, .64f);
        // Cover the space between the eyes and the outstretched palm on this very tick.
        ice.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (impactTime() >= 0) {
            if (level.getGameTime() - impactTime() >= IceSmash.BLOOM_TICKS) discard();
        } else if (origin != null && getOwner() instanceof ServerPlayer caster
                && caster.level() == level && !caster.isRemoved()) {
            advance(level, caster);
        } else discard();
    }

    private static final class Trace {
        final Vec3 start;
        final ExodusFlame.Sweep sweep;
        double time = Double.POSITIVE_INFINITY;
        Entity target;
        AABB surface;

        Trace(Vec3 start, Vec3 delta) {
            this.start = start;
            sweep = IceSmash.sweep(delta.x, delta.y, delta.z);
        }

        private static Vec3 closestPoint(AABB box, Vec3 point) {
            return new Vec3(Math.clamp(point.x, box.minX, box.maxX), Math.clamp(point.y, box.minY, box.maxY),
                    Math.clamp(point.z, box.minZ, box.maxZ));
        }

        void consider(AABB box, Entity entity) {
            double t = sweep.contact(box.minX - start.x, box.minY - start.y, box.minZ - start.z,
                    box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
            if (t >= time) return; // Solid cover wins an exact tie.
            // The one-block projectile is wider than its caster. The rear can already overlap
            // a wall at launch. For a convex box, separating motion cannot re-enter this step.
            if (t == 0) {
                var away = start.subtract(closestPoint(box, start));
                if (away.x * sweep.dx() + away.y * sweep.dy() + away.z * sweep.dz() > 1e-9) return;
            }
            time = t;
            target = entity;
            surface = box;
        }
    }

    private void advance(ServerLevel level, ServerPlayer caster) {
        double distance = IceSmash.distance(tickCount + 1);
        Vec3 start = getBoundingBox().getCenter();
        Vec3 end = origin.add(direction.scale(distance));
        Vec3 delta = end.subtract(start);
        var bounds = getBoundingBox().expandTowards(delta).inflate(1e-6);
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max)) {
            discard();
            return;
        }

        var trace = new Trace(start, delta);
        var context = CollisionContext.of(this);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos, context);
            for (var box : shape.toAabbs()) trace.consider(box.move(pos), null);
        }
        for (var other : level.getEntities(this, bounds, e -> e != caster && canHitEntity(e)))
            trace.consider(other.getBoundingBox(), other);

        if (trace.surface == null) {
            setPos(end.add(0, -IceSmash.RADIUS, 0));
            if (distance >= IceSmash.RANGE - IceSmash.RADIUS) discard();
            return;
        }

        Vec3 centre = start.lerp(end, trace.time);
        Vec3 contact = Trace.closestPoint(trace.surface, centre);
        Vec3 normal = centre.subtract(contact).normalize();
        if (normal.lengthSqr() < .5) normal = direction.reverse();
        setPos(contact.add(0, -IceSmash.RADIUS, 0));
        setDeltaMovement(Vec3.ZERO);
        entityData.set(NORMAL, normal.toVector3f());
        entityData.set(IMPACT, level.getGameTime());
        level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .85f, .82f);

        if (!(trace.target instanceof LivingEntity target) || !target.isAlive() || target instanceof ArmorStand
                || target.isSpectator() || caster.isAlliedTo(target)) return;
        if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) return;
        var water = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER);
        target.hurt(new DamageSource(water, this, caster, centre), IceSmash.DAMAGE);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
