package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Lock one creature or one existing seal on key-down. A failed opening never turns into a new prison. */
record ConfinementCast(ConfinementView preview, UUID sealId, LivingEntity target, Vec3 contact) {
    // AABB.clip excludes the far endpoint. Allow for rounding even at the world border.
    private static final double RAY_LIMIT = Confinement.RANGE + 1e-7;

    static ConfinementCast begin(ServerPlayer player, int duration) {
        var level = player.serverLevel();
        var eye = player.getEyePosition();
        var dir = player.getLookAngle().normalize();
        var end = eye.add(dir.scale(RAY_LIMIT));
        var inside = ConfinementData.inside(player, true);
        if (inside == null) inside = ConfinementData.inside(player, false);
        var seal = inside;
        LivingEntity target = null;
        Vec3 hit = eye;
        if (inside == null) {
            double best = RAY_LIMIT;
            for (var other : ConfinementData.get(level).all()) {
                var delta = eye.subtract(other.origin());
                double distance = Confinement.contact(delta.x, delta.y, delta.z, dir.x, dir.y, dir.z);
                if (distance > best) continue;
                best = distance;
                seal = other;
                hit = eye.add(dir.scale(distance));
            }
            for (var creature : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1),
                    e -> e != player && e.isAlive() && !e.isSpectator() && e.isPickable())) {
                var box = creature.getBoundingBox();
                var point = box.contains(eye) ? eye : box.clip(eye, end).orElse(null);
                if (point == null || eye.distanceTo(point) >= best) continue;
                best = eye.distanceTo(point);
                hit = point;
                seal = null;
                target = creature;
            }
            if (seal == null && target == null || !clear(player, hit)) return null;
        }
        var preview = new ConfinementView(level.dimension().location(), UUID.randomUUID(), player.getUUID(),
                seal != null ? seal.origin() : target.position(), level.getGameTime(),
                seal != null ? Stage.OPEN : Stage.DRAW, target == null ? -1 : target.getId(), duration);
        // Preserve the original hit point relative to a moving target.
        return new ConfinementCast(preview, seal == null ? null : seal.id(), target,
                target == null ? hit : hit.subtract(target.position()));
    }

    private static boolean clear(ServerPlayer player, Vec3 point) {
        var eye = player.getEyePosition();
        if (eye.distanceToSqr(point) > RAY_LIMIT * RAY_LIMIT) return false;
        // The analytic ray has already selected the nearest shell. Query terrain and rising earth only.
        return player.level().clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    static boolean permitted(ServerPlayer player, ConfinementCast cast) {
        var blocking = ConfinementData.inside(player, true);
        return blocking == null || cast != null && blocking.id().equals(cast.sealId);
    }

    boolean valid(ServerPlayer player) {
        if (target != null) return target.isAlive() && !target.isSpectator() && target.level() == player.level()
                && !target.isRemoved();
        return ConfinementData.get(player.serverLevel()).find(sealId) != null;
    }

    boolean finish(ServerPlayer player) {
        if (!valid(player) || !permitted(player, this)) return false;
        var level = player.serverLevel();
        ConfinementView result;
        if (sealId != null) {
            var existing = ConfinementData.get(level).find(sealId);
            if (!existing.contains(player.getBoundingBox().getCenter()) && !clear(player, contact)) return false;
            result = existing.stage(Stage.REMOVE);
        } else {
            if (!clear(player, target.position().add(contact)) || ConfinementData.inside(target, false) != null)
                return false;
            result = new ConfinementView(preview.dimension(), UUID.randomUUID(), player.getUUID(),
                    target.position(), level.getGameTime(), Stage.SEALED, -1, 0);
        }
        ConfinementData.publish(level, result);
        var p = result.origin();
        level.playSound(null, p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                1.4f, sealId == null ? .62f : 1.6f);
        level.playSound(null, p.x, p.y, p.z, sealId == null ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS, .65f, 1.35f);
        return true;
    }
}
