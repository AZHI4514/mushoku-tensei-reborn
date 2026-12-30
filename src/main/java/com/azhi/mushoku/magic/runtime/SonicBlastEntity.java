package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SonicBlast;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A fixed release point with one expanding, server-timed wave. */
public final class SonicBlastEntity extends SpellProjectile {
    private static final EntityDataAccessor<Float> YAW =
            SynchedEntityData.defineId(SonicBlastEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH =
            SynchedEntityData.defineId(SonicBlastEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(SonicBlastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> IMPACT_TICK =
            SynchedEntityData.defineId(SonicBlastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> IMPACT =
            SynchedEntityData.defineId(SonicBlastEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockState> MATERIAL =
            SynchedEntityData.defineId(SonicBlastEntity.class, EntityDataSerializers.BLOCK_STATE);
    private final Set<UUID> struck = new HashSet<>();
    private final SonicBreach breach = new SonicBreach();
    private int feet;

    public SonicBlastEntity(EntityType<? extends SonicBlastEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(YAW, 0f).define(PITCH, 0f).define(AGE, 0);
        data.define(IMPACT_TICK, -1).define(IMPACT, BlockPos.ZERO).define(MATERIAL, Blocks.AIR.defaultBlockState());
    }

    public int impactTick() { return entityData.get(IMPACT_TICK); }
    public BlockState material() { return entityData.get(MATERIAL); }
    public BlockPos impact() { return entityData.get(IMPACT); }
    public int age() { return entityData.get(AGE); }

    public Vec3 forward() {
        return Vec3.directionFromRotation(entityData.get(PITCH), entityData.get(YAW)).normalize();
    }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var wave = new SonicBlastEntity(ModEntities.SONIC_BLAST.get(), level);
        wave.attackFrom(caster);
        wave.setPos(caster.getEyePosition());
        wave.feet = caster.getBlockY();
        wave.entityData.set(YAW, caster.getYRot());
        wave.entityData.set(PITCH, caster.getXRot());
        if (!level.addFreshEntity(wave)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1, 1.35f);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!(getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.isSpectator()
                || owner.level() != level || age() >= SonicBlast.FLIGHT + SonicBlast.FADE) {
            discard();
            return;
        }
        int tick = age() + 1;
        entityData.set(AGE, tick);
        if (tick > SonicBlast.FLIGHT) return;

        Vec3 axis = forward();
        double front = SonicBlast.distance(tick);
        var bounds = new AABB(position().add(axis.scale(front - SonicBlast.SPEED)),
                position().add(axis.scale(front))).inflate(SonicBlast.radius(front) + .001);
        var contact = breach.advance(this, owner, axis, bounds, feet);
        // A slow client may consume several age updates in one tick. Keep the latest
        // actual wall contact until the next contact or removal, including for late tracking.
        if (contact != null) {
            entityData.set(IMPACT_TICK, tick);
            entityData.set(MATERIAL, contact.state());
            entityData.set(IMPACT, contact.pos());
            var sound = contact.state().getSoundType(level, contact.pos(), owner);
            level.playSound(null, contact.pos(), sound.getBreakSound(), SoundSource.BLOCKS, 1f, .78f);
        }
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == owner || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || owner.isAlliedTo(target) || target instanceof Player p && (p.isCreative() || !owner.canHarmPlayer(p))
                    || struck.contains(target.getUUID()) || !reaches(axis, target.getBoundingBox())) continue;
            struck.add(target.getUUID());
            // Replace vanilla hurt recoil with one directed impulse, retaining momentum from before the hit.
            Vec3 before = target.getDeltaMovement();
            if (!target.hurt(level.damageSources().indirectMagic(this, owner), SonicBlast.DAMAGE)) continue;
            double force = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            target.setDeltaMovement(before.add(axis.scale(SonicBlast.PUSH).add(0, SonicBlast.LIFT, 0).scale(force)));
            target.hurtMarked = true;
        }
    }

    boolean inside(Vec3 axis, Vec3 point) {
        Vec3 offset = point.subtract(position());
        double along = offset.dot(axis);
        return SonicBlast.crosses(age(), along, offset.lengthSqr() - along * along);
    }

    // Aim and cover must refer to the same point on a target. Include the nearest point
    // on the box to the axis for low creatures and large targets straddling the rim.
    private boolean reaches(Vec3 axis, AABB box) {
        Vec3 center = box.getCenter();
        Vec3 near = position().add(axis.scale(center.subtract(position()).dot(axis)));
        if (exposed(axis, new Vec3(Math.clamp(near.x, box.minX, box.maxX),
                Math.clamp(near.y, box.minY, box.maxY), Math.clamp(near.z, box.minZ, box.maxZ)))) return true;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            if (exposed(axis, center.add(x * box.getXsize() * .5, y * box.getYsize() * .5, z * box.getZsize() * .5)))
                return true;
        }
        return false;
    }

    private boolean exposed(Vec3 axis, Vec3 point) {
        return inside(axis, point) && clearTo(point, null);
    }

    /** Also used by the client for wave occlusion. A terrain query may hit its own destination. */
    public boolean clearTo(Vec3 point, BlockPos destination) {
        var path = new AABB(position(), point);
        if (!level().hasChunksAt(BlockPos.containing(path.getMinPosition()), BlockPos.containing(path.getMaxPosition())))
            return false;
        BlockHitResult hit = level().clip(new ClipContext(position(), point,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(destination);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
