package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.IcicleBreak;
import com.azhi.mushoku.registry.ModEntities;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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
    private Vec3 focus;
    private Volley volley;

    public record Path(Vec3 bend, Vec3 end, boolean hit) {}
    public record Volley(long fired, boolean last, List<Path> paths) {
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
        burst.focus = burst.trace(level, caster, burst.position(), end).point();
        if (!level.addFreshEntity(burst)) return false;
        burst.fire(level, caster, false);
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
        long elapsed = level.getGameTime() - volley.fired();
        if (elapsed < IcicleBreak.INTERVAL) return;
        // Never catch up a skipped round, or consult the current camera after the first shot.
        if (!volley.last() && elapsed == IcicleBreak.INTERVAL) fire(level, caster, true);
        else discard();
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

    private void fire(ServerLevel level, ServerPlayer caster, boolean last) {
        var paths = new ArrayList<Path>(IcicleBreak.SHARDS);
        var targets = new LinkedHashSet<LivingEntity>();
        var origin = position();
        var axis = focus.subtract(origin).normalize();
        var right = axis.cross(Math.abs(axis.y) > .98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        var up = right.cross(axis);
        for (int i = 0; i < IcicleBreak.SHARDS; i++) {
            var fan = IcicleBreak.fan(i, origin.distanceTo(focus), last);
            Vec3 bend = origin.add(axis.scale(fan.forward())).add(right.scale(fan.right())).add(up.scale(fan.up()));
            // Sweep the opening fan too. No spawning side shots through the wall at the caster's hand.
            var first = trace(level, caster, origin, bend);
            var hit = first.hit() ? first : trace(level, caster, bend, focus);
            paths.add(new Path(first.point(), hit.point(), hit.hit()));
            if (hit.target() != null) targets.add(hit.target());
        }
        volley = new Volley(level.getGameTime(), last, List.copyOf(paths));
        entityData.set(VOLLEY, encode(volley));
        level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, .8f, last ? 1.3f : 1.6f);
        var damage = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(WATER), this, caster);
        for (var target : targets) {
            if (target instanceof ArmorStand || caster.isAlliedTo(target)) continue;
            if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) continue;
            target.hurt(damage, IcicleBreak.DAMAGE);
        }
        // Resolve all cover and deduplicate targets before changing any blocks.
        var point = volley.impact();
        if (point != null) {
            level.playSound(null, BlockPos.containing(point), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS,
                    last ? 1.7f : .85f, last ? .66f : 1.28f);
            if (last) FlameExplosion.detonate(caster, this, point, IcicleBreak.POWER);
        }
    }

    private CompoundTag encode(Volley wave) {
        var tag = new CompoundTag();
        tag.putLong("fired", wave.fired());
        tag.putBoolean("last", wave.last());
        var list = new ListTag();
        for (Path path : wave.paths()) {
            var a = path.bend();
            var b = path.end();
            list.add(newDoubleList(a.x, a.y, a.z, b.x, b.y, b.z, path.hit() ? 1 : 0));
        }
        tag.put("paths", list);
        return tag;
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!VOLLEY.equals(key) || !level().isClientSide()) return;
        var tag = entityData.get(VOLLEY);
        var list = tag.getList("paths", Tag.TAG_LIST);
        var paths = new ArrayList<Path>(list.size());
        for (int i = 0; i < list.size(); i++) {
            var v = list.getList(i);
            paths.add(new Path(new Vec3(v.getDouble(0), v.getDouble(1), v.getDouble(2)),
                    new Vec3(v.getDouble(3), v.getDouble(4), v.getDouble(5)), v.getDouble(6) != 0));
        }
        volley = new Volley(tag.getLong("fired"), tag.getBoolean("last"), List.copyOf(paths));
    }

    @Override public boolean isAttackable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
}
