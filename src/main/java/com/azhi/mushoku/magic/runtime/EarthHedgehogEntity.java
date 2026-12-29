package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SphereSweep;
import com.azhi.mushoku.magic.core.earth.HedgehogPlan;
import com.azhi.mushoku.registry.ModEntities;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import static com.azhi.mushoku.magic.core.earth.HedgehogPlan.STONE_RADIUS;

/** A single tracked stone becomes the eruption. The whole field travels in one metadata update. */
public final class EarthHedgehogEntity extends Projectile {
    private static final EntityDataAccessor<CompoundTag> FIELD =
            SynchedEntityData.defineId(EarthHedgehogEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private final Set<UUID> struck = new HashSet<>();
    private HedgehogField field;
    private double travelled;

    public EarthHedgehogEntity(EntityType<? extends EarthHedgehogEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FIELD, new CompoundTag());
    }

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (FIELD.equals(key)) field = HedgehogField.decode(entityData.get(FIELD));
    }

    public HedgehogField field() { return field; }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var stone = new EarthHedgehogEntity(ModEntities.HEDGEHOG.get(), level);
        stone.setOwner(caster);
        stone.setPos(caster.getEyePosition().add(0, -STONE_RADIUS, 0));
        stone.setDeltaMovement(caster.getLookAngle().scale(HedgehogPlan.SPEED));
        if (!level.addFreshEntity(stone)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, .9f, .64f);
        stone.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!(getOwner() instanceof ServerPlayer caster) || caster.level() != level || caster.isRemoved()) {
            discard();
        } else if (field == null) {
            advance(level, caster);
        } else {
            long age = level.getGameTime() - field.born();
            if (age >= HedgehogPlan.END) discard();
            else if (age > 0 && age <= HedgehogPlan.LAST_RISE) {
                if (age == 2) level.playSound(null, blockPosition(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 2, .55f);
                field.pierce(level, caster, this, struck, (int) age);
            }
        }
    }

    private record Contact(double time, Vec3 point) {
        Contact nearer(Vec3 start, Vec3 step, AABB box) {
            double t = SphereSweep.contact(STONE_RADIUS, step.x, step.y, step.z,
                    box.minX - start.x, box.minY - start.y, box.minZ - start.z,
                    box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
            if (t >= time) return this;
            Vec3 centre = start.add(step.scale(t));
            Vec3 surface = new Vec3(Math.clamp(centre.x, box.minX, box.maxX),
                    Math.clamp(centre.y, box.minY, box.maxY), Math.clamp(centre.z, box.minZ, box.maxZ));
            // Ground rays must start outside the face, including on the negative side of a wall.
            return new Contact(t, surface.lerp(centre, .04));
        }
    }

    private void advance(ServerLevel level, ServerPlayer caster) {
        double distance = Math.min(HedgehogPlan.SPEED, HedgehogPlan.RANGE - travelled);
        Vec3 step = getDeltaMovement().normalize().scale(distance);
        Vec3 start = getBoundingBox().getCenter();
        var bounds = getBoundingBox().expandTowards(step).inflate(1e-6);
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (step.lengthSqr() == 0 || !level.hasChunksAt(min, max)) {
            discard();
            return;
        }
        var hit = new Contact(Double.POSITIVE_INFINITY, null);
        var context = CollisionContext.of(this);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos, context);
            for (var box : shape.toAabbs()) hit = hit.nearer(start, step, box.move(pos));
        }
        for (var other : level.getEntities(this, bounds, e -> e != caster && canHitEntity(e)))
            hit = hit.nearer(start, step, other.getBoundingBox());

        if (hit.point() == null) {
            setPos(position().add(step));
            travelled += distance;
            if (travelled >= HedgehogPlan.RANGE) discard();
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        setPos(hit.point());
        level.playSound(null, blockPosition(), SoundEvents.STONE_HIT, SoundSource.PLAYERS, 1.5f, .68f);
        var eruption = HedgehogField.place(level, hit.point(), getUUID().getLeastSignificantBits());
        entityData.set(FIELD, eruption.encode());
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
