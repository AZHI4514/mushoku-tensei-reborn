package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.magic.core.fire.Fireball;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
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

/** A single direct hit. The stationary flash is still tracked, but cannot deal damage. */
public final class FireballEntity extends SpellProjectile implements GeoEntity {
    private static final RawAnimation FLIGHT = RawAnimation.begin().thenLoop("animation.fire_fireball.flight");
    private static final EntityDataAccessor<Long> IMPACT =
            SynchedEntityData.defineId(FireballEntity.class, EntityDataSerializers.LONG);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private Vec3 origin;
    private Vec3 direction;
    private boolean fireworks;

    public FireballEntity(EntityType<? extends FireballEntity> type, Level level) {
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
        var ball = new FireballEntity(ModEntities.FIREBALL.get(), level);
        ball.fireworks = PlayerChants.fireworks(caster);
        if (ball.fireworks) ball.setOwner(caster);
        else ball.attackFrom(caster);
        ball.origin = caster.getEyePosition();
        ball.direction = caster.getLookAngle().normalize();
        ball.setPos(ball.origin.add(0, -Fireball.RADIUS, 0));
        ball.setDeltaMovement(ball.direction.scale(Fireball.SPEED));
        if (!level.addFreshEntity(ball)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .72f, 1.32f);
        // Include the space between the eye and the extended palm, even on the spawn tick.
        ball.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (impactTime() >= 0) {
            if (level.getGameTime() - impactTime() >= Fireball.FLASH_TICKS) discard();
        } else if (origin != null && getOwner() instanceof ServerPlayer player
                && player.level() == level && !player.isRemoved()) {
            advance(level, player);
        } else discard();
    }

    /** Blocks and water are tested first, so an exact tie cannot damage an entity behind cover. */
    private static final class Trace {
        final Vec3 start;
        final ExodusFlame.Sweep sweep;
        double time = Double.POSITIVE_INFINITY;
        Entity target;
        boolean water;

        Trace(Vec3 start, Vec3 delta) {
            this.start = start;
            sweep = Fireball.sweep(delta.x, delta.y, delta.z);
        }

        void consider(AABB box, Entity entity, boolean wet) {
            double t = sweep.contact(box.minX - start.x, box.minY - start.y, box.minZ - start.z,
                    box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
            if (t >= time) return;
            time = t;
            target = entity;
            water = wet;
        }
    }

    private void advance(ServerLevel level, ServerPlayer caster) {
        double distance = Fireball.distance(tickCount + 1);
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
            var state = level.getBlockState(pos);
            var fluid = state.getFluidState();
            if (fluid.is(FluidTags.WATER))
                for (var box : fluid.getShape(level, pos).toAabbs()) trace.consider(box.move(pos), null, true);
            for (var box : state.getCollisionShape(level, pos, context).toAabbs())
                trace.consider(box.move(pos), null, false);
        }
        for (var other : level.getEntities(this, bounds, e -> e != caster && canHitEntity(e)))
            trace.consider(other.getBoundingBox(), other, false);

        var shield = WaterShieldEntity.trace(level, bounds, start, trace.sweep);
        if (shield.stopsBefore(trace.time)) {
            shield.extinguish();
            discard();
            return;
        }
        if (!Double.isFinite(trace.time)) {
            setPos(end.add(0, -Fireball.RADIUS, 0));
            if (distance >= Fireball.RANGE - Fireball.RADIUS) {
                if (fireworks || Fireball.straightUp(direction.x, direction.y, direction.z))
                    FireballBurst.send(level, getUUID(), end);
                discard();
            }
            return;
        }
        // Leave the flash on the near side of the surface, including on thin panes.
        Vec3 point = start.lerp(end, trace.time);
        setPos(point.add(0, -Fireball.RADIUS, 0));
        if (trace.water) {
            level.sendParticles(ParticleTypes.CLOUD, point.x, point.y, point.z, 5, .12, .09, .12, .025);
            level.playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .6f, 1.5f);
            discard();
            return;
        }
        // Water still wins. A display shot ends here, before the damaging impact path.
        if (fireworks) {
            FireballBurst.send(level, getUUID(), point);
            discard();
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        entityData.set(IMPACT, level.getGameTime());
        level.playSound(null, blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, .66f, 1.54f);
        if (trace.target instanceof LivingEntity target) hit(level, caster, target, point);
    }

    private void hit(ServerLevel level, ServerPlayer caster, LivingEntity target, Vec3 point) {
        if (!target.isAlive() || target instanceof ArmorStand || target.isSpectator() || caster.isAlliedTo(target)
                || target.fireImmune() || target.hasEffect(MobEffects.FIRE_RESISTANCE)) return;
        if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) return;
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FIREBALL);
        var fire = new DamageSource(type, this, caster, point);
        if (target.hurt(fire, Fireball.DAMAGE) && !target.isInWaterRainOrBubble())
            target.igniteForSeconds(Fireball.BURN_SECONDS);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
