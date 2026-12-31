package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry;
import com.azhi.mushoku.magic.core.WaterCannon;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import com.azhi.mushoku.registry.ModEntities;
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
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Vector3f;

/** The tracked position is the locked palm. Only the advancing head can affect the world. */
public final class WaterCannonEntity extends SpellProjectile {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water_cannon"));
    private static final EntityDataAccessor<Vector3f> TIP =
            SynchedEntityData.defineId(WaterCannonEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> NORMAL =
            SynchedEntityData.defineId(WaterCannonEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> STOP =
            SynchedEntityData.defineId(WaterCannonEntity.class, EntityDataSerializers.LONG);
    private static final double EPS = 1e-7;
    private Vec3 forward;
    private Vec3 sight;
    private double front;

    public WaterCannonEntity(EntityType<? extends WaterCannonEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(TIP, new Vector3f());
        data.define(NORMAL, new Vector3f());
        data.define(STOP, -1L);
    }

    // Relative coordinates preserve sub-block precision even near the world border.
    public Vec3 tip() { return position().add(new Vec3(entityData.get(TIP))); }
    public Vec3 normal() { return new Vec3(entityData.get(NORMAL)); }
    public long stopped() { return entityData.get(STOP); }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var shot = new WaterCannonEntity(ModEntities.WATER_CANNON.get(), level);
        shot.attackFrom(caster);
        Vec3 eye = caster.getEyePosition();
        Vec3 palm = CastAnchor.hand(caster, 1, 1);
        shot.sight = caster.getLookAngle().normalize();
        Vec3 aim = shot.focus(level, caster, eye);
        var direction = CastGeometry.aim(CastAnchor.vector(shot.sight), CastAnchor.vector(aim.subtract(palm)),
                eye.distanceTo(aim));
        var cover = level.clip(WaterBallEntity.waterRay(eye, palm, shot));
        shot.setPos(cover.getLocation());
        shot.forward = new Vec3(direction.x(), direction.y(), direction.z());
        if (!level.addFreshEntity(shot)) return false;
        level.playSound(null, palm.x, palm.y, palm.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED,
                SoundSource.PLAYERS, .9f, 1.25f);
        if (cover.getType() == HitResult.Type.BLOCK) {
            Vec3 normal = Vec3.atLowerCornerOf(cover.getDirection().getNormal());
            if (!shot.open(level, caster, cover.getBlockPos(), shot.position(), normal))
                shot.stop(shot.position(), normal);
        }
        return true;
    }

    /** Converge on the visible face under the crosshair, not an imaginary point behind a high target.
     * Only the bearing is retained. The two-block sweep still has to reach the target in the live world. */
    private Vec3 focus(ServerLevel level, ServerPlayer caster, Vec3 eye) {
        Vec3 end = eye.add(sight.scale(WaterCannon.RANGE));
        if (!level.hasChunksAt(BlockPos.containing(eye), BlockPos.containing(end))) return end;
        Vec3 focus = level.clip(WaterBallEntity.waterRay(eye, end, this)).getLocation();
        var bounds = new AABB(eye, focus).inflate(EPS);
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, bounds, e -> eligible(e, caster)))
            focus = mob.getBoundingBox().clip(eye, focus).orElse(focus);
        return focus;
    }

    private static boolean eligible(LivingEntity mob, ServerPlayer caster) {
        return mob != caster && mob.isAlive() && !mob.isSpectator() && mob.isPickable();
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (stopped() >= 0) {
            if (level.getGameTime() - stopped() >= WaterCannon.SPLASH_TICKS) discard();
            return;
        }
        if (!(getOwner() instanceof ServerPlayer caster) || !caster.isAlive() || caster.isSpectator()
                || caster.level() != level) {
            discard();
            return;
        }
        advance(level, caster);
    }

    private void stop(Vec3 point, Vec3 normal) {
        entityData.set(TIP, point.subtract(position()).toVector3f());
        entityData.set(NORMAL, normal.toVector3f());
        entityData.set(STOP, level().getGameTime());
        if (normal.lengthSqr() > 0) level().playSound(null, point.x, point.y, point.z,
                SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1, .86f);
    }

    private record Hit(double t, Vec3 point, Vec3 normal, BlockPos pos, LivingEntity target) {}

    private Hit nearer(Hit best, ExodusFlame.Sweep sweep, Vec3 start, Vec3 delta, AABB box,
                       BlockPos pos, LivingEntity target) {
        double t = sweep.contact(box.minX - start.x, box.minY - start.y, box.minZ - start.z,
                box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
        if (!Double.isFinite(t) || best != null && t >= best.t - EPS) return best;
        Vec3 centre = start.add(delta.scale(t));
        Vec3 point = new Vec3(Math.clamp(centre.x, box.minX, box.maxX),
                Math.clamp(centre.y, box.minY, box.maxY), Math.clamp(centre.z, box.minZ, box.maxZ));
        Vec3 normal = centre.subtract(point).normalize();
        if (t == 0 && normal.dot(forward) > EPS) return best;
        return new Hit(t, point, normal.lengthSqr() < .5 ? forward.reverse() : normal,
                pos == null ? null : pos.immutable(), target);
    }

    private Hit trace(ServerLevel level, ServerPlayer caster, Vec3 start, Vec3 delta, AABB bounds) {
        var sweep = WaterCannon.sweep(delta.x, delta.y, delta.z);
        var context = CollisionContext.of(this);
        var min = BlockPos.containing(bounds.getMinPosition()).below();
        var max = BlockPos.containing(bounds.getMaxPosition());
        if (!level.hasChunksAt(min, max)) return new Hit(0, start, Vec3.ZERO, null, null);
        Hit best = null;
        for (var pos : BlockPos.betweenClosed(min, max)) {
            var state = level.getBlockState(pos);
            var shape = state.getCollisionShape(level, pos, context);
            if (WaterBallEntity.quenched(state) != null)
                shape = state.is(Blocks.LAVA) ? state.getFluidState().getShape(level, pos) : Shapes.block();
            for (var box : shape.toAabbs())
                best = nearer(best, sweep, start, delta, box.move(pos), pos, null);
        }
        // Query entities second so an equal-distance block, including a pane, wins.
        for (var mob : level.getEntitiesOfClass(LivingEntity.class, bounds, e -> eligible(e, caster)))
            best = nearer(best, sweep, start, delta, mob.getBoundingBox(), null, mob);
        return best;
    }

    private void advance(ServerLevel level, ServerPlayer caster) {
        Vec3 start = position().add(forward.scale(WaterCannon.centre(front)));
        front = Math.min(front + WaterCannon.SPEED, WaterCannon.RANGE);
        Vec3 end = position().add(forward.scale(WaterCannon.centre(front)));
        var bounds = new AABB(start, end).inflate(WaterCannon.RADIUS + EPS);
        // Re-query after every successful blast. A neighbour can change its collision shape.
        // Each continuation removes a solid cell. Never retry a veto or a surviving wall.
        while (true) {
            var hit = trace(level, caster, start, end.subtract(start), bounds);
            if (hit == null) break;
            if (hit.pos != null && open(level, caster, hit.pos, hit.point, hit.normal)) continue;
            stop(hit.point, hit.normal);
            if (hit.target != null) {
                strike(level, caster, hit.target);
                FlameExplosion.detonate(caster, this, hit.point, WaterCannon.POWER);
            }
            return;
        }
        if (front == WaterCannon.RANGE) stop(position().add(forward.scale(front)), Vec3.ZERO);
        else entityData.set(TIP, forward.scale(front).toVector3f());
    }

    private boolean open(ServerLevel level, ServerPlayer caster, BlockPos pos, Vec3 point, Vec3 normal) {
        var state = level.getBlockState(pos);
        var replacement = WaterBallEntity.quenched(state);
        if (replacement != null) {
            if (level.dimension() != Level.NETHER && caster.mayBuild() && caster.mayInteract(level, pos))
                level.setBlockAndUpdate(pos, replacement);
            return false;
        }
        if (state.isAir()) return false; // A raised earth spell or an invisible seal.
        // Offset into soft material to hit it from either grid direction. At hard cover
        // the blast originates on the exposed side so it cannot radiate through the wall.
        boolean hard = FlameExplosion.hardWall(state);
        FlameExplosion.detonate(caster, this, point.add(normal.scale(hard ? .001 : -.001)), WaterCannon.POWER);
        var after = level.getBlockState(pos);
        return !hard && (after.isAir() || after == after.getFluidState().createLegacyBlock());
    }

    private void strike(ServerLevel level, ServerPlayer caster, LivingEntity target) {
        if (target instanceof ArmorStand || caster.isAlliedTo(target)) return;
        if (target instanceof Player p && (p.isCreative() || !caster.canHarmPlayer(p))) return;
        var water = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WATER);
        if (target.hurt(new DamageSource(water, this, caster, position()), WaterCannon.DAMAGE))
            // Do not turn hand-to-eye parallax into extra lift on a level shot.
            drive(target, sight, WaterCannon.IMPULSE, WaterCannon.LIFT);
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
