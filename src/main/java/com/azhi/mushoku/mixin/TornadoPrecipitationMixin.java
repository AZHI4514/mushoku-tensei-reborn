package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.TornadoView;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome.Precipitation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
abstract class TornadoPrecipitationMixin {
    // The block's precipitation handler (cauldrons, farmland, etc.) must see the same sky as players.
    @ModifyExpressionValue(method = "tickPrecipitation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Precipitation mushokuPrecipitation(Precipitation natural) {
        return TornadoView.of((ServerLevel) (Object) this).precipitation(natural);
    }
}
