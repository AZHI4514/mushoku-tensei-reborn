package com.azhi.mushoku.magic.runtime;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Forget a cell on actual removal, including silent replacements, never on a cancellable break request. */
public final class PillarIceBlock extends TransparentBlock {
    public PillarIceBlock(Properties properties) { super(properties); }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (level instanceof ServerLevel server && !next.is(this)) IcePillarData.get(server).release(pos);
    }
}
