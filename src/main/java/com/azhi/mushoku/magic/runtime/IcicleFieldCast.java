package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.IcicleField;
import com.azhi.mushoku.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Aim once. Later fronts use the locked centre, but inspect current blocks and permissions. */
final class IcicleFieldCast {
    private final ServerPlayer caster;
    private final ServerLevel level;
    private final BlockPos center;
    private final long born;
    private final Set<IcicleField.Column> early = new HashSet<>();
    private int next;

    private IcicleFieldCast(ServerPlayer caster, BlockPos center) {
        this.caster = caster;
        this.level = caster.serverLevel();
        this.center = center;
        born = level.getGameTime();
        // Snapshot the wet occupants once. A column moved to the first front is never
        // scheduled again, even if a rescuer digs it out before its normal arrival.
        var area = new AABB(center).inflate(IcicleField.RADIUS, 0, IcicleField.RADIUS)
                .expandTowards(0, IcicleField.HEIGHT - 1, 0);
        for (var wet : level.getEntities(caster, area, WaterFilm::wet)) {
            var box = wet.getBoundingBox().deflate(1e-6);
            for (int age = 1; age <= IcicleField.SPREAD; age++) {
                for (var column : IcicleField.front(age)) {
                    if (box.intersects(columnBox(column))) early.add(column);
                }
            }
        }
    }

    private AABB columnBox(IcicleField.Column column) {
        return new AABB(center.offset(column.x(), 0, column.z())).expandTowards(0, column.height() - 1, 0);
    }

    private List<IcicleField.Column> front(int age) {
        var normal = IcicleField.front(age);
        if (early.isEmpty()) return normal;
        if (age > 0) return normal.stream().filter(column -> !early.contains(column)).toList();
        var first = new ArrayList<>(normal);
        first.addAll(early);
        return first;
    }

    static boolean activate(ServerPlayer caster) {
        var center = aim(caster);
        if (center == null) {
            PlayerSpells.message(caster, "field_aim");
            return false;
        }
        if (!caster.mayBuild() || !caster.mayInteract(caster.serverLevel(), center)) return blocked(caster);
        var cast = new IcicleFieldCast(caster, center);
        // A point at the caster's feet can be excluded. Start at the first usable front.
        while (cast.next <= IcicleField.SPREAD) {
            int count = cast.grow(cast.next++);
            if (count < 0) return blocked(caster);
            if (count == 0) continue;
            FieldIceData.get(cast.level).casts.add(cast);
            cast.level.playSound(null, center, SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.3f, .62f);
            return true;
        }
        return blocked(caster);
    }

    private static boolean blocked(ServerPlayer caster) {
        PlayerSpells.message(caster, "field_blocked");
        return false;
    }

    static BlockPos aim(ServerPlayer caster) {
        var level = caster.serverLevel();
        var eye = caster.getEyePosition();
        var direction = caster.getLookAngle().normalize();
        var reach = eye.add(direction.scale(IcicleField.RANGE + 1e-6));
        // A steep downward ray can end below minY long after crossing reachable ground.
        // Clip just before the first unavailable cell instead of rejecting a loaded foreground.
        Vec3 end = BlockGetter.traverseBlocks(eye, reach, level, (world, pos) -> {
            if (world.hasChunkAt(pos) && !world.isOutsideBuildHeight(pos)) return null;
            var entry = new AABB(pos).clip(eye, reach).orElse(eye);
            return entry.subtract(direction.scale(1e-5));
        }, world -> reach);
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, BarrierRay.spell(caster)));
        double limit = IcicleField.RANGE * IcicleField.RANGE + 1e-8;
        BlockPos result = null;
        if (hit.getType() == HitResult.Type.BLOCK && eye.distanceToSqr(hit.getLocation()) <= limit) {
            limit = eye.distanceToSqr(hit.getLocation());
            var pos = hit.getBlockPos();
            var state = level.getBlockState(pos);
            if (state.is(Blocks.WATER) || state.is(ModBlocks.FIELD_ICE.get())) result = pos;
            else if (hit.getDirection() == Direction.UP) result = pos.above();
        }
        for (Entity target : level.getEntities(caster, new AABB(eye, end).inflate(1),
                e -> e.isAlive() && !e.isSpectator() && !e.isPassengerOfSameVehicle(caster))) {
            var box = target.getBoundingBox();
            var contact = box.contains(eye) ? eye : box.clip(eye, end).orElse(null);
            if (contact == null || eye.distanceToSqr(contact) >= limit) continue;
            limit = eye.distanceToSqr(contact);
            result = target.blockPosition();
        }
        return result;
    }

    boolean advance(long now) {
        if (!caster.isAlive() || caster.isRemoved() || caster.level() != level || !caster.mayBuild()
                || now - born >= IcicleField.DURATION) return true;
        while (next <= IcicleField.SPREAD && next <= now - born) {
            if (grow(next++) < 0) return true;
        }
        return next > IcicleField.SPREAD;
    }

    // The advancing front passes through its own ice, never through ordinary walls.
    private boolean visible(BlockPos base) {
        var ray = new ClipContext(Vec3.atCenterOf(center), Vec3.atCenterOf(base),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)) {
            @Override public VoxelShape getBlockShape(BlockState state, BlockGetter world, BlockPos pos) {
                return state.is(ModBlocks.FIELD_ICE.get()) ? Shapes.empty() : super.getBlockShape(state, world, pos);
            }
        };
        return level.clip(ray).getType() == HitResult.Type.MISS;
    }

    private record Cell(BlockPos pos, BlockState before, boolean source) {}

    private int grow(int age) {
        var ice = ModBlocks.FIELD_ICE.get();
        var data = FieldIceData.get(level);
        var writes = new ArrayList<Cell>();
        var renew = new ArrayList<BlockPos>();
        var tops = new ArrayList<BlockPos>();
        for (var column : front(age)) {
            var base = center.offset(column.x(), 0, column.z());
            if (!level.hasChunksAt(BlockPos.min(center, base), BlockPos.max(center, base)) || !visible(base)) continue;
            if (caster.getBoundingBox().intersects(columnBox(column))) continue;
            BlockPos top = null;
            for (int y = 0; y < column.height(); y++) {
                var pos = base.above(y);
                if (level.isOutsideBuildHeight(pos) || !caster.mayInteract(level, pos)) break;
                var state = level.getBlockState(pos);
                if (state.is(ice) && data.owns(pos)) renew.add(pos);
                else if (state.isAir() || state.is(Blocks.WATER)) {
                    boolean source = state.is(Blocks.WATER) && state.getFluidState().isSource()
                            && !FloodWater.get(level).owns(pos);
                    writes.add(new Cell(pos, state, source));
                } else break;
                top = pos;
            }
            if (top != null) tops.add(top);
        }
        if (!writes.isEmpty() && !BlockPlacement.commit(caster, () -> {
            for (var cell : writes) {
                if (level.getBlockState(cell.pos) != cell.before
                        || !level.setBlock(cell.pos, ice.defaultBlockState(), Block.UPDATE_ALL)) return false;
            }
            return true;
        })) return -1;
        long until = born + IcicleField.DURATION;
        for (var cell : writes) {
            if (level.getBlockState(cell.pos).is(ice)) data.hold(cell.pos, cell.source, until);
        }
        for (var pos : renew) data.extend(pos, until);
        if (!writes.isEmpty()) data.freeze.encased(level, center);
        if (!tops.isEmpty()) {
            // Many soaked entities can put more than the codec's 64 tips on the first front.
            for (int i = 0; i < tops.size(); i += FieldBloom.MAX_TOPS)
                FieldBloom.send(level, center, tops.subList(i, Math.min(i + FieldBloom.MAX_TOPS, tops.size())));
            if (age % 4 == 0) level.playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 1f, .65f + .065f * age);
        }
        return tops.size();
    }
}
