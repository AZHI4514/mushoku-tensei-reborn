package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.SonicBlast;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The broken cells still consume penetration on every ray through their former positions. */
final class SonicBreach {
    private final LongOpenHashSet broken = new LongOpenHashSet();
    record Cell(BlockPos pos, BlockState state, double distance) {}

    Cell advance(SonicBlastEntity wave, ServerPlayer owner, Vec3 axis, AABB bounds, int feet) {
        var level = owner.serverLevel();
        if (!owner.mayBuild() || level.captureBlockSnapshots || level.restoringBlockSnapshots) return null;
        var cells = new ArrayList<Cell>();
        // Visit only centres in this tick's slice, then process near to far. No chunk loads.
        var min = BlockPos.containing(bounds.getMinPosition());
        var max = BlockPos.containing(bounds.getMaxPosition());
        for (var pos : BlockPos.betweenClosed(min, max)) {
            if (axis.y >= -1e-6 && pos.getY() < feet) continue;
            Vec3 center = Vec3.atCenterOf(pos);
            if (!wave.inside(axis, center) || level.isOutsideBuildHeight(pos)
                    || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            // Empty-hand harvest eligibility is independent of the caster's mode and held tool.
            // A waterlogged block can break, but the fluid itself must never spend a layer.
            if (state.isAir() || state.hasBlockEntity() || state.requiresCorrectToolForDrops()
                    || state.getDestroySpeed(level, pos) < 0 || state == state.getFluidState().createLegacyBlock()) continue;
            if (EarthCollision.at(level, pos, Shapes.empty()).isEmpty())
                cells.add(new Cell(pos.immutable(), state, center.distanceToSqr(wave.position())));
        }
        cells.sort(Comparator.comparingDouble(Cell::distance));
        Cell impact = null;
        for (var cell : cells) {
            BlockPos pos = cell.pos;
            Vec3 center = Vec3.atCenterOf(pos);
            if (level.getBlockState(pos) != cell.state || !wave.clearTo(center, pos)
                    || spent(wave.position(), center) || !owner.mayInteract(level, pos)
                    || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, cell.state, owner)).isCanceled()
                    || level.getBlockState(pos) != cell.state) continue;
            if (!level.removeBlock(pos, false)) continue;
            broken.add(pos.asLong());
            // Harvestable does not guarantee a drop (e.g. glass).
            Block.dropResources(cell.state, level, pos, null, owner, ItemStack.EMPTY);
            if (impact == null) impact = cell;
        }
        // A level event per block would play dozens of overlapping sounds and bypass the debris budget.
        return impact;
    }

    private boolean spent(Vec3 from, Vec3 to) {
        if (broken.size() < SonicBlast.LAYERS) return false;
        // One oblique ray can graze two adjacent bricks in a single wall layer.
        // Count distinct rows on its dominant axis, excluding the candidate's own row.
        Vec3 delta = to.subtract(from);
        var axis = Direction.getNearest(delta.x, delta.y, delta.z).getAxis();
        int destination = BlockPos.containing(to).get(axis);
        class Layers {
            int last = Integer.MIN_VALUE;
            int count;

            Boolean visit(BlockPos pos) {
                int row = pos.get(axis);
                if (row == destination || row == last || !broken.contains(pos.asLong())) return null;
                last = row;
                return ++count >= SonicBlast.LAYERS ? Boolean.TRUE : null;
            }
        }
        return BlockGetter.traverseBlocks(from, to, new Layers(), Layers::visit, layers -> false);
    }
}
