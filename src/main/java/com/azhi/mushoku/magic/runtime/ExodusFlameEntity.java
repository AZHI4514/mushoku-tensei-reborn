package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.registry.ModEntities;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class ExodusFlameEntity extends Projectile implements GeoEntity {
    private static final EntityDataAccessor<Long> LAUNCHED =
            SynchedEntityData.defineId(ExodusFlameEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> STOPPED =
            SynchedEntityData.defineId(ExodusFlameEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<BlockPos> BASE =
            SynchedEntityData.defineId(ExodusFlameEntity.class, EntityDataSerializers.BLOCK_POS);
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> struck = new HashSet<>();
    private double travelled;
    private int spreading;

    public ExodusFlameEntity(EntityType<? extends ExodusFlameEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LAUNCHED, 0L).define(STOPPED, -1L).define(BASE, BlockPos.ZERO);
    }

    public long launched() { return entityData.get(LAUNCHED); }
    public long stopped() { return entityData.get(STOPPED); }
    public BlockPos base() { return entityData.get(BASE); }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var profile = RawAnimation.begin().thenLoop("animation.water_ball.idle");
        controllers.add(new AnimationController<>(this, "core", 0, state -> state.setAndContinue(profile)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var flame = new ExodusFlameEntity(ModEntities.EXODUS.get(), level);
        flame.setOwner(caster);
        flame.setPos(caster.getEyePosition());
        flame.setDeltaMovement(caster.getLookAngle().normalize().scale(ExodusFlame.SPEED));
        flame.entityData.set(LAUNCHED, level.getGameTime());
        if (!level.addFreshEntity(flame)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 2f, .55f);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!(getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.isSpectator()
                || owner.level() != level) {
            discard();
            return;
        }
        if (stopped() >= 0) {
            if (++spreading <= ExodusFlame.SPREAD_TICKS) ExodusTerrain.spread(owner, position(), spreading);
            if (spreading >= ExodusFlame.AFTERGLOW_TICKS) discard();
            return;
        }
        double step = Math.min(ExodusFlame.SPEED, ExodusFlame.RANGE - travelled);
        Vec3 start = position(), delta = getDeltaMovement().normalize().scale(step);
        double radius = ExodusFlame.radius(travelled + step);
        var sweep = new ExodusFlame.Sweep(delta.x, delta.y, delta.z, ExodusFlame.radius(travelled), radius);
        var bounds = new AABB(start, start.add(delta)).inflate(radius + 1e-7);
        var shield = WaterShieldEntity.trace(level, bounds, start, sweep);
        double stop = ExodusTerrain.carve(owner, start, bounds, sweep, shield.time());
        strike(level, owner, start, bounds, sweep, stop);
        if (shield.stopsBefore(stop)) {
            shield.extinguish();
            discard();
            return;
        }
        setPos(start.add(delta.scale(Math.min(1, stop))));
        travelled += step * Math.min(1, stop);
        if (stop != ExodusFlame.MISS || travelled >= ExodusFlame.RANGE) {
            setDeltaMovement(Vec3.ZERO);
            entityData.set(STOPPED, level.getGameTime());
            FlameExplosion.detonate(owner, this, position(), ExodusFlame.EXPLOSION_POWER);
            entityData.set(BASE, ExodusTerrain.base(level, position()));
            ExodusTerrain.spread(owner, position(), 0);
            level.playSound(null, blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.4f, .6f);
        }
    }

    private void strike(ServerLevel level, ServerPlayer owner, Vec3 start, AABB bounds,
                        ExodusFlame.Sweep sweep, double stop) {
        var fire = new DamageSource(level.damageSources().inFire().typeHolder(), this, owner);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == owner || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || target.fireImmune() || target.hasEffect(MobEffects.FIRE_RESISTANCE) || owner.isAlliedTo(target)
                    || target instanceof Player p && (p.isCreative() || !owner.canHarmPlayer(p))) continue;
            var b = target.getBoundingBox().move(-start.x, -start.y, -start.z);
            double at = sweep.contact(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (at < stop && struck.add(target.getUUID())) target.hurt(fire, ExodusFlame.DAMAGE);
        }
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
