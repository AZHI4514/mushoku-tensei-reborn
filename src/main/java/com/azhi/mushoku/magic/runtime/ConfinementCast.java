package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Fix the point or the existing seal on key-down. A lost opening never becomes a new building. */
record ConfinementCast(ConfinementView preview, UUID sealId, Vec3 contact) {
    // Only the ground drawing needs clearance. HEIGHT still governs the invisible prison.
    private static final int CLEARANCE = 1;
    private static final double EPSILON = 1e-7;

    static ConfinementCast begin(ServerPlayer player, int duration) {
        var level = player.serverLevel();
        var eye = player.getEyePosition();
        var seal = ConfinementData.inside(player);
        Vec3 contact = eye;
        if (seal == null) {
            var dir = player.getLookAngle().normalize();
            var end = eye.add(dir.scale(Confinement.RANGE));
            // Include a surface exactly at the range limit, but never extend an empty ray.
            var hit = trace(level, eye, end.add(dir.scale(EPSILON)));
            contact = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
            double best = eye.distanceTo(contact);
            for (var other : ConfinementData.get(level).all()) {
                var delta = eye.subtract(other.origin());
                double distance = Confinement.contact(delta.x, delta.y, delta.z, dir.x, dir.y, dir.z);
                if (distance > best) continue;
                best = distance;
                contact = eye.add(dir.scale(distance));
                seal = other;
            }
            if (seal == null && !spaceAvailable(level, contact)) return null;
        }
        var preview = new ConfinementView(level.dimension().location(), UUID.randomUUID(), player.getUUID(),
                seal == null ? contact : seal.origin(), level.getGameTime(),
                seal == null ? Stage.DRAW : Stage.OPEN, -1, duration);
        return new ConfinementCast(preview, seal == null ? null : seal.id(), contact);
    }

    private static HitResult trace(ServerLevel level, Vec3 eye, Vec3 end) {
        return level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /** Test the disk's clearance against actual collision shapes, including partial blocks. Water and entities take no space. */
    private static boolean spaceAvailable(ServerLevel level, Vec3 origin) {
        int r = Confinement.RADIUS;
        var volume = new AABB(origin.x - r, origin.y, origin.z - r,
                origin.x + r, origin.y + CLEARANCE, origin.z + r).deflate(EPSILON);
        var border = level.getWorldBorder();
        if (volume.minY < level.getMinBuildHeight() || volume.maxY > level.getMaxBuildHeight()
                || !border.isWithinBounds(volume.minX, volume.minZ)
                || !border.isWithinBounds(volume.maxX, volume.maxZ)) return false;
        for (var shape : level.getBlockCollisions(null, volume)) {
            for (var part : shape.toAabbs()) {
                if (part.maxY <= volume.minY || part.minY >= volume.maxY) continue;
                double dx = Mth.clamp(origin.x, part.minX, part.maxX) - origin.x;
                double dz = Mth.clamp(origin.z, part.minZ, part.maxZ) - origin.z;
                if (dx * dx + dz * dz < r * r - EPSILON) return false;
            }
        }
        return true;
    }

    static boolean permitted(ServerPlayer player, Spell spell, ConfinementCast cast) {
        var inside = ConfinementData.inside(player);
        if (inside == null) return true;
        if (Spell.CONFINEMENT.equals(spell.effect()))
            return Spell.CONFINEMENT.equals(spell.id()) && spell.rank() == Spell.Rank.KING
                    && (cast == null || inside.id().equals(cast.sealId));
        return Confinement.breakingAttack(spell);
    }

    static void breakInside(ServerPlayer player) {
        var seal = ConfinementData.inside(player);
        if (seal != null) ConfinementData.publish(player.serverLevel(), seal.stage(Stage.REMOVE));
    }

    boolean valid(ServerPlayer player) {
        return sealId == null || ConfinementData.get(player.serverLevel()).find(sealId) != null;
    }

    private boolean reachable(ServerPlayer player) {
        var eye = player.getEyePosition();
        double distance = eye.distanceTo(contact);
        if (distance > Confinement.RANGE + EPSILON) return false;
        var hit = trace(player.serverLevel(), eye, contact);
        // The chosen floor itself may be hit at the endpoint.
        return hit.getType() == HitResult.Type.MISS || eye.distanceTo(hit.getLocation()) + EPSILON >= distance;
    }

    boolean finish(ServerPlayer player) {
        var level = player.serverLevel();
        ConfinementView result;
        if (sealId != null) {
            var seal = ConfinementData.get(level).find(sealId);
            if (seal == null) return false;
            if (!seal.contains(player.getBoundingBox().getCenter()) && !reachable(player)) return false;
            result = seal.stage(Stage.REMOVE);
        } else {
            if (!reachable(player) || !spaceAvailable(level, contact)) return false;
            // Two simultaneous casts may have picked the same empty site. Do not stack paid seals there.
            if (ConfinementData.get(level).at(contact) != null) return false;
            result = new ConfinementView(preview.dimension(), UUID.randomUUID(), player.getUUID(),
                    contact, level.getGameTime(), Stage.SEALED, -1, 0);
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
