package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.StormRain;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Mob.class)
abstract class StormMobMixin {
    // Only intercept the automatic copy. Leave explicit strafing and rider inputs alone.
    @ModifyArg(method = "setSpeed(F)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;setZza(F)V"), index = 0)
    private float mushokuRainForwardInput(float speed) {
        return StormRain.walkingInput((Mob) (Object) this, speed);
    }
}
