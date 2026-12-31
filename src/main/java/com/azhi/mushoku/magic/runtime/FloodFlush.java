package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Flood;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A moving front. Only its own runoff returning to the fixed launch footprint is blocked. */
final class FloodFlush {
    private final ServerPlayer caster;
    private final ServerLevel level;
    private final FloodWater water;
    private final BlockPos start;
    private final FloodOrigin origin;
    private final BlockPos leadingEdge;
    private final float yaw;
    private final Vec3 forward;
    private final List<List<Flood.Column>> rows;
    private final Set<UUID> swept = new HashSet<>();
    private final long born;

    private FloodFlush(ServerPlayer caster) {
        this.caster = caster;
        level = caster.serverLevel();
        water = FloodWater.get(level);
        start = caster.blockPosition();
        yaw = caster.getYRot();
        double angle = Math.toRadians(yaw);
        forward = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
        origin = new FloodOrigin(caster);
        leadingEdge = origin.front(start, forward);
        rows = Flood.rows(forward.x, forward.z);
        born = level.getGameTime();
    }

    static boolean launch(ServerPlayer caster) {
        if (caster.serverLevel().dimensionType().ultraWarm()) {
            PlayerSpells.message(caster, "flood_evaporates");
            return false;
        }
        var wave = new FloodFlush(caster);
        if (!caster.mayBuild() || !wave.fill(0)) {
            PlayerSpells.message(caster, "flood_blocked");
            return false;
        }
        wave.water.waves.add(wave);
        wave.level.playSound(null, wave.leadingEdge, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.8f, .62f);
        return true;
    }

    boolean advance(long now) {
        long age = now - born;
        if (age >= rows.size() || caster.isRemoved() || caster.level() != level || !caster.mayBuild()) return true;
        if (age > 0) fill((int) age);
        return age == rows.size() - 1;
    }

    private record Strip(BlockPos bottom, BlockPos top, double lateral) {}

    private boolean fill(int row) {
        var columns = new ArrayList<Strip>();
        var writes = new ArrayList<BlockPos>();
        var renewals = new ArrayList<BlockPos>();
        for (var cell : rows.get(row)) {
            BlockPos base = ground(leadingEdge.offset(cell.x(), 0, cell.z()));
            if (base == null || origin.protects(base)) continue;
            BlockPos top = null;
            for (int y = 0; y < Flood.DEPTH; y++) {
                var pos = base.above(y);
                if (level.isOutsideBuildHeight(pos) || !caster.mayInteract(level, pos)) break;
                var state = level.getBlockState(pos);
                if (state.is(Blocks.WATER)) {
                    if (!state.getFluidState().isSource()) writes.add(pos);
                    else if (water.owns(pos)) renewals.add(pos);
                } else if (state.isAir() || state.is(BlockTags.FIRE) || state.is(Blocks.SHORT_GRASS)
                        || state.is(Blocks.FERN)) {
                    writes.add(pos);
                } else break;
                top = pos;
            }
            if (top != null) columns.add(new Strip(base, top, cell.lateral()));
        }
        if (columns.isEmpty()) return false;
        if (!writes.isEmpty()) {
            if (!BlockPlacement.commit(caster, () -> {
                for (var pos : writes) {
                    if (!level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL)) return false;
                }
                return true;
            })) return false;
        }
        renewals.addAll(writes);
        for (var pos : renewals) water.hold(pos, level.getGameTime(), origin);
        var tops = new ArrayList<BlockPos>();
        for (var column : columns) {
            sweep(column);
            tops.add(column.top);
        }
        var front = new FloodFront(level.dimension().location(), level.getGameTime(), yaw, tops);
        var center = Vec3.atCenterOf(tops.get(tops.size() / 2));
        PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 64, front);
        if (row % 5 == 4)
            level.playSound(null, BlockPos.containing(center), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 1.4f, .8f);
        return true;
    }

    /** Fit small changes of ground height without projecting a wall of water across a cliff or through stone. */
    private BlockPos ground(BlockPos foot) {
        if (!level.hasChunksAt(start, foot)) return null;
        BlockPos base = foot;
        for (int down = 0; down < Flood.DEPTH && level.getBlockState(base.below()).isAir(); down++)
            base = base.below();
        if (level.getBlockState(base.below()).isAir()) return null;
        var state = level.getBlockState(base);
        // Do not write lava. Water placed on its surface triggers the vanilla source/flow reaction.
        if (state.is(Blocks.LAVA) || state.isSolidRender(level, base)) base = base.above();
        var ray = new ClipContext(Vec3.atBottomCenterOf(start).add(0, 1.1, 0), Vec3.atCenterOf(base),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster));
        return level.clip(ray).getType() == HitResult.Type.MISS ? base : null;
    }

    private void sweep(Strip strip) {
        var box = new AABB(strip.bottom).minmax(new AABB(strip.top));
        for (var target : level.getEntities(caster, box, e -> e.isAlive() && !e.isSpectator() && e.isPushable())) {
            if (!swept.add(target.getUUID())) continue;
            double side = strip.lateral * .065;
            target.push(forward.x * 1.05 - forward.z * side, .22, forward.z * 1.05 + forward.x * side);
            target.hurtMarked = true;
        }
    }
}
