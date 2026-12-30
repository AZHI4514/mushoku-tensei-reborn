package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Flood;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** Fixed launch footprint and the water descended from this cast. Runoff is never a leased source. */
final class FloodOrigin {
    private final BlockPos min, max;
    private final long until;
    private final LongOpenHashSet water;

    FloodOrigin(ServerPlayer player) {
        // Match vanilla's wetness test, including a player straddling a block edge or corner.
        water = new LongOpenHashSet();
        var box = player.getBoundingBox().deflate(.001);
        min = BlockPos.containing(box.minX, box.minY, box.minZ);
        max = BlockPos.containing(Math.nextDown(box.maxX), Math.nextDown(box.maxY), Math.nextDown(box.maxZ));
        // A natural stream can take over a runoff cell. Bound its ancestry even in that case.
        // Allow eight fluid ticks per layer after the last row drains, including a one-block rise.
        until = player.level().getGameTime() + Flood.RANGE + Flood.HOLD
                + (Flood.DEPTH + 1) * 8L * Fluids.WATER.getTickDelay(player.level());
    }

    BlockPos front(BlockPos feet, Vec3 forward) {
        // Flood.rows rounds the forward projection to the nearest row. Only axes with
        // at least half a block of projection can put an adjacent cell in row one.
        return new BlockPos(edge(feet.getX(), min.getX(), max.getX(), forward.x), feet.getY(),
                edge(feet.getZ(), min.getZ(), max.getZ(), forward.z));
    }

    private static int edge(int center, int low, int high, double direction) {
        return direction >= .5 ? high : direction <= -.5 ? low : center;
    }

    boolean protects(BlockPos pos) {
        // Stop water above the footprint as well, or it falls straight back down into it.
        return pos.getY() >= min.getY() && pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    boolean remember(BlockPos pos) {
        // Runoff down a cliff cannot climb back up to the caster.
        return pos.getY() >= min.getY() && water.add(pos.asLong());
    }

    boolean contains(long pos) { return water.contains(pos); }
    boolean forget(long pos) { return water.remove(pos); }

    boolean expired(long now) {
        return now >= until || water.isEmpty();
    }

    FloodOrigin(CompoundTag tag) {
        min = BlockPos.of(tag.getLong("Min"));
        max = BlockPos.of(tag.getLong("Max"));
        until = tag.getLong("Until");
        water = new LongOpenHashSet(tag.getLongArray("Water"));
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("Min", min.asLong());
        tag.putLong("Max", max.asLong());
        tag.putLong("Until", until);
        tag.putLongArray("Water", water.toLongArray());
        return tag;
    }
}
