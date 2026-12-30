package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class EarthPlacement {
    private EarthPlacement() {}

    public static BlockState material(EarthRise rise, Column column, int y) {
        return EarthFortress.material(column, y);
    }

    static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
    }

    static boolean place(ServerPlayer caster, EarthRise rise) {
        ServerLevel level = caster.serverLevel();
        return BlockPlacement.commit(caster, () -> {
            for (var c : rise.columns()) {
                for (int y = c.bottom(); y < c.top(); y++) {
                    var pos = rise.position(c, y);
                    // Only walls and domes can leave gaps. An empty transaction never charges the caster.
                    if (!rise.lance() && (!open(level.getBlockState(pos)) || level.getBlockEntity(pos) != null)) continue;
                    if (!level.setBlock(pos, material(rise, c, y), Block.UPDATE_ALL)) return false;
                }
            }
            return true;
        });
    }
}
