package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Mode;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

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
            while (bottom > -2 && EarthPlacement.open(level.getBlockState(foot.above(bottom - 1)))) bottom--;
            fitted.add(c.atGround(bottom));
        }
        var rise = new EarthRise(level.dimension().location(), UUID.randomUUID(), origin, facing,
                mode == Mode.WALL ? EarthRise.Form.WALL : EarthRise.Form.FORTRESS, 0, fitted,
                level.getGameTime(), duration, ChantPackets.Phase.CHANTING);
        // Starting the chant deliberately does not use the completion check. The
        // rising wall is a temporary solid surface and may form through uneven
        // ground or an entity already occupying its footprint. Completion still
        // rechecks the final block placement below.
        return rise;
    }

    /** Recheck at completion. A player may have moved into the wall, or built over it during the chant. */
    private static boolean clear(ServerPlayer caster, EarthRise rise) {
        var level = caster.serverLevel();
        if (!caster.mayBuild() || !level.dimension().location().equals(rise.dimension())) return false;
        var nearby = level.getEntities(caster, new AABB(rise.origin()).inflate(FortressPlan.RADIUS + 1, 8, FortressPlan.RADIUS + 1),
                e -> !e.isSpectator() && (e instanceof LivingEntity || e.blocksBuilding));
        boolean hasSupport = false;
        for (var c : rise.columns()) {
            var base = rise.position(c, c.bottom());
            if (!level.hasChunkAt(base)) return false;
            // A wall or fortress can bridge gaps in uneven ground. Only an
            // entirely air underside is unsupported. Partial blocks and fluids
            // still count as a non-air landing surface per the spell rule.
            hasSupport |= !level.getBlockState(base.below()).isAir();
            var space = new AABB(base).expandTowards(0, c.top() - c.bottom() - 1, 0);
            if (caster.getBoundingBox().intersects(space)) return false;
            for (var e : nearby) if (e.getBoundingBox().intersects(space)) return false;
            for (int y = c.bottom(); y < c.top(); y++) {
                var pos = rise.position(c, y);
                if (level.isOutsideBuildHeight(pos) || !caster.mayInteract(level, pos)
                        || !EarthPlacement.open(level.getBlockState(pos)) || level.getBlockEntity(pos) != null) return false;
            }
        }
        return hasSupport;
    }

    static boolean activate(ServerPlayer caster, EarthRise rise) {
        if (clear(caster, rise) && EarthPlacement.place(caster, rise)) return true;
        PlayerSpells.message(caster, "earth_blocked");
        return false;
    }
}
