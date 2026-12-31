package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.IceFortress;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Places a real, ordinary ice wall and records only the blocks this cast owns. */
final class IceFortressCast {
    private IceFortressCast() {}

    static boolean activate(ServerPlayer caster) {
        var level = caster.serverLevel();
        var target = aim(caster);
        if (target == null) {
            PlayerSpells.message(caster, "ice_fortress_aim");
            return false;
        }
        if (!caster.mayBuild()) return blocked(caster);
        Direction side = caster.getDirection().getCounterClockWise();
        var positions = new ArrayList<BlockPos>();
        var tops = new ArrayList<BlockPos>();
        for (int x = -(IceFortress.WIDTH / 2); x <= IceFortress.WIDTH / 2; x++) {
            var column = IceFortress.column(caster.getYRot(), x);
            BlockPos last = null;
            for (int y = 0; y < IceFortress.HEIGHT; y++) {
                var pos = target.offset(column.x(), y, column.z());
                if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos) || !caster.mayInteract(level, pos)) continue;
                BlockState state = level.getBlockState(pos);
                // Preserve buildings, natural ice and any block added while the wall is forming.
                if (!state.isAir() || level.getBlockEntity(pos) != null || occupied(level, caster, pos)) continue;
                positions.add(pos.immutable());
                last = pos;
            }
            if (last != null) tops.add(last);
        }
        if (positions.isEmpty()) return blocked(caster);
        if (!BlockPlacement.commit(caster, () -> {
            for (var pos : positions) {
                if (!level.getBlockState(pos).isAir()
                        || !level.setBlock(pos, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL))
                    return false;
            }
            return true;
        })) return blocked(caster);
        long until = level.getGameTime() + IceFortress.DURATION;
        IceFortressData.get(level).add(UUID.randomUUID(), until, positions);
        IceFortressBloom.send(level, target, side, tops);
        level.playSound(null, target, SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.25f, .72f);
        return true;
    }

    private static boolean occupied(ServerLevel level, ServerPlayer caster, BlockPos pos) {
        AABB cell = new AABB(pos);
        return caster.getBoundingBox().intersects(cell)
                || !level.getEntities(caster, cell, entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }

    private static boolean blocked(ServerPlayer caster) {
        PlayerSpells.message(caster, "ice_fortress_blocked");
        return false;
    }

    static BlockPos aim(ServerPlayer caster) {
        var level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        Vec3 end = eye.add(caster.getLookAngle().normalize().scale(IceFortress.RANGE + 1e-7));
        // The far end can be below the world even when the first face is at our feet.
        // hasChunksAt expects ordered bounds, including when facing north or west.
        var from = BlockPos.containing(eye);
        var to = BlockPos.containing(end);
        if (!level.hasChunksAt(Math.min(from.getX(), to.getX()), Math.min(from.getZ(), to.getZ()),
                Math.max(from.getX(), to.getX()), Math.max(from.getZ(), to.getZ()))) return null;
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
        if (hit.getType() != HitResult.Type.BLOCK || eye.distanceToSqr(hit.getLocation()) > IceFortress.RANGE * IceFortress.RANGE + 1e-8)
            return null;
        return hit.getBlockPos().relative(hit.getDirection());
    }
}
