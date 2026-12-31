package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Healing;
import com.azhi.mushoku.magic.core.SpellMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The mode is locked on key-down. Aim and health are authoritative at release. */
final class HealingCast {
    private HealingCast() {}

    static boolean cast(ServerPlayer caster, SpellMode mode, boolean fullHeal) {
        if (mode == SpellMode.SELF) return heal(caster, caster, fullHeal);
        var level = caster.serverLevel();
        var eye = caster.getEyePosition();
        // Both block and box clips exclude the endpoint.
        var end = eye.add(caster.getLookAngle().normalize().scale(Healing.RANGE + 1e-7));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)));
        if (mode == SpellMode.TREE) {
            if (hit.getType() == HitResult.Type.BLOCK) return GrownTrees.restore(caster, hit);
            PlayerSpells.message(caster, "tree_aim");
            return false;
        }
        if (mode != SpellMode.OTHER) return false;
        Vec3 limit = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        double distance = eye.distanceToSqr(limit);
        LivingEntity target = null;
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, limit).inflate(.1),
                e -> e != caster && e.isAlive() && e.isPickable() && !e.isSpectator() && !(e instanceof ArmorStand))) {
            var box = entity.getBoundingBox();
            var contact = box.contains(eye) ? eye : box.clip(eye, limit).orElse(null);
            if (contact != null && eye.distanceToSqr(contact) < distance) {
                distance = eye.distanceToSqr(contact);
                target = entity;
            }
        }
        if (target != null) return heal(caster, target, fullHeal);
        PlayerSpells.message(caster, "heal_aim");
        return false;
    }

    private static boolean heal(ServerPlayer caster, LivingEntity target, boolean fullHeal) {
        float before = target.getHealth();
        float maximum = target.getMaxHealth();
        if (before >= maximum) {
            PlayerSpells.message(caster, "heal_full");
            return false;
        }
        // Keep native heal cancellation and modifiers for both ranks.
        target.heal(fullHeal ? Healing.toFull(before, maximum) : Healing.HEALTH);
        if (target.getHealth() <= before) return false;
        HealingBloom.send(caster.serverLevel(), target.getId(), target.getBoundingBox().getCenter(), fullHeal);
        return true;
    }
}
