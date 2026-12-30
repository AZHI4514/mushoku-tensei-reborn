package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.IcicleBreak;
import com.azhi.mushoku.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A stationary, tracked origin. Keep the actual clipped paths even after the blast removes cover. */
public final class IcicleBreakEntity extends Projectile {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water"));
    private static final EntityDataAccessor<CompoundTag> VOLLEY =
            SynchedEntityData.defineId(IcicleBreakEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final double EPSILON = 1e-6;
    private final Set<UUID> struck = new HashSet<>();
    private Volley volley;

    /** End is the actual collision point, or null while this tip can still advance. */
    public record Path(Vec3 radial, Vec3 end, boolean hit) {
        public Vec3 point(Vec3 origin, Vec3 focus, double age) {
            double range = origin.distanceTo(focus);
            if (range < EPSILON) return focus;
            double t = Math.clamp(age * IcicleBreak.SPEED / range, 0, 1);
            return origin.lerp(focus, t).add(radial.scale(IcicleBreak.spread(range, t)));
        }
    }

    public record Volley(long fired, Vec3 focus, List<Path> paths, long finished) {
        public Vec3 impact() {
            for (var path : paths) if (path.hit()) return path.end();
            return null;
        }
    }

    public IcicleBreakEntity(EntityType<? extends IcicleBreakEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(VOLLEY, new CompoundTag());
    }

    public Volley volley() { return volley; }

    static boolean launch(ServerPlayer caster) {
        var level = caster.serverLevel();
        var burst = new IcicleBreakEntity(ModEntities.ICICLE_BREAK.get(), level);
        burst.setOwner(caster);
        burst.setPos(caster.getEyePosition());
        var end = burst.position().add(caster.getLookAngle().normalize().scale(IcicleBreak.RANGE));
        var origin = burst.position();
        var focus = burst.trace(level, caster, origin, end).point();
        var axis = caster.getLookAngle().normalize();
        var right = axis.cross(Math.abs(axis.y) > .98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        var up = right.cross(axis);
        var paths = new ArrayList<Path>(IcicleBreak.SHARDS);
        paths.add(new Path(Vec3.ZERO, null, false));
        for (int i = 1; i < IcicleBreak.SHARDS; i++) {
            double angle = (i - 1) * Math.PI / 3;
            paths.add(new Path(right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))), null, false));
        }
        burst.sync(new Volley(level.getGameTime(), focus, List.copyOf(paths), -1));
        if (!level.addFreshEntity(burst)) return false;
        level.playSound(null, burst.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, .8f, 1.3f);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (volley == null || !(getOwner() instanceof ServerPlayer caster)
                || caster.level() != level || caster.isRemoved() || !caster.isAlive()) {
            discard();
            return;
        }
        long now = level.getGameTime();
        if (volley.finished() >= 0) {
            if (now - volley.finished() >= IcicleBreak.SHATTER_TICKS) discard();
            return;
        }
        long age = now - volley.fired();
        if (age > 0) advance(level, caster, age);
    }

    private record Contact(Vec3 point, boolean hit, LivingEntity target) {}

    private Contact trace(ServerLevel level, ServerPlayer caster, Vec3 from, Vec3 to) {
        var bounds = new AABB(from, to).inflate(EPSILON);
        if (!level.hasChunksAt(BlockPos.containing(bounds.getMinPosition()), BlockPos.containing(bounds.getMaxPosition())))
            return new Contact(from, false, null);
        // Both clips exclude the far endpoint. Extend only the query, never the accepted range.
        double limit = from.distanceTo(to);
        Vec3 end = to.add(to.subtract(from).normalize().scale(EPSILON));
        var block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        var nearest = block.getType() != HitResult.Type.MISS && from.distanceTo(block.getLocation()) <= limit + 1e-9
                ? new Contact(block.getLocation(), true, null) : new Contact(to, false, null);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target == caster || !target.isAlive() || !target.isPickable() || target.isSpectator()) continue;
            var box = target.getBoundingBox();
            var point = box.contains(from) ? from : box.clip(from, end).orElse(null);
            if (point == null || from.distanceTo(point) > limit + 1e-9) continue;
            if (!nearest.hit() || from.distanceToSqr(point) < from.distanceToSqr(nearest.point()))
                nearest = new Contact(point, true, target);
        }
        return nearest;
    }

    private void advance(ServerLevel level, ServerPlayer caster, long age) {
        var origin = position();
        var focus = volley.focus();
        boolean atLimit = age * IcicleBreak.SPEED >= origin.distanceTo(focus);
        var paths = new ArrayList<Path>(volley.paths());
        var targets = new ArrayList<LivingEntity>();
        boolean changed = false;
        boolean finished = true;
        for (int i = 0; i < paths.size(); i++) {
            var path = paths.get(i);
            if (path.end() != null) continue;
            var from = path.point(origin, focus, age - 1);
            var to = path.point(origin, focus, age);
            var contact = trace(level, caster, from, to);
            if (!contact.hit() && !atLimit && contact.point().equals(to)) {
                finished = false;
                continue;
            }
            paths.set(i, new Path(path.radial(), contact.point(), contact.hit()));
            changed = true;
            var target = contact.target();
            if (target != null && struck.add(target.getUUID())) targets.add(target);
        }
        // Keep the same launch snapshot until a path actually stops. Late observers
        // receive the clipped paths, even if the blast has since removed the wall.
        if (changed) sync(new Volley(volley.fired(), focus, List.copyOf(paths), finished ? level.getGameTime() : -1));
        if (!targets.isEmpty()) {
            var damage = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(WATER), this, caster);
            for (var target : targets) {
                if (target instanceof ArmorStand || caster.isAlliedTo(target)) continue;
                if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) continue;
                target.hurt(damage, IcicleBreak.DAMAGE);
            }
        }
        if (!finished) return;
        var point = volley.impact();
        if (point != null) {
            level.playSound(null, BlockPos.containing(point), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.7f, .66f);
            FlameExplosion.detonate(caster, this, point, IcicleBreak.POWER);
        } else discard();
    }

    private void sync(Volley wave) {
        volley = wave;
        var tag = new CompoundTag();
        tag.putLong("fired", wave.fired());
        tag.putLong("finished", wave.finished());
        tag.put("focus", newDoubleList(wave.focus().x, wave.focus().y, wave.focus().z));
        var list = new ListTag();
        for (Path path : wave.paths()) {
            var a = path.radial();
            var b = path.end();
            list.add(b == null ? newDoubleList(a.x, a.y, a.z)
                    : newDoubleList(a.x, a.y, a.z, b.x, b.y, b.z, path.hit() ? 1 : 0));
        }
        tag.put("paths", list);
        entityData.set(VOLLEY, tag);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!VOLLEY.equals(key) || !level().isClientSide()) return;
        var tag = entityData.get(VOLLEY);
        var f = tag.getList("focus", Tag.TAG_DOUBLE);
        var focus = new Vec3(f.getDouble(0), f.getDouble(1), f.getDouble(2));
        var list = tag.getList("paths", Tag.TAG_LIST);
        var paths = new ArrayList<Path>(list.size());
        for (int i = 0; i < list.size(); i++) {
            var v = list.getList(i);
            var end = v.size() == 3 ? null : new Vec3(v.getDouble(3), v.getDouble(4), v.getDouble(5));
            paths.add(new Path(new Vec3(v.getDouble(0), v.getDouble(1), v.getDouble(2)),
                    end, end != null && v.getDouble(6) != 0));
        }
        volley = new Volley(tag.getLong("fired"), focus, List.copyOf(paths), tag.getLong("finished"));
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
