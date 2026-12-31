package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.IceLance;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A stationary, non-solid tracker. Only the server resolves the ascending tip. */
public final class IceLanceEntity extends SpellProjectile {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private static final EntityDataAccessor<Long> BORN =
            SynchedEntityData.defineId(IceLanceEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(IceLanceEntity.class, EntityDataSerializers.FLOAT);
    private static final double EPS = 1e-6;
    private boolean struck;
    private double swept;

    public IceLanceEntity(EntityType<? extends IceLanceEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BORN, 0L).define(HEIGHT, (float) IceLance.HEIGHT);
    }

    public double age(float partial) { return level().getGameTime() - entityData.get(BORN) + partial; }
    public double height() { return entityData.get(HEIGHT); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var lance = new IceLanceEntity(ModEntities.ICE_LANCE.get(), level);
        lance.attackFrom(caster);
        var base = lance.aim(level, caster);
        if (base != null) lance.setPos(base);
        if (base == null || !level.getWorldBorder().isWithinBounds(BlockPos.containing(base)) || !lance.measure(level)) {
            PlayerSpells.message(caster, "ice_lance_aim", IceLance.RANGE);
            return false;
        }
        lance.entityData.set(BORN, level.getGameTime());
        if (!level.addFreshEntity(lance)) return false;
        level.playSound(null, lance.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .9f, 1.4f);
        return true;
    }

    private BlockHitResult clip(Vec3 start, Vec3 end) {
        return level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    private static boolean body(LivingEntity e) {
        return e.isAlive() && e.isPickable() && !e.isSpectator() && !(e instanceof ArmorStand);
    }

    private Vec3 aim(ServerLevel level, ServerPlayer caster) {
        var eye = caster.getEyePosition();
        var direction = caster.getLookAngle().normalize();
        // Minecraft clips exclude the endpoint. Extend the ray, then enforce the actual range.
        var far = eye.add(direction.scale(IceLance.RANGE + EPS));
        Vec3 end = BlockGetter.traverseBlocks(eye, far, level, (world, cell) -> {
            if (world.hasChunkAt(cell) && !world.isOutsideBuildHeight(cell)) return null;
            return new AABB(cell).clip(eye, far).orElse(eye).subtract(direction.scale(EPS));
        }, world -> far);
        var block = clip(eye, end);
        double limit = IceLance.RANGE * IceLance.RANGE + 1e-8;
        Vec3 result = null;
        if (block.getType() == HitResult.Type.BLOCK && eye.distanceToSqr(block.getLocation()) <= limit) {
            limit = eye.distanceToSqr(block.getLocation());
            if (!block.isInside() && block.getDirection() == Direction.UP) result = block.getLocation();
        }
        LivingEntity closest = null;
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(.5))) {
            if (mob == caster || !body(mob) || mob.isPassengerOfSameVehicle(caster)) continue;
            var box = mob.getBoundingBox();
            var hit = box.contains(eye) ? eye : box.clip(eye, end).orElse(null);
            if (hit == null || eye.distanceToSqr(hit) >= limit) continue;
            limit = eye.distanceToSqr(hit);
            closest = mob;
        }
        if (closest == null) return result;
        var feet = closest.position();
        if (!level.hasChunkAt(closest.blockPosition())) return null;
        var ground = clip(feet.add(0, .01, 0), feet.add(0, -IceLance.HEIGHT - EPS, 0));
        return ground.getType() == HitResult.Type.BLOCK && !ground.isInside() && ground.getDirection() == Direction.UP
                ? ground.getLocation() : null;
    }

    /** Recheck at the actual impact column. A new ceiling can shorten a rising lance, never restart it. */
    private boolean measure(ServerLevel level) {
        // VoxelShape.clip ignores zero-length probes. Straddle the exact surface, including slabs.
        var start = position().add(0, .01, 0);
        var floor = clip(start, position().add(0, -.01, 0));
        if (floor.getType() != HitResult.Type.BLOCK || floor.getDirection() != Direction.UP || floor.isInside()
                || Math.abs(floor.getLocation().y - getY()) > EPS)
            return false;
        double room = Math.min(IceLance.HEIGHT, level.getMaxBuildHeight() - getY());
        if (room <= EPS) return false;
        var roof = clip(start, position().add(0, room + EPS, 0));
        if (roof.getType() == HitResult.Type.BLOCK) room = Math.min(room, roof.getLocation().y - getY());
        if (room <= EPS) return false;
        if (swept > 0) room = Math.min(room, height());
        entityData.set(HEIGHT, (float) room);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        int age = (int) age(0);
        if (age >= IceLance.END || !(getOwner() instanceof ServerPlayer owner)
                || owner.level() != level || !owner.isAlive() || owner.isSpectator()) {
            discard();
            return;
        }
        if (age == IceLance.BREAK)
            level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, .9f, 1.25f);
        if (age > IceLance.FROST_TICKS + IceLance.RISE_TICKS) return;
        if (!measure(level)) {
            discard();
            return;
        }
        if (age <= IceLance.FROST_TICKS) return;
        if (swept == 0)
            level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, .9f, 1.6f);
        double tip = IceLance.tip(age, height());
        if (!struck && tip > swept) strike(level, owner, tip);
        swept = tip;
    }

    private void strike(ServerLevel level, ServerPlayer owner, double tip) {
        var segment = new AABB(position().add(0, swept, 0), position().add(0, tip, 0)).inflate(EPS);
        LivingEntity chosen = null;
        double first = Double.POSITIVE_INFINITY;
        double nearest = Double.POSITIVE_INFINITY;
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, segment)) {
            if (mob == owner || !body(mob) || owner.isAlliedTo(mob)
                    || mob instanceof Player p && (p.isCreative() || !owner.canHarmPlayer(p))) continue;
            var b = mob.getBoundingBox().move(position().reverse());
            double hit = IceLance.contact(swept, tip, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (!Double.isFinite(hit)) continue;
            double distance = b.getCenter().horizontalDistanceSqr();
            if (chosen == null || hit < first || hit == first && (distance < nearest
                    || distance == nearest && mob.getId() < chosen.getId())) {
                first = hit;
                nearest = distance;
                chosen = mob;
            }
        }
        if (chosen == null) return;
        struck = true;
        var water = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER);
        chosen.hurt(new DamageSource(water, this, owner), IceLance.DAMAGE);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
