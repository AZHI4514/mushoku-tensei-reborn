package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Confinement;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.ConfinementView.Stage;
import java.util.Comparator;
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
    private static final double EPSILON = 1e-7;

    private record Aim(ConfinementView seal, Vec3 contact) {}

    /** Share the same walls, caps and block occlusion for recasting and ranged attacks. */
    private static Aim aim(ServerPlayer player, double range, boolean ignoreContainingShield) {
        var level = player.serverLevel();
        var eye = player.getEyePosition();
        var dir = player.getLookAngle().normalize();
        var end = eye.add(dir.scale(range));
        // Include a surface exactly at the range limit, but never extend an empty ray.
        var hit = trace(level, eye, end.add(dir.scale(EPSILON)));
        var contact = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        double best = hit.getType() == HitResult.Type.MISS ? range : Math.min(range, eye.distanceTo(contact));
        ConfinementView seal = null;
        for (var other : ConfinementData.get(level).all()) {
            if (ignoreContainingShield && other.physical() && other.contains(player.getBoundingBox().getCenter()))
                continue;
            var delta = eye.subtract(other.origin());
            double distance = Confinement.contact(delta.x, delta.y, delta.z, dir.x, dir.y, dir.z, best);
            if (distance == Confinement.MISS) continue;
            best = distance;
            seal = other;
        }
        return new Aim(seal, seal == null ? contact : eye.add(dir.scale(best)));
    }

    static UUID attackTarget(ServerPlayer player, Spell spell) {
        double range = Math.max(Confinement.attackRange(spell), Confinement.shieldAttackRange(spell));
        if (range <= 0 || ConfinementData.inside(player) != null
                || ConfinementData.get(player.serverLevel()).all().isEmpty()) return null;
        if (Spell.ABSOLUTE_ZERO.equals(spell.effect())) {
            // Lock one origin on key-down. Neither the view ray nor a nearer wall changes this sphere.
            var centre = player.getBoundingBox().getCenter();
            return ConfinementData.get(player.serverLevel()).all().stream()
                    .filter(seal -> centre.distanceToSqr(seal.origin()) <= range * range + 1e-8)
                    .min(Comparator.comparingDouble(seal -> centre.distanceToSqr(seal.origin())))
                    .map(ConfinementView::id).orElse(null);
        }
        var target = aim(player, range, false).seal();
        return target != null && canBreak(target, spell) ? target.id() : null;
    }

    private static boolean canBreak(ConfinementView seal, Spell spell) {
        return seal.physical() ? Confinement.breaksShield(spell) : Confinement.breakingAttack(spell);
    }

    static ConfinementCast begin(ServerPlayer player, int duration, String effect) {
        var level = player.serverLevel();
        boolean physical = Spell.PHYSICAL_SHIELD.equals(effect);
        var seal = ConfinementData.inside(player);
        boolean throughShield = seal != null && seal.physical() && !physical;
        if (throughShield) seal = null;
        var contact = player.getEyePosition();
        if (seal == null) {
            var target = aim(player, Confinement.RANGE, throughShield);
            seal = target.seal();
            contact = target.contact();
            if (seal == null && !spaceAvailable(level, contact)) return null;
        }
        // Never convert a recast of one spell into a cheap opening of the other.
        if (seal != null && seal.physical() != physical) return null;
        var preview = new ConfinementView(level.dimension().location(), UUID.randomUUID(), player.getUUID(),
                seal == null ? contact : seal.origin(), level.getGameTime(),
                seal == null ? Stage.DRAW : Stage.OPEN,
                physical ? ConfinementView.PHYSICAL_SHIELD : ConfinementView.CONFINEMENT, duration);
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
                origin.x + r, origin.y + Confinement.CLEARANCE, origin.z + r).deflate(EPSILON);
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
        if (inside == null || inside.physical()) return true;
        if (Spell.CONFINEMENT.equals(spell.effect()))
            return Spell.CONFINEMENT.equals(spell.id()) && spell.rank() == Spell.Rank.KING
                    && (cast == null || inside.id().equals(cast.sealId));
        return Confinement.breakingAttack(spell);
    }

    static void breakSeal(ServerPlayer player, UUID target, Spell spell) {
        // Entering a seal mid-chant still breaks only the prison around the caster.
        var seal = ConfinementData.inside(player);
        if (seal == null && target != null) seal = ConfinementData.get(player.serverLevel()).find(target);
        if (seal != null && canBreak(seal, spell))
            ConfinementData.publish(player.serverLevel(), seal.stage(Stage.REMOVE));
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
                    contact, level.getGameTime(), Stage.SEALED, preview.variant(), 0);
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
