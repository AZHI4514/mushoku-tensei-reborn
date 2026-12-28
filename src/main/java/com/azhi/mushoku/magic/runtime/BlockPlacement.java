package com.azhi.mushoku.magic.runtime;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Mirror NeoForge's multi-place transaction. Do not notify neighbors before approval. */
final class BlockPlacement {
    private BlockPlacement() {}

    static boolean commit(ServerPlayer caster, BooleanSupplier write) {
        ServerLevel level = caster.serverLevel();
        if (level.captureBlockSnapshots || level.restoringBlockSnapshots || !level.capturedBlockSnapshots.isEmpty()) return false;
        List<BlockSnapshot> changes = new ArrayList<>();
        boolean accepted = false;
        try {
            level.captureBlockSnapshots = true;
            try {
                if (!write.getAsBoolean()) return false;
            } finally {
                level.captureBlockSnapshots = false;
                changes.addAll(level.capturedBlockSnapshots);
                level.capturedBlockSnapshots.clear();
            }
            if (changes.isEmpty()) return false;
            accepted = changes.size() == 1 ? !EventHooks.onBlockPlace(caster, changes.getFirst(), Direction.UP)
                    : !EventHooks.onMultiBlockPlace(caster, changes, Direction.UP);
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
