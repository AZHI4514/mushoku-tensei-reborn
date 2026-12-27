package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Mode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

public final class EarthFortress {
    private EarthFortress() {}

    public static BlockState material(Column column, int y) {
        return switch (column.stratum(y)) {
            case PACKED -> Blocks.PACKED_MUD.defaultBlockState();
            case SOIL -> Blocks.COARSE_DIRT.defaultBlockState();
            case ROCK -> Blocks.DRIPSTONE_BLOCK.defaultBlockState();
        };
    }

    static EarthRise begin(ServerPlayer caster, Mode mode, int duration) {
        var level = caster.serverLevel();
        var facing = caster.getDirection();
        var origin = caster.blockPosition().relative(facing, mode == Mode.WALL ? FortressPlan.WALL_DISTANCE : 0);
        var fitted = new ArrayList<Column>();
        for (var c : FortressPlan.columns(mode)) {
            var foot = origin.relative(facing, c.z()).relative(facing.getClockWise(), c.x());
            if (!level.hasChunkAt(foot)) return null;
            if (c.roof()) {
                fitted.add(c);
                continue;
            }
            int bottom = 0;
            if (level.getBlockState(foot).is(BlockTags.DIRT) && c.top() > 1) bottom++;
            while (bottom > -2 && open(level.getBlockState(foot.above(bottom - 1)))) bottom--;
            fitted.add(c.atGround(bottom));
        }
        var rise = new EarthRise(level.dimension().location(), UUID.randomUUID(), origin, facing, mode,
                fitted, level.getGameTime(), duration, ChantPackets.Phase.CHANTING);
        // Starting the chant deliberately does not use the completion check. The
        // rising wall is a temporary solid surface and may form through uneven
        // ground or an entity already occupying its footprint. Completion still
        // rechecks the final block placement below.
        return rise;
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
    }

    /** Recheck at completion. A player may have moved into the wall, or built over it during the chant. */
    private static boolean clear(ServerPlayer caster, EarthRise rise) {
        var level = caster.serverLevel();
        if (!caster.mayBuild() || !level.dimension().location().equals(rise.dimension())) return false;
        var nearby = level.getEntities(caster, new AABB(rise.origin()).inflate(FortressPlan.RADIUS + 1, 8, FortressPlan.RADIUS + 1),
                e -> !e.isSpectator() && (e instanceof LivingEntity || e.blocksBuilding));
        for (var c : rise.columns()) {
            var base = rise.position(c, c.bottom());
            if (!level.hasChunkAt(base)) return false;
            if (!c.roof()) {
                var support = level.getBlockState(base.below());
                if (!support.isFaceSturdy(level, base.below(), Direction.UP)) return false;
            }
            var space = new AABB(base).expandTowards(0, c.top() - c.bottom() - 1, 0);
            if (caster.getBoundingBox().intersects(space)) return false;
            for (var e : nearby) if (e.getBoundingBox().intersects(space)) return false;
            for (int y = c.bottom(); y < c.top(); y++) {
                var pos = rise.position(c, y);
                if (level.isOutsideBuildHeight(pos) || !caster.mayInteract(level, pos)
                        || !open(level.getBlockState(pos)) || level.getBlockEntity(pos) != null) return false;
            }
        }
        return true;
    }

    static boolean activate(ServerPlayer caster, EarthRise rise) {
        if (clear(caster, rise) && place(caster, rise)) return true;
        PlayerSpells.message(caster, "earth_blocked");
        return false;
    }

    /** Mirror NeoForge's multi-place transaction. Do not notify neighbors before approval. */
    private static boolean place(ServerPlayer caster, EarthRise rise) {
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
                        if (!level.setBlock(pos, material(c, y), Block.UPDATE_ALL)) return false;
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
