package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

public final class EarthPlacement {
    private EarthPlacement() {}

    public static BlockState material(EarthRise rise, Column column, int y) {
        return rise.lance() ? Blocks.DIRT.defaultBlockState() : EarthFortress.material(column, y);
    }

    static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
    }

    /** Mirror NeoForge's multi-place transaction. Do not notify neighbors before approval. */
    static boolean place(ServerPlayer caster, EarthRise rise) {
        ServerLevel level = caster.serverLevel();
        if (level.captureBlockSnapshots || level.restoringBlockSnapshots || !level.capturedBlockSnapshots.isEmpty()) return false;
        List<BlockSnapshot> changes = new ArrayList<>();
        boolean accepted = false;
        try {
            level.captureBlockSnapshots = true;
            try {
                for (var c : rise.columns()) {
                    for (int y = c.bottom(); y < c.top(); y++) {
                        var pos = rise.position(c, y);
                        if (!level.setBlock(pos, material(rise, c, y), Block.UPDATE_ALL)) return false;
                    }
                }
            } finally {
                level.captureBlockSnapshots = false;
                changes.addAll(level.capturedBlockSnapshots);
                level.capturedBlockSnapshots.clear();
            }
            accepted = !EventHooks.onMultiBlockPlace(caster, changes, Direction.UP);
        } finally {
            if (!accepted) {
                level.restoringBlockSnapshots = true;
                try {
                    for (var snapshot : changes.reversed()) snapshot.restore(Block.UPDATE_CLIENTS);
                } finally {
                    level.restoringBlockSnapshots = false;
                }
            }
        }
        if (!accepted) return false;
        for (var change : changes) {
            var pos = change.getPos();
            var state = level.getBlockState(pos);
            state.onPlace(level, pos, change.getState(), false);
            level.markAndNotifyBlock(pos, level.getChunkAt(pos), change.getState(), state, change.getFlags(), 512);
        }
        return true;
    }
}
