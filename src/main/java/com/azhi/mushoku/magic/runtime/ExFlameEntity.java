package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.magic.core.fire.ExFlame;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** The tracked projectile becomes the short-lived plume. Only the transition deals damage. */
public final class ExFlameEntity extends SpellProjectile implements GeoEntity {
    private static final RawAnimation FLIGHT = RawAnimation.begin().thenLoop("animation.fire_ex_flame.flight");
    private static final EntityDataAccessor<Long> IMPACT =
            SynchedEntityData.defineId(ExFlameEntity.class, EntityDataSerializers.LONG);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private double travelled;

    public ExFlameEntity(EntityType<? extends ExFlameEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "flight", 0, state -> state.setAndContinue(FLIGHT)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(IMPACT, -1L); }

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    public long impactTime() { return entityData.get(IMPACT); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var ball = new ExFlameEntity(ModEntities.EX_FLAME.get(), level);
        ball.attackFrom(caster);
        ball.setPos(caster.getEyePosition().add(0, -ExFlame.RADIUS, 0));
        ball.setDeltaMovement(caster.getLookAngle().scale(ExFlame.SPEED));
        if (!level.addFreshEntity(ball)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.25f, .66f);
        // Sweep right from the eye so a wall immediately in front of the caster cannot be skipped.
        ball.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (impactTime() >= 0) {
            if (level.getGameTime() - impactTime() >= ExFlame.PLUME_TICKS) discard();
        } else if (getOwner() instanceof ServerPlayer player && player.level() == level && !player.isRemoved()) {
            advance(level, player);
        } else discard();
    }

    private record Hit(double time, Vec3 point, boolean water) {
        Hit nearer(Vec3 start, Vec3 delta, AABB box, boolean wet) {
            double t = ExFlame.contact(delta.x, delta.y, delta.z, box.minX - start.x, box.minY - start.y,
                    box.minZ - start.z, box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
            if (t >= time) return this;
            Vec3 centre = start.add(delta.scale(t));
            var surface = new Vec3(Math.clamp(centre.x, box.minX, box.maxX),
                    Math.clamp(centre.y, box.minY, box.maxY), Math.clamp(centre.z, box.minZ, box.maxZ));
            // Keep line-of-sight rays on the exposed side of the hit face.
            return new Hit(t, surface.add(centre.subtract(surface).scale(.01)), wet);
        }
    }

    private void advance(ServerLevel level, ServerPlayer caster) {
        double step = ExFlame.step(travelled);
        Vec3 delta = getDeltaMovement().normalize().scale(step);
        Vec3 start = getBoundingBox().getCenter();
        AABB bounds = getBoundingBox().expandTowards(delta).inflate(1e-6);
        BlockPos min = BlockPos.containing(bounds.getMinPosition()).below();
        BlockPos max = BlockPos.containing(bounds.getMaxPosition());
        if (step <= 0 || delta.lengthSqr() == 0 || !level.hasChunksAt(min, max)) {
            discard();
            return;
        }
        Hit hit = new Hit(Double.POSITIVE_INFINITY, null, false);
        var context = CollisionContext.of(this);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var state = level.getBlockState(pos);
            for (var box : state.getCollisionShape(level, pos, context).toAabbs())
                hit = hit.nearer(start, delta, box.move(pos), false);
            var fluid = state.getFluidState();
            if (fluid.is(FluidTags.WATER)) {
                for (var box : fluid.getShape(level, pos).toAabbs())
                    hit = hit.nearer(start, delta, box.move(pos), true);
            }
        }
        for (var target : level.getEntities(this, bounds, other -> other != caster && canHitEntity(other)))
            hit = hit.nearer(start, delta, target.getBoundingBox(), false);

        var shield = WaterShieldEntity.trace(level, bounds, start,
                new ExodusFlame.Sweep(delta.x, delta.y, delta.z, ExFlame.RADIUS, ExFlame.RADIUS));
        if (shield.stopsBefore(hit.time())) {
            shield.extinguish();
            discard();
            return;
        }
        if (hit.point() == null) {
            setPos(position().add(delta));
            travelled += step;
            if (travelled >= ExFlame.RANGE) discard();
        } else if (hit.water()) {
            Vec3 p = hit.point();
            level.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 12, .4, .25, .4, .04);
            level.playSound(null, BlockPos.containing(p), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1, 1);
            discard();
        } else {
            setPos(hit.point().add(0, -ExFlame.RADIUS, 0));
            setDeltaMovement(Vec3.ZERO);
            entityData.set(IMPACT, level.getGameTime());
            ExFlameImpact.apply(level, caster, this, hit.point());
        }
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
