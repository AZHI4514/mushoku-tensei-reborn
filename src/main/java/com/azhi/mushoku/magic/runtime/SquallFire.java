package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.storm.StormParams;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Only look for ordinary fire in loaded sections whose palettes contain it. */
final class SquallFire {
    private static final int RADIUS = (int) StormParams.SQUALL.radius();

    private SquallFire() {}

    static void extinguish(ServerLevel level, ServerPlayer caster, BlockPos centre, double base) {
        if (caster == null || !caster.mayBuild() || level.captureBlockSnapshots) return;
        int cx = centre.getX(), cz = centre.getZ();
        int ceiling = (int) Math.ceil(base) - 1;
        var chunks = level.getChunkSource();
        for (int x = (cx - RADIUS + 1) >> 4; x <= (cx + RADIUS - 1) >> 4; x++) {
            for (int z = (cz - RADIUS + 1) >> 4; z <= (cz + RADIUS - 1) >> 4; z++) {
                var chunk = chunks.getChunkNow(x, z);
                if (chunk == null) continue;
                for (int i = 0; i < chunk.getSectionsCount(); i++) {
                    int y = chunk.getSectionYFromSectionIndex(i) << 4;
                    if (y > ceiling) break;
                    var section = chunk.getSection(i);
                    if (!section.hasOnlyAir() && section.maybeHas(state -> state.is(Blocks.FIRE)))
                        scan(level, caster, chunk, cx, cz, y, Math.min(y + 15, ceiling));
                }
            }
        }
    }

    private static void scan(ServerLevel level, ServerPlayer caster, LevelChunk chunk,
                             int cx, int cz, int bottom, int top) {
        var section = chunk.getSection(chunk.getSectionIndex(bottom));
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int wx = chunk.getPos().getBlockX(x), wz = chunk.getPos().getBlockZ(z);
            int dx = wx - cx, dz = wz - cz;
            if (dx * dx + dz * dz >= RADIUS * RADIUS) continue;
            // Fire can cling to a wall, several blocks above the last solid block in its column.
            int low = Math.max(bottom, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1);
            int high = Math.min(top, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
            for (int y = high; y >= low; y--) {
                var state = section.getBlockState(x, y & 15, z);
                if (!state.is(Blocks.FIRE)) continue;
                var pos = new BlockPos(wx, y, wz);
                if (!level.getWorldBorder().isWithinBounds(pos) || !caster.mayInteract(level, pos)
                        || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, caster)).isCanceled()
                        || level.getBlockState(pos) != state
                        || level.getHeight(Heightmap.Types.MOTION_BLOCKING, wx, wz) > y) continue;
                level.removeBlock(pos, false);
            }
        }
    }
}
