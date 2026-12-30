package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.GrownTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** BreakEvent only reports intent. Track actual replacements, including leaf decay,
 * piston moves and commands, so manually replaced wood cannot inherit provenance. */
@Mixin(LevelChunk.class)
abstract class TreeBlockMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void mushoku$changed(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> result) {
        var previous = result.getReturnValue();
        if (previous != null && !previous.is(state.getBlock()))
            GrownTrees.removed((LevelChunk) (Object) this, pos, previous);
    }
}
