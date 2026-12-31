package com.azhi.mushoku.client.mixin;

import com.azhi.mushoku.magic.runtime.TornadoView;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.biome.Biome.Precipitation;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class TornadoRendererMixin {
    @Shadow private ClientLevel level;

    @ModifyExpressionValue(method = "renderSnowAndRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;hasPrecipitation()Z"))
    private boolean mushokuWetBiome(boolean natural) {
        return natural || TornadoView.of(level).active();
    }

    @ModifyExpressionValue(method = {"renderSnowAndRain", "tickRain"}, require = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Precipitation mushokuSkyType(Precipitation natural) {
        return TornadoView.of(level).precipitation(natural);
    }
}
