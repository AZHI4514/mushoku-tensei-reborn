package com.azhi.mushoku.mixin;

import com.azhi.mushoku.magic.runtime.GrownTrees;
import com.azhi.mushoku.magic.runtime.IceFortressData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Record actual losses from any cause. Same-block changes (e.g. leaf distance)
 * keep their provenance and do not start a repair window. */
@Mixin(LevelChunk.class)
abstract class TreeBlockMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void mushoku$changed(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> result) {
        var previous = result.getReturnValue();
        if (previous == null || previous.is(state.getBlock())) return;
        var chunk = (LevelChunk) (Object) this;
        if (previous.is(Blocks.ICE) && chunk.getLevel() instanceof ServerLevel level)
            IceFortressData.removed(level, pos);
        GrownTrees.removed(chunk, pos, previous);
    }
}
