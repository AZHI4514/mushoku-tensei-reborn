package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.core.fire.FlameSlice.Edge;
import com.azhi.mushoku.magic.core.fire.FlameSlice.Hit;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;

public final class FlameSliceEntity extends Projectile {
    private static final EntityDataAccessor<Float> YAW =
            SynchedEntityData.defineId(FlameSliceEntity.class, EntityDataSerializers.FLOAT);
    // Keep pitch at its default so distance, stop time and sparks retain their tracking IDs.
    private static final EntityDataAccessor<Float> PITCH =
            SynchedEntityData.defineId(FlameSliceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DISTANCE =
            SynchedEntityData.defineId(FlameSliceEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> STOPPED =
            SynchedEntityData.defineId(FlameSliceEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> SPARKS =
            SynchedEntityData.defineId(FlameSliceEntity.class, EntityDataSerializers.INT);
    private final Set<UUID> struck = new HashSet<>();

    public FlameSliceEntity(EntityType<? extends FlameSliceEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(YAW, 0f).define(PITCH, 0f).define(DISTANCE, 0f).define(STOPPED, -1L).define(SPARKS, 0);
    }

    public double distance() { return entityData.get(DISTANCE); }
    public long stopped() { return entityData.get(STOPPED); }
    public int sparks() { return entityData.get(SPARKS); }

    public Edge edge() { return FlameSlice.horizontal(entityData.get(YAW)); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var blade = new FlameSliceEntity(ModEntities.FLAME_SLICE.get(), level);
        blade.setOwner(caster);
        blade.setPos(caster.getEyePosition());
        blade.entityData.set(YAW, caster.getYRot());
        if (!level.addFreshEntity(blade)) return false;
        level.playSound(null, caster.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1, .78f);
        level.playSound(null, caster.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .65f, 1.5f);
        blade.advance(level, caster);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (stopped() >= 0) {
            entityData.set(SPARKS, 0);
            if (level.getGameTime() - stopped() >= FlameSlice.FADE_TICKS) discard();
            return;
        }
        if (getOwner() instanceof ServerPlayer owner && owner.isAlive() && !owner.isSpectator()
                && owner.level() == level) advance(level, owner);
        else discard();
    }

    private Hit contact(FlameSlice.Sweep sweep, AABB b) {
        return sweep.contact(b.minX - getX(), b.minY - getY(), b.minZ - getZ(),
                b.maxX - getX(), b.maxY - getY(), b.maxZ - getZ());
    }

    private static int spark(Hit hit) {
        return 1 << (int) Math.round((hit.u() + 1) * .5 * FlameSlice.SECTIONS);
    }

    // The two tips may cross a jamb. Check the target's lane back to the launch plane
    // so a wing cannot hit through a solid side wall, even several ticks past it.
    private boolean covered(ServerLevel level, Edge edge, LivingEntity target) {
        double x = target.getX() - getX(), z = target.getZ() - getZ();
        double side = x * edge.span().x() + z * edge.span().z();
        if (Math.abs(side) < FlameSlice.HALF_PASSAGE) return false;
        var f = edge.forward();
        double along = distance() + x * f.x() + z * f.z();
        var end = new Vec3(target.getX(), getY(), target.getZ());
        var start = end.add(-along * f.x(), 0, -along * f.z());
        return BlockGetter.traverseBlocks(start, end, level, (world, pos) ->
                !world.hasChunkAt(pos) || world.getBlockState(pos).isCollisionShapeFullBlock(world, pos)
                        ? Boolean.TRUE : null, world -> false);
    }

    private void advance(ServerLevel level, ServerPlayer owner) {
        var edge = edge();
        var sweep = edge.sweep(distance());
        var f = edge.forward();
        double step = FlameSlice.step(distance());
        var delta = new Vec3(f.x(), f.y(), f.z()).scale(step);
        // Cover the curved tips and the full movement, not the small tracking entity.
        var bounds = new AABB(position(), position().add(delta)).inflate(FlameSlice.HALF_SPAN + .3);
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max)) {
            discard();
            return;
        }
        var context = CollisionContext.of(this);
        Hit wall = Hit.MISS;
        for (var pos : BlockPos.betweenClosed(min, max)) {
            // Magic barriers keep their exact shape, even inside air or a partial block.
            var earth = EarthCollision.at(level, pos, Shapes.empty());
            var shape = ConfinementData.collision(level, pos, context, earth);
            if (pos.getY() == getBlockY() && edge.blocksPassage(pos.getX() + .5 - getX(), pos.getZ() + .5 - getZ())
                    && level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                shape = Shapes.block();
            }
            if (shape.isEmpty()) continue;
            for (var part : shape.toAabbs()) {
                Hit hit = contact(sweep, part.move(pos));
                if (hit.time() < wall.time()) wall = hit;
            }
        }

        int sparks = 0;
        var fire = new DamageSource(level.damageSources().inFire().typeHolder(), this, owner);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == owner || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || target.fireImmune() || target.hasEffect(MobEffects.FIRE_RESISTANCE) || owner.isAlliedTo(target)
                    || target instanceof Player p && (p.isCreative() || !owner.canHarmPlayer(p))) continue;
            Hit hit = contact(sweep, target.getBoundingBox());
            if (hit.time() < wall.time() && !covered(level, edge, target)
                    && struck.add(target.getUUID()) && target.hurt(fire, FlameSlice.DAMAGE))
                sparks |= spark(hit);
        }

        double fraction = Math.min(1, wall.time());
        setPos(position().add(delta.scale(fraction)));
        entityData.set(DISTANCE, (float) (distance() + fraction * step));
        if (wall != Hit.MISS || distance() >= FlameSlice.RANGE) {
            entityData.set(STOPPED, level.getGameTime());
            if (wall != Hit.MISS) sparks |= spark(wall);
            level.playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .5f, 1.65f);
        }
        entityData.set(SPARKS, sparks);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
