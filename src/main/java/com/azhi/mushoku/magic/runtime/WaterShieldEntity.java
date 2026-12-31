package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.WaterShield;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.registry.ModEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A non-solid, stationary water surface. Only fire spells consult it, in their normal hit order. */
public final class WaterShieldEntity extends Entity {
    private static final EntityDataAccessor<Long> BORN =
            SynchedEntityData.defineId(WaterShieldEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> YAW =
            SynchedEntityData.defineId(WaterShieldEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> HIT =
            SynchedEntityData.defineId(WaterShieldEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> SPLASH =
            SynchedEntityData.defineId(WaterShieldEntity.class, EntityDataSerializers.VECTOR3);
    private WaterShield surface;
    private float cachedYaw;

    public WaterShieldEntity(EntityType<? extends WaterShieldEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(BORN, -1L).define(YAW, 0f).define(HIT, -1L).define(SPLASH, new Vector3f());
    }

    @Override protected void readAdditionalSaveData(CompoundTag data) {}
    @Override protected void addAdditionalSaveData(CompoundTag data) {}
    @Override public boolean isAttackable() { return false; }
    public long born() { return entityData.get(BORN); }
    public float heading() { return entityData.get(YAW); }
    public long lastHit() { return entityData.get(HIT); }
    public Vec3 splash() { return new Vec3(entityData.get(SPLASH)); }

    private WaterShield surface() {
        if (surface == null || heading() != cachedYaw) surface = new WaterShield(cachedYaw = heading());
        return surface;
    }

    private boolean active() {
        return !isRemoved() && born() >= 0 && WaterShield.active(level().getGameTime() - born());
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide() && !active()) discard();
    }

    static boolean raise(ServerPlayer caster) {
        var level = caster.serverLevel();
        var forward = Vec3.directionFromRotation(0, caster.getYRot()).normalize();
        var eye = caster.getEyePosition();
        var above = eye.add(forward.scale(WaterShield.OFFSET));
        var floor = above.add(0, -caster.getEyeHeight() - WaterShield.HEIGHT, 0);
        var centre = above.subtract(forward.scale(WaterShield.RADIUS));
        if (!level.hasChunksAt(BlockPos.containing(centre).offset(-4, 0, -4),
                BlockPos.containing(centre).offset(4, 0, 4))
                || level.clip(new ClipContext(eye, above, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, BarrierRay.spell(caster))).getType() != HitResult.Type.MISS) return noGround(caster);
        var hit = level.clip(new ClipContext(above, floor, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP || hit.isInside()
                || hit.getLocation().y + WaterShield.HEIGHT > level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(hit.getBlockPos())) return noGround(caster);

        var shield = new WaterShieldEntity(ModEntities.WATER_SHIELD.get(), level);
        shield.setPos(centre.x, hit.getLocation().y + WaterShield.LIFT, centre.z);
        shield.entityData.set(YAW, caster.getYRot());
        shield.entityData.set(BORN, level.getGameTime());
        if (!level.addFreshEntity(shield)) return false;
        level.playSound(null, hit.getBlockPos(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 1.25f, .84f);
        return true;
    }

    private static boolean noGround(ServerPlayer caster) {
        PlayerSpells.message(caster, "shield_ground");
        return false;
    }

    private static List<WaterShieldEntity> nearby(Level level, AABB path) {
        return level.getEntitiesOfClass(WaterShieldEntity.class, path.inflate(WaterShield.RADIUS + .01),
                WaterShieldEntity::active);
    }

    /** Return the distance to water, or infinity. Also used by the client fan and ring renderers. */
    public static double obstruction(Level level, Vec3 from, Vec3 to) {
        var delta = to.subtract(from);
        double nearest = Double.POSITIVE_INFINITY;
        for (var shield : nearby(level, new AABB(from, to))) {
            var p = from.subtract(shield.position());
            double t = shield.surface().ray(p.x, p.y, p.z, delta.x, delta.y, delta.z);
            if (t < nearest) nearest = t;
        }
        return Double.isFinite(nearest) ? nearest * delta.length() : nearest;
    }

    static boolean blocks(Level level, Vec3 from, Vec3 to) {
        return Double.isFinite(obstruction(level, from, to));
    }

    record Contact(WaterShieldEntity shield, double time, Vec3 point) {
        private static final Contact MISS = new Contact(null, Double.POSITIVE_INFINITY, Vec3.ZERO);

        boolean stopsBefore(double other) { return shield != null && time <= other + 1e-8; }

        void extinguish() {
            var level = (ServerLevel) shield.level();
            // Store only a local direction, so a late observer gets the same impact at large coordinates.
            var offset = point.subtract(shield.position()).normalize().scale(WaterShield.RADIUS);
            shield.entityData.set(SPLASH, offset.toVector3f());
            shield.entityData.set(HIT, level.getGameTime());
            level.playSound(null, BlockPos.containing(shield.position().add(offset)), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, 1.1f, 1.18f);
        }
    }

    static Contact trace(Level level, AABB bounds, Vec3 start, ExodusFlame.Sweep motion) {
        var nearest = Contact.MISS;
        for (var shield : nearby(level, bounds)) {
            var p = start.subtract(shield.position());
            double t = shield.surface().contact(p.x, p.y, p.z, motion);
            if (t < nearest.time) nearest = new Contact(shield, t,
                    start.add(t * motion.dx(), t * motion.dy(), t * motion.dz()));
        }
        return nearest;
    }

    static Contact slice(Level level, AABB bounds, Vec3 start, FlameSlice.Edge edge, double distance) {
        var nearest = Contact.MISS;
        for (var shield : nearby(level, bounds)) {
            var p = start.subtract(shield.position());
            var hit = shield.surface().slice(p.x, p.y, p.z, edge, distance);
            if (hit.time() >= nearest.time) continue;
            double step = FlameSlice.step(distance) * hit.time();
            var offset = edge.forward().times(step).plus(edge.offset(hit.u()).times(FlameSlice.opening(distance + step)));
            nearest = new Contact(shield, hit.time(), start.add(offset.x(), offset.y(), offset.z()));
        }
        return nearest;
    }
}
