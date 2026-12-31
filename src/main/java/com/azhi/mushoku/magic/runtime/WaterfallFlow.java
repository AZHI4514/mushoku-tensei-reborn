package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Waterfall;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Read-only terrain traversal shared by server contact tests and client water meshes.
 * A cell receives the same 480-tick pulse as its upstream neighbour, delayed in transit.
 * There is never a fluid block to mistake for a pool, steal with a bucket or strand on disk.
 */
public final class WaterfallFlow {
    private static final int ACROSS = 3;
    private static final int DOWN = 1;
    // Bound work even on an open, endlessly terraced modded map.
    private static final int MAX_CELLS = 4096;
    public static final int REFRESH = 5;
    public static final int MAX_TRAVEL = Waterfall.DURATION - 1;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    public enum Bed { OPEN, GROUND, POOL, LAVA, BLOCKED }

    public record Cell(BlockPos pos, int delay, int run, Direction from, Bed bed) {
        public boolean wet(long age) { return Waterfall.supplying(age, delay); }
        public boolean falling() { return bed == Bed.OPEN; }
        // The last air cell over an existing liquid is part of the falling sheet.
        // It has no ground surface of its own on which to draw a horizontal quad.
        public boolean sheet() { return falling() || bed == Bed.POOL || bed == Bed.LAVA; }
        public boolean impact() { return bed == Bed.POOL || from == Direction.DOWN && bed == Bed.GROUND; }
        public double height() {
            if (falling() || from == Direction.DOWN) return 1;
            return run == 0 ? .86 : .68 - .075 * run;
        }
        public AABB box() {
            return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + height(), pos.getZ() + 1);
        }
    }

    private final Map<BlockPos, Cell> cells = new LinkedHashMap<>();
    private final ArrayDeque<Cell> queue = new ArrayDeque<>();
    private AABB bounds;
    private int latest;

    private WaterfallFlow() {}

    public Iterable<Cell> cells() { return cells.values(); }
    public Cell at(BlockPos pos) { return cells.get(pos); }
    public AABB bounds() { return bounds; }
    public int latest() { return latest; }

    static Bed space(Level level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.hasChunkAt(pos)) return Bed.BLOCKED;
        var state = level.getBlockState(pos);
        if (state.getFluidState().is(FluidTags.LAVA)) return Bed.LAVA;
        if (state.getFluidState().is(FluidTags.WATER)) return Bed.POOL;
        if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) return Bed.GROUND;
        return Bed.OPEN;
    }

    public static WaterfallFlow trace(Level level, BlockPos outlet, long age) {
        var flow = new WaterfallFlow();
        if (space(level, outlet) != Bed.OPEN) return flow;
        flow.offer(level, outlet, 0, 0, null);
        long horizon = Math.min(MAX_TRAVEL, age + REFRESH);
        while (!flow.queue.isEmpty() && flow.cells.size() < MAX_CELLS) {
            var cell = flow.queue.removeFirst();
            if (flow.at(cell.pos) != cell) continue;
            if (cell.falling()) {
                if (cell.delay + DOWN <= horizon)
                    flow.offer(level, cell.pos.below(), cell.delay + DOWN, 0, Direction.DOWN);
            } else if (cell.bed == Bed.GROUND && cell.run < Waterfall.SPREAD && cell.delay + ACROSS <= horizon) {
                flow.spread(level, cell);
            }
        }
        flow.queue.clear();
        for (var cell : flow.cells.values()) flow.latest = Math.max(flow.latest, cell.delay);
        return flow;
    }

    private void spread(Level level, Cell cell) {
        // Prefer a downhill exit. A level shelf without one fans out around obstacles.
        int exits = 0, lower = 0;
        for (int i = 0; i < SIDES.length; i++) {
            var next = cell.pos.relative(SIDES[i]);
            if (space(level, next) != Bed.OPEN) continue;
            var bed = space(level, next.below());
            if (bed == Bed.BLOCKED) continue;
            exits |= 1 << i;
            if (bed != Bed.GROUND) lower |= 1 << i;
        }
        for (int i = 0; i < SIDES.length; i++) {
            if (((lower == 0 ? exits : lower) & (1 << i)) == 0) continue;
            offer(level, cell.pos.relative(SIDES[i]), cell.delay + ACROSS, cell.run + 1, SIDES[i]);
        }
    }

    private void offer(Level level, BlockPos pos, int delay, int run, Direction direction) {
        var previous = at(pos);
        if (previous != null && (previous.run < run || previous.run == run && previous.delay <= delay)) return;
        var cell = new Cell(pos, delay, run, direction, space(level, pos.below()));
        cells.put(pos, cell);
        queue.addLast(cell);
        bounds = bounds == null ? new AABB(pos) : bounds.minmax(new AABB(pos));
    }
}
