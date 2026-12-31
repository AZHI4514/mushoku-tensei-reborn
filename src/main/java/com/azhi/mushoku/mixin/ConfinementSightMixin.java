package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.BarrierRay;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sensing uses the same COLLIDER mode as physical contact. Mark just the sight query. */
@Mixin(LivingEntity.class)
abstract class ConfinementSightMixin {
    @ModifyExpressionValue(method = "hasLineOfSight", at = @At(value = "NEW",
            target = "net/minecraft/world/level/ClipContext"))
    private ClipContext mushokuSight(ClipContext ray) {
        return new ClipContext(ray.getFrom(), ray.getTo(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, BarrierRay.sight((LivingEntity) (Object) this));
    }
}
