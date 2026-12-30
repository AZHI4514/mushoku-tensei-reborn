package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SphereSweep;
import com.azhi.mushoku.magic.core.earth.RockBullet;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One tracked stone. After impact only the short, harmless spray of fragments remains. */
public final class RockBulletEntity extends SpellProjectile {
    private static final EntityDataAccessor<CompoundTag> IMPACT =
            SynchedEntityData.defineId(RockBulletEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private Vec3 origin;
    private Vec3 direction;
    private Impact impact;

    public RockBulletEntity(EntityType<? extends RockBulletEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public record Impact(long time, Vec3 point, Vec3 normal) {}
    public Impact impact() { return impact; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(IMPACT, new CompoundTag());
    }

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!IMPACT.equals(key)) return;
        var tag = entityData.get(IMPACT);
        if (!tag.isEmpty()) impact = new Impact(tag.getLong("Time"),
                new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                new Vec3(tag.getFloat("Nx"), tag.getFloat("Ny"), tag.getFloat("Nz")));
    }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var stone = new RockBulletEntity(ModEntities.ROCK_BULLET.get(), level);
        stone.attackFrom(caster);
        stone.origin = caster.getEyePosition();
        stone.direction = caster.getLookAngle().normalize();
        stone.setPos(stone.origin.add(0, -RockBullet.RADIUS, 0));
        stone.setDeltaMovement(stone.direction.scale(RockBullet.SPEED));
        if (!level.addFreshEntity(stone)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, .65f, 1.65f);
        stone.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (impact != null) {
            if (level.getGameTime() - impact.time() >= RockBullet.DEBRIS_TICKS) discard();
        } else if (origin != null && getOwner() instanceof ServerPlayer caster
                && caster.level() == level && !caster.isRemoved()) {
            advance(level, caster);
        } else discard();
    }

    private record Contact(double time, Vec3 point, Vec3 normal, Entity target) {
        Contact nearer(Vec3 start, Vec3 step, AABB box, Entity other) {
            double t = SphereSweep.contact(RockBullet.RADIUS, step.x, step.y, step.z,
                    box.minX - start.x, box.minY - start.y, box.minZ - start.z,
                    box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
            if (t >= time) return this; // Test solids first so cover wins ties.
            var centre = start.add(step.scale(t));
            var surface = new Vec3(Math.clamp(centre.x, box.minX, box.maxX),
                    Math.clamp(centre.y, box.minY, box.maxY), Math.clamp(centre.z, box.minZ, box.maxZ));
            var outward = centre.subtract(surface);
            if (t == 0 && outward.dot(step) > 1e-9) return this;
            var n = outward.lengthSqr() < 1e-12 ? step.normalize().reverse() : outward.normalize();
            return new Contact(t, surface, n, other);
        }
    }

    private void advance(ServerLevel level, ServerPlayer caster) {
        double distance = RockBullet.distance(tickCount + 1);
        Vec3 start = getBoundingBox().getCenter();
        Vec3 end = origin.add(direction.scale(distance));
        Vec3 step = end.subtract(start);
        AABB bounds = getBoundingBox().expandTowards(step).inflate(1e-6);
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max)) {
            discard();
            return;
        }

        var hit = new Contact(Double.POSITIVE_INFINITY, null, null, null);
        var context = CollisionContext.of(this);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos, context);
            for (var box : shape.toAabbs()) hit = hit.nearer(start, step, box.move(pos), null);
        }
        for (var other : level.getEntities(this, bounds, e -> e != caster && canHitEntity(e)))
            hit = hit.nearer(start, step, other.getBoundingBox(), other);

        if (hit.point() == null) {
            setPos(end.add(0, -RockBullet.RADIUS, 0));
            if (distance >= RockBullet.RANGE - RockBullet.RADIUS) discard();
            return;
        }
        shatter(level, hit);
        if (!(hit.target() instanceof LivingEntity target) || !target.isAlive() || target.isSpectator()
                || target instanceof ArmorStand || caster.isAlliedTo(target)) return;
        if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) return;
        target.hurt(level.damageSources().thrown(this, caster), RockBullet.DAMAGE);
    }

    private void shatter(ServerLevel level, Contact hit) {
        setPos(hit.point().add(0, -RockBullet.RADIUS, 0));
        setDeltaMovement(Vec3.ZERO);
        // A small projectile can travel three blocks between movement packets. Send the actual
        // contact with the birth tick so a late viewer never sees a burst inside the wall.
        var tag = new CompoundTag();
        tag.putLong("Time", level.getGameTime());
        tag.putDouble("X", hit.point().x);
        tag.putDouble("Y", hit.point().y);
        tag.putDouble("Z", hit.point().z);
        tag.putFloat("Nx", (float) hit.normal().x);
        tag.putFloat("Ny", (float) hit.normal().y);
        tag.putFloat("Nz", (float) hit.normal().z);
        entityData.set(IMPACT, tag);
        level.playSound(null, blockPosition(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, .8f, 1.35f);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
