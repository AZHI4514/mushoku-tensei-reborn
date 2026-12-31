package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.IcePillar;
import com.azhi.mushoku.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Persistent ownership and growth state for Ice Pillar's temporary blocks. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class IcePillarData extends SavedData {
    private static final Factory<IcePillarData> FACTORY = new Factory<>(IcePillarData::new,
            (tag, lookup) -> load(tag));

    private record Lease(UUID cast, long until) {}
    // Retain the actual caster for the three follow-up ticks (including non-list players).
    // Only its UUID goes to disk. Loading a save never recreates the first layer.
    private record Pending(UUID cast, UUID owner, BlockPos anchor, int nextLayer, long nextTick,
                           long until, ServerPlayer caster) {}
    private long nextExpiry = Long.MAX_VALUE;

    private final Map<BlockPos, Lease> cells = new HashMap<>();
    private final List<Pending> pending = new ArrayList<>();

    static IcePillarData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, Mushoku.MOD_ID + "_ice_pillars");
    }

    static IcePillarData load(CompoundTag tag) {
        var data = new IcePillarData();
        for (var entry : tag.getList("Cells", CompoundTag.TAG_COMPOUND)) {
            var cell = (CompoundTag) entry;
            if (!cell.hasUUID("Cast")) continue;
            long until = cell.getLong("Until");
            data.cells.put(BlockPos.of(cell.getLong("Pos")), new Lease(cell.getUUID("Cast"), until));
            data.nextExpiry = Math.min(data.nextExpiry, until);
        }
        for (var entry : tag.getList("Pending", CompoundTag.TAG_COMPOUND)) {
            var cast = (CompoundTag) entry;
            if (!cast.hasUUID("Cast") || !cast.hasUUID("Owner")) continue;
            data.pending.add(new Pending(cast.getUUID("Cast"), cast.getUUID("Owner"),
                    BlockPos.of(cast.getLong("Anchor")), cast.getInt("Layer"),
                    cast.getLong("Next"), cast.getLong("Until"), null));
        }
        data.setDirty(false);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        var cellsTag = new ListTag();
        for (var entry : cells.entrySet()) {
            var cell = new CompoundTag();
            cell.putLong("Pos", entry.getKey().asLong());
            cell.putUUID("Cast", entry.getValue().cast());
            cell.putLong("Until", entry.getValue().until());
            cellsTag.add(cell);
        }
        tag.put("Cells", cellsTag);
        var pendingTag = new ListTag();
        for (var cast : pending) {
            var entry = new CompoundTag();
            entry.putUUID("Cast", cast.cast());
            entry.putUUID("Owner", cast.owner());
            entry.putLong("Anchor", cast.anchor().asLong());
            entry.putInt("Layer", cast.nextLayer());
            entry.putLong("Next", cast.nextTick());
            entry.putLong("Until", cast.until());
            pendingTag.add(entry);
        }
        tag.put("Pending", pendingTag);
        return tag;
    }

    static boolean activate(ServerPlayer caster) {
        var level = caster.serverLevel();
        var anchor = aim(caster);
        if (anchor == null || !caster.mayBuild()) return blocked(caster);
        UUID cast = UUID.randomUUID();
        long now = level.getGameTime();
        long until = now + IcePillar.DURATION;
        var data = get(level);
        if (!data.placeLayer(caster, cast, anchor, 0, until)) return blocked(caster);
        data.pending.add(new Pending(cast, caster.getUUID(), anchor, 1, now + 1, until, caster));
        return true;
    }

    private static boolean blocked(ServerPlayer caster) {
        PlayerSpells.message(caster, "ice_pillar_blocked");
        return false;
    }

    /** Lock a ground surface. The aimed block is the southeast corner of the 2×2 footprint. */
    static BlockPos aim(ServerPlayer caster) {
        var level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        Vec3 direction = caster.getLookAngle().normalize();
        Vec3 reach = eye.add(direction.scale(IcePillar.RANGE + 1e-7));
        Vec3 end = BlockGetter.traverseBlocks(eye, reach, level, (world, pos) -> {
            if (world.hasChunkAt(pos) && !world.isOutsideBuildHeight(pos)) return null;
            return new AABB(pos).clip(eye, reach).orElse(eye).subtract(direction.scale(1e-5));
        }, world -> reach);
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, BarrierRay.spell(caster)));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != net.minecraft.core.Direction.UP) return null;
        var centre = hit.getBlockPos().above();
        return centre.offset(-IcePillar.WIDTH / 2, 0, -IcePillar.WIDTH / 2);
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        var data = get(level);
        long now = level.getGameTime();
        if (now >= data.nextExpiry) data.thaw(level, now);
        if (data.pending.isEmpty()) return;
        for (var cast : List.copyOf(data.pending)) {
            if (now < cast.nextTick()) continue;
            data.pending.remove(cast);
            data.setDirty();
            if (now >= cast.until()) continue;
            var owner = cast.caster() != null ? cast.caster() : level.getServer().getPlayerList().getPlayer(cast.owner());
            if (owner == null || owner.serverLevel() != level || owner.isRemoved() || !owner.isAlive() || !owner.mayBuild())
                continue;
            int layer = cast.nextLayer();
            if (data.placeLayer(owner, cast.cast(), cast.anchor(), layer, cast.until()) && layer + 1 < IcePillar.HEIGHT)
                data.pending.add(new Pending(cast.cast(), cast.owner(), cast.anchor(), layer + 1, now + 1, cast.until(), owner));
        }
    }

    private boolean placeLayer(ServerPlayer caster, UUID cast, BlockPos anchor, int layer, long until) {
        if (layer < 0 || layer >= IcePillar.HEIGHT) return false;
        var level = caster.serverLevel();
        var positions = new ArrayList<BlockPos>(IcePillar.WIDTH * IcePillar.WIDTH);
        for (int x = 0; x < IcePillar.WIDTH; x++) for (int z = 0; z < IcePillar.WIDTH; z++) {
            var pos = anchor.offset(x, layer, z);
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !caster.mayInteract(level, pos)
                    || !level.getBlockState(pos).isAir()) return false;
            positions.add(pos);
        }
        // Inspect only the incoming layer. A creature in a mined gap below it is not a rider.
        var base = anchor.above(layer);
        var area = new AABB(base.getX(), base.getY(), base.getZ(),
                base.getX() + IcePillar.WIDTH, base.getY() + 1, base.getZ() + IcePillar.WIDTH);
        var riders = level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e.isAlive() && !e.isSpectator() && !e.noPhysics);
        for (var rider : riders) {
            double dy = area.maxY - rider.getBoundingBox().minY;
            if (rider.isPassenger() || !headroom(level, rider, dy)) return false;
            for (var passenger : rider.getIndirectPassengers())
                if (!headroom(level, passenger, dy)) return false;
        }
        var ice = ModBlocks.PILLAR_ICE.get().defaultBlockState();
        if (!BlockPlacement.commit(caster, () -> {
            for (var pos : positions)
                if (!level.getBlockState(pos).isAir() || !level.setBlock(pos, ice, Block.UPDATE_ALL)) return false;
            return true;
        })) return false;

        var lease = new Lease(cast, until);
        for (var pos : positions) if (level.getBlockState(pos).is(ice.getBlock())) cells.put(pos, lease);
        nextExpiry = Math.min(nextExpiry, until);
        setDirty();
        for (var rider : riders) lift(rider, area.maxY);
        FieldBloom.send(level, base, positions);
        level.playSound(null, base, SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.05f, .72f + layer * .045f);
        return true;
    }

    private static boolean headroom(ServerLevel level, Entity rider, double dy) {
        var box = rider.getBoundingBox();
        var sweep = new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + dy, box.maxZ);
        return !level.getBlockCollisions(rider, sweep).iterator().hasNext();
    }

    private static void lift(LivingEntity rider, double top) {
        // The new block is already solid. Synchronize the player's exact feet with the client.
        double y = rider.getY() + (top - rider.getBoundingBox().minY);
        if (rider instanceof ServerPlayer player && player.connection != null) {
            player.teleportTo(player.getX(), y, player.getZ());
            // The first layer can land during PlayerTick.Post. The connection restores its
            // last accepted position after doTick, so keep that snapshot on the same face.
            player.connection.resetPosition();
        } else rider.setPos(rider.getX(), y, rider.getZ());
        if (rider.getDeltaMovement().y < 0) rider.setDeltaMovement(rider.getDeltaMovement().multiply(1, 0, 1));
        rider.setOnGround(true);
        rider.resetFallDistance();
    }

    boolean owns(BlockPos pos) { return cells.containsKey(pos); }

    void release(BlockPos pos) {
        if (cells.remove(pos) != null) setDirty();
    }

    void thaw(ServerLevel level, long now) {
        nextExpiry = Long.MAX_VALUE;
        var due = new HashMap<BlockPos, Lease>();
        for (var entry : cells.entrySet()) {
            long until = entry.getValue().until();
            if (until > now) nextExpiry = Math.min(nextExpiry, until);
            else if (!level.hasChunkAt(entry.getKey())) nextExpiry = Math.min(nextExpiry, now + 1);
            else due.put(entry.getKey(), entry.getValue());
        }
        // Removal calls onRemove synchronously. Never mutate the live map through its iterator.
        for (var entry : due.entrySet()) {
            var pos = entry.getKey();
            if (cells.get(pos) != entry.getValue()) continue;
            if (!level.getBlockState(pos).is(ModBlocks.PILLAR_ICE.get())) release(pos);
            else if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL))
                nextExpiry = Math.min(nextExpiry, now + 1);
        }
    }
}
