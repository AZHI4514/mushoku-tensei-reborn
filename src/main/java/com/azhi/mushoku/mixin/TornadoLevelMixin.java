package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.TornadoView;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome.Precipitation;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
abstract class TornadoLevelMixin implements TornadoView.Sky {
    @Unique private TornadoView mushokuSky = TornadoView.NONE;

    @Override public TornadoView mushokuTornado() { return mushokuSky; }
    @Override public void mushokuSetTornado(TornadoView view) { mushokuSky = view; }

    // Keep vanilla sky and heightmap checks for wetness and lightning targets.
    @ModifyExpressionValue(method = "isRainingAt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Precipitation mushokuRainAt(Precipitation natural) {
        return mushokuSky.precipitation(natural);
    }
}
