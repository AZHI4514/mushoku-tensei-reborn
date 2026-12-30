package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.FloodWater;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** CreateFluidSourceEvent covers infinite sources, not ordinary runoff entering an empty block. */
@Mixin(FlowingFluid.class)
abstract class FloodSpreadMixin {
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void mushoku$preventBackflow(LevelAccessor level, BlockPos to, BlockState replaced, Direction direction,
                                         FluidState incoming, CallbackInfo ci) {
        if (level instanceof ServerLevel server && incoming.getType() instanceof WaterFluid
                && FloodWater.blockReturn(server, to, direction)) ci.cancel();
    }
}
