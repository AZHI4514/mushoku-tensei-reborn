package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.ConfinementData;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep client prediction and authoritative movement on the same side of a one-way seal. */
@Mixin(Entity.class)
abstract class ConfinementMovementMixin {
    @ModifyReturnValue(method = "collide", at = @At("RETURN"))
    private Vec3 mushokuLimitExit(Vec3 movement) {
        return ConfinementData.limitMovement((Entity) (Object) this, movement);
    }
}
