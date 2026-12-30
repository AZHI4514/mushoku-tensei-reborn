package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.SonicBoom;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.core.fire.FlameSlice.Hit;
import com.azhi.mushoku.registry.ModEntities;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.CommonHooks;

/** The centre passes through a single opening. Each hit must also clear its own lane. */
public final class SonicBoomEntity extends SpellProjectile {
    private static final ResourceKey<DamageType> WIND = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "wind"));
    private static final EntityDataAccessor<Float> YAW =
            SynchedEntityData.defineId(SonicBoomEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH =
            SynchedEntityData.defineId(SonicBoomEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DISTANCE =
            SynchedEntityData.defineId(SonicBoomEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> STOPPED =
            SynchedEntityData.defineId(SonicBoomEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> CUTS =
            SynchedEntityData.defineId(SonicBoomEntity.class, EntityDataSerializers.INT);
    private final Set<UUID> struck = new HashSet<>();

    public SonicBoomEntity(EntityType<? extends SonicBoomEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(YAW, 0f).define(PITCH, 0f).define(DISTANCE, 0f).define(STOPPED, -1L).define(CUTS, 0);
    }

    public double distance() { return entityData.get(DISTANCE); }
    public long stopped() { return entityData.get(STOPPED); }
    public int cuts() { return entityData.get(CUTS); }
    public FlameSlice.Edge edge() { return SonicBoom.edge(entityData.get(YAW), entityData.get(PITCH)); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var blade = new SonicBoomEntity(ModEntities.SONIC_BOOM.get(), level);
        blade.attackFrom(caster);
        blade.setPos(caster.getEyePosition());
        blade.entityData.set(YAW, caster.getYRot());
        blade.entityData.set(PITCH, caster.getXRot());
        if (!level.addFreshEntity(blade)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, .85f, 1.35f);
        level.playSound(null, caster.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .75f, 1.6f);
        blade.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (stopped() >= 0) {
            entityData.set(CUTS, 0);
            if (level.getGameTime() - stopped() >= SonicBoom.FADE_TICKS) discard();
            return;
        }
        if (getOwner() instanceof ServerPlayer owner && owner.isAlive() && !owner.isSpectator()
                && owner.level() == level) advance(level, owner);
        else discard();
    }

    private Hit contact(FlameSlice.Sweep sweep, AABB box) {
        return sweep.contact(box.minX - getX(), box.minY - getY(), box.minZ - getZ(),
                box.maxX - getX(), box.maxY - getY(), box.maxZ - getZ());
    }

    // Full blocks stop the centre ray, not the curved tips. Also test earlier walls for a
    // target behind an opening, using its lateral position projected into the tilted blade plane.
    private static double wallFraction(ServerLevel level, Vec3 start, Vec3 end) {
        return BlockGetter.traverseBlocks(start, end, level, (world, pos) -> {
            if (!world.hasChunkAt(pos)) return 0.0;
            if (!world.getBlockState(pos).isCollisionShapeFullBlock(world, pos)) return null;
            var box = new AABB(pos);
            if (box.contains(start)) return 0.0;
            var point = box.clip(start, end).orElse(end);
            return start.distanceTo(point) / start.distanceTo(end);
        }, world -> Double.POSITIVE_INFINITY);
    }

    private boolean covered(ServerLevel level, FlameSlice.Edge edge, Vec3 forward, LivingEntity target) {
        var origin = position().subtract(forward.scale(distance()));
        var centre = target.getBoundingBox().getCenter().subtract(origin);
        var span = new Vec3(edge.span().x(), 0, edge.span().z());
        var start = origin.add(span.scale(Math.clamp(centre.dot(span), -SonicBoom.HALF_SPAN, SonicBoom.HALF_SPAN)));
        var end = start.add(forward.scale(Math.clamp(centre.dot(forward), 0, SonicBoom.RANGE)));
        return Double.isFinite(wallFraction(level, start, end));
    }

    // Wind is in no_knockback. Vanilla would otherwise add a second, sometimes random,
    // horizontal impulse. Keep the NeoForge veto and the target's knockback resistance.
    private static void drive(LivingEntity target, Vec3 forward) {
        var push = CommonHooks.onLivingKnockBack(target, (float) SonicBoom.IMPULSE, -forward.x, -forward.z);
        if (push.isCanceled()) return;
        double strength = push.getStrength() * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (strength <= 0) return;
        // A resting mob retains a negative vertical velocity from its last gravity tick.
        // Cancel only that ground reaction. Keep jumps and the momentum of falling targets.
        double down = target.onGround() ? Math.min(0, target.getDeltaMovement().y) : 0;
        double lift = (forward.y + SonicBoom.LIFT / SonicBoom.IMPULSE) * strength;
        target.push(-push.getRatioX() * strength, lift - down, -push.getRatioZ() * strength);
        target.hurtMarked = true;
    }

    private void advance(ServerLevel level, ServerPlayer owner) {
        var edge = edge();
        var sweep = edge.sweep(distance(), SonicBoom.SPEED, SonicBoom.RANGE);
        var f = edge.forward();
        var forward = new Vec3(f.x(), f.y(), f.z());
        double step = Math.min(SonicBoom.SPEED, SonicBoom.RANGE - distance());
        var delta = forward.scale(step);
        var end = position().add(delta);
        var bounds = new AABB(position(), end).inflate(SonicBoom.HALF_SPAN + .3);
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max)) {
            discard();
            return;
        }

        double stop = wallFraction(level, position(), end);
        var context = CollisionContext.of(this);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var earth = EarthCollision.at(level, pos, Shapes.empty());
            var shape = ConfinementData.collision(level, pos, context, earth);
            if (shape.isEmpty()) continue;
            for (var part : shape.toAabbs()) stop = Math.min(stop, contact(sweep, part.move(pos)).time());
        }

        int cuts = 0;
        var wind = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WIND);
        var source = new DamageSource(wind, this, owner);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == owner || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || owner.isAlliedTo(target) || struck.contains(target.getUUID())
                    || target instanceof Player p && (p.isCreative() || !owner.canHarmPlayer(p))) continue;
            Hit hit = contact(sweep, target.getBoundingBox());
            if (hit.time() >= stop || covered(level, edge, forward, target)) continue;
            struck.add(target.getUUID());
            if (target.hurt(source, SonicBoom.DAMAGE)) {
                drive(target, forward);
                cuts |= 1 << (int) Math.round((hit.u() + 1) * .5 * FlameSlice.SECTIONS);
            }
        }
        double fraction = Math.min(1, stop);
        setPos(position().add(delta.scale(fraction)));
        entityData.set(DISTANCE, (float) (distance() + fraction * step));
        if (Double.isFinite(stop) || distance() >= SonicBoom.RANGE) {
            entityData.set(STOPPED, level.getGameTime());
            if (Double.isFinite(stop)) cuts |= 1 << (FlameSlice.SECTIONS / 2);
        }
        if (cuts != 0) level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, .65f, 1.18f);
        entityData.set(CUTS, cuts);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
