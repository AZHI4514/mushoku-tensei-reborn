package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.earth.HedgehogPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import static com.azhi.mushoku.magic.core.earth.HedgehogPlan.AREA;

/** The server cuts a fan of needles to the local floor and ceiling once, at impact. */
public record HedgehogField(Vec3 origin, long born, List<Spike> spikes) {
    public record Spike(Vec3 foot, Vec3 axis, double radius, int delay) {
        public Vec3 tip(double age) {
            return foot.add(axis.scale(HedgehogPlan.extension(age, delay)));
        }

        boolean reaches(AABB target, int age) {
            if (age <= delay || age > delay + HedgehogPlan.RISE) return false;
            var box = target.inflate(radius * .6, 0, radius * .6);
            return box.contains(foot) || box.clip(foot, tip(age)).isPresent();
        }
    }

    static HedgehogField place(ServerLevel level, Vec3 contact, long seed) {
        var ground = ray(level, contact, contact.add(0, -4, 0));
        if (!floor(ground)) return new HedgehogField(contact, level.getGameTime(), List.of());
        Vec3 origin = ground.getLocation();
        var result = new ArrayList<Spike>();
        for (var t : HedgehogPlan.pattern(seed)) {
            placeOne(level, origin, t, result);
        }
        // Give exposed creatures their own vertical thorn in gaps between the fans.
        // It stays where it sprouted, so a moving creature can still dodge it.
        int extra = 0;
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds(origin))) {
            if (extra >= 32) break;
            double x = target.getX() - origin.x, z = target.getZ() - origin.z;
            double r = Math.hypot(x, z);
            if (r > AREA || target.isSpectator() || !target.isAlive()) continue;
            if (result.stream().anyMatch(s -> s.foot().distanceToSqr(target.position()) < .04 && s.axis().y >= 2.5)) continue;
            placeOne(level, origin, new HedgehogPlan.Thorn(x, z, 0, 3.6, 0, .3, HedgehogPlan.delay(r)), result);
            extra++;
        }
        return new HedgehogField(origin, level.getGameTime(), List.copyOf(result));
    }

    private static void placeOne(ServerLevel level, Vec3 origin, HedgehogPlan.Thorn t, List<Spike> result) {
        Vec3 at = origin.add(t.x(), 0, t.z());
        var base = ray(level, at.add(0, 1.25, 0), at.add(0, -1.25, 0));
        if (!floor(base)) return;
        Vec3 foot = base.getLocation();
        if (!exposed(level, origin, foot)) return;
        // Trim the actual rising axis as well as testing the route along the ground.
        var end = ray(level, foot.add(0, .02, 0), foot.add(t.dx(), t.height(), t.dz()));
        if (end == null) return;
        var axis = end.getLocation().subtract(foot);
        if (axis.y >= .45) result.add(new Spike(foot, axis, t.radius(), t.delay()));
    }

    private static AABB bounds(Vec3 origin) {
        return new AABB(origin, origin).inflate(AREA + .01, 6, AREA + .01);
    }

    private static boolean floor(BlockHitResult hit) {
        return hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP && !hit.isInside();
    }

    private static BlockHitResult ray(ServerLevel level, Vec3 from, Vec3 to) {
        var area = new AABB(from, to).inflate(.001);
        if (!level.hasChunksAt(BlockPos.containing(area.getMinPosition()), BlockPos.containing(area.getMaxPosition())))
            return null;
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
    }

    private static boolean clear(ServerLevel level, Vec3 a, Vec3 b) {
        var hit = ray(level, a, b);
        return hit != null && hit.getType() == HitResult.Type.MISS;
    }

    private static boolean exposed(ServerLevel level, Vec3 origin, Vec3 foot) {
        // Follow a one-block step, but never seed the far side of a wall on a level floor.
        double y = Math.max(origin.y, foot.y) + .08;
        var a = new Vec3(origin.x, y, origin.z);
        var b = new Vec3(foot.x, y, foot.z);
        return clear(level, origin.add(0, .025, 0), a) && clear(level, a, b)
                && clear(level, b, foot.add(0, .025, 0));
    }

    void pierce(ServerLevel level, ServerPlayer caster, EarthHedgehogEntity stone, Set<UUID> struck, int age) {
        if (spikes.isEmpty()) return;
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds(origin))) {
            if (target == caster || !target.isAlive() || target.isSpectator() || target instanceof ArmorStand
                    || caster.isAlliedTo(target) || struck.contains(target.getUUID())) continue;
            if (target instanceof Player other && (other.isCreative() || !caster.canHarmPlayer(other))) continue;
            double dx = target.getX() - origin.x, dz = target.getZ() - origin.z;
            if (dx * dx + dz * dz > AREA * AREA) continue;
            var box = target.getBoundingBox();
            for (var spike : spikes) {
                if (!spike.reaches(box, age)) continue;
                var foot = spike.foot();
                var hit = new Vec3(target.getX(), Math.max(foot.y, box.minY) + .08, target.getZ());
                if (!exposed(level, origin, foot) || !clear(level, foot.add(0, .025, 0), hit)) continue;
                struck.add(target.getUUID());
                target.hurt(level.damageSources().thrown(stone, caster), HedgehogPlan.DAMAGE);
                break;
            }
        }
    }

    // Relative fixed point keeps far-away coordinates precise. Both sides consume the same snapshot.
    private static final int SCALE = 4096;
    private static final int STRIDE = 8;

    CompoundTag encode() {
        var tag = new CompoundTag();
        tag.putLong("born", born);
        tag.putDouble("x", origin.x);
        tag.putDouble("y", origin.y);
        tag.putDouble("z", origin.z);
        int[] data = new int[STRIDE * spikes.size()];
        int i = 0;
        for (var spike : spikes) {
            var p = spike.foot.subtract(origin);
            data[i++] = fixed(p.x);
            data[i++] = fixed(p.y);
            data[i++] = fixed(p.z);
            data[i++] = fixed(spike.axis.x);
            data[i++] = fixed(spike.axis.y);
            data[i++] = fixed(spike.axis.z);
            data[i++] = fixed(spike.radius);
            data[i++] = spike.delay;
        }
        tag.putIntArray("spikes", data);
        return tag;
    }

    private static int fixed(double value) { return (int) Math.round(value * SCALE); }

    static HedgehogField decode(CompoundTag tag) {
        var origin = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        var data = tag.getIntArray("spikes");
        var spikes = new ArrayList<Spike>();
        for (int i = 0; i + STRIDE <= data.length; i += STRIDE) {
            var foot = origin.add(new Vec3(data[i], data[i+1], data[i+2]).scale(1.0 / SCALE));
            var axis = new Vec3(data[i+3], data[i+4], data[i+5]).scale(1.0 / SCALE);
            spikes.add(new Spike(foot, axis, (double) data[i+6] / SCALE, data[i+7]));
        }
        return new HedgehogField(origin, tag.getLong("born"), List.copyOf(spikes));
    }
}
