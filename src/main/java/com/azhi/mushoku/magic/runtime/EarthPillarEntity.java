package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.earth.PillarPlan;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One cast, one locked column. The same tracked entity carries the impact through its fade. */
public final class EarthPillarEntity extends Projectile {
    private static final EntityDataAccessor<Float> ORIGIN =
            SynchedEntityData.defineId(EarthPillarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(EarthPillarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> IMPACT =
            SynchedEntityData.defineId(EarthPillarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> STOP =
            SynchedEntityData.defineId(EarthPillarEntity.class, EntityDataSerializers.FLOAT);
    private final Set<UUID> struck = new HashSet<>();
    private long expires;

    public EarthPillarEntity(EntityType<? extends EarthPillarEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ORIGIN, 0f).define(AGE, 0).define(IMPACT, -1).define(STOP, 0f);
    }

    public double originY() { return entityData.get(ORIGIN); }
    public int age() { return entityData.get(AGE); }
    public int impactAge() { return entityData.get(IMPACT); }
    public double stopY() { return entityData.get(STOP); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var aim = target(caster);
        if (aim != null) {
            var rock = new EarthPillarEntity(ModEntities.EARTH_PILLAR.get(), level);
            rock.setOwner(caster);
            rock.setPos(aim.add(0, PillarPlan.HEIGHT, 0));
            rock.entityData.set(ORIGIN, (float) rock.getY());
            rock.expires = level.getGameTime() + PillarPlan.LAST_FALL + PillarPlan.DEBRIS;
            if (rock.getBoundingBox().maxY <= level.getMaxBuildHeight()
                    && rock.firstBlock(level, rock.getBoundingBox()) > 0 && level.addFreshEntity(rock)) {
                rock.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, .62f);
                return true;
            }
        }
        PlayerSpells.message(caster, "pillar_blocked");
        return false;
    }

    private static Vec3 target(ServerPlayer caster) {
        var level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        // Both block and AABB clips exclude the far endpoint. Include first contact at exactly 48 blocks.
        Vec3 end = eye.add(caster.getLookAngle().normalize().scale(PillarPlan.RANGE + 1e-7));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 limit = block.getLocation();
        Vec3 aim = block.getType() == HitResult.Type.MISS ? null : limit;
        double nearest = eye.distanceToSqr(limit);
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, limit).inflate(.5),
                e -> e != caster && e.isAlive() && e.isPickable() && !e.isSpectator() && !(e instanceof ArmorStand))) {
            var hit = mob.getBoundingBox().clip(eye, limit);
            if (hit.isPresent() && eye.distanceToSqr(hit.get()) < nearest) {
                nearest = eye.distanceToSqr(hit.get());
                aim = mob.position();
            }
        }
        return aim;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        int age = age() + 1;
        entityData.set(AGE, age);
        if (level.getGameTime() > expires) {
            discard();
        } else if (impactAge() >= 0) {
            if (age - impactAge() >= PillarPlan.DEBRIS) discard();
        } else if (!(getOwner() instanceof ServerPlayer caster) || caster.level() != level || caster.isRemoved()) {
            discard();
        } else if (age == PillarPlan.GATHER) {
            sound(SoundEvents.GRINDSTONE_USE, 1.5f, .52f);
        } else if (age > PillarPlan.GATHER) {
            descend(level, caster, age);
        }
    }

    private void descend(ServerLevel level, ServerPlayer caster, int age) {
        double step = PillarPlan.drop(age) - PillarPlan.drop(age - 1);
        AABB sweep = getBoundingBox().expandTowards(0, -step, 0).inflate(1e-6);
        double block = firstBlock(level, sweep);
        if (block < 0) {
            discard();
            return;
        }
        // Limit the sweep before testing bodies. A roof reached on the same tick wins ties.
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, sweep,
                e -> e != caster && e.isAlive() && !e.isSpectator() && e.isPickable())) {
            if (mob instanceof ArmorStand || caster.isAlliedTo(mob)) continue;
            if (mob instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) continue;
            double distance = contact(mob.getBoundingBox());
            if (distance <= step && distance < block && struck.add(mob.getUUID()))
                mob.hurt(level.damageSources().thrown(this, caster), PillarPlan.DAMAGE);
        }
        setPos(getX(), getY() - Math.min(step, block), getZ());
        if (block <= step) {
            entityData.set(STOP, (float) getY());
            entityData.set(IMPACT, age);
            sound(SoundEvents.ANVIL_LAND, 1.4f, .52f);
            sound(SoundEvents.DEEPSLATE_BREAK, 2, .65f);
        } else if (age >= PillarPlan.LAST_FALL || getY() < level.getMinBuildHeight()) discard();
    }

    /** Include the same context-sensitive collision shapes as the moving Earth Lance and Fortress. */
    private double firstBlock(ServerLevel level, AABB bounds) {
        BlockPos min = BlockPos.containing(bounds.getMinPosition()).below();
        BlockPos max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max) || !level.getWorldBorder().isWithinBounds(min)
                || !level.getWorldBorder().isWithinBounds(max)) return -1;
        var context = CollisionContext.of(this);
        double nearest = Double.POSITIVE_INFINITY;
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos, context);
            for (var box : shape.toAabbs()) nearest = Math.min(nearest, contact(box.move(pos)));
        }
        return nearest;
    }

    private double contact(AABB box) {
        double y = getY() + PillarPlan.RADIUS;
        return PillarPlan.contact(box.minX - getX(), box.minY - y, box.minZ - getZ(),
                box.maxX - getX(), box.maxY - y, box.maxZ - getZ());
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
