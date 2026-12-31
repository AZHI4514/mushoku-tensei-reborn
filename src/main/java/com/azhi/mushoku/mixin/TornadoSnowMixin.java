package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.TornadoView;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Biome.class)
abstract class TornadoSnowMixin {
    // Only substitute the temperature test. Vanilla still checks light, support, blocks and layer limits.
    @ModifyExpressionValue(method = "shouldSnow", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;warmEnoughToRain(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean mushokuSnowAt(boolean warm, LevelReader reader, BlockPos pos) {
        if (!(reader instanceof Level level)) return warm;
        return switch (TornadoView.of(level).mode()) {
            case SNOW -> false;
            case RAIN, THUNDER, CLEAR -> true;
            default -> warm;
        };
    }
}
