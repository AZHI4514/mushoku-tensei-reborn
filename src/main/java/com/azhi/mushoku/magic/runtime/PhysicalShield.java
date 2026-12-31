package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Stop physical contact independently of visibility, on either side of a shield.
 * Projectile flight is already clipped by ConfinementShell, even for an outside shooter. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class PhysicalShield {
    private PhysicalShield() {}

    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if (ConfinementData.shieldBetween(event.getTarget(), event.getEntity().getBoundingBox().getCenter()))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void damage(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        var direct = source.getDirectEntity();
        if (direct == null || direct instanceof SpellProjectile) return;
        // Includes mobs, sweeping strikes and a projectile hitting a body straddling the shell.
        if ((source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || source.is(DamageTypes.STING)
                || source.is(DamageTypeTags.IS_PROJECTILE))
                && ConfinementData.shieldBetween(event.getEntity(), direct.getBoundingBox().getCenter()))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate event) {
        var blast = event.getExplosion();
        if (blast.getDirectSourceEntity() instanceof SpellProjectile) return;
        // Exclude the victim before vanilla applies its minimum damage and knockback.
        event.getAffectedEntities().removeIf(e -> e instanceof LivingEntity
                && ConfinementData.shieldBetween(e, blast.center()));
    }
}
