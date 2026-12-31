package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Keeps each temporary wall's block provenance separate from natural or player ice. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class IceFortressData extends SavedData {
    private static final Factory<IceFortressData> FACTORY =
            new Factory<>(IceFortressData::new, (tag, lookup) -> load(tag));

    private static final class Lease {
        final UUID id;
        final long until;
        final Set<Long> blocks = new LinkedHashSet<>();

        Lease(UUID id, long until) {
            this.id = id;
            this.until = until;
        }
    }

    private final Map<UUID, Lease> walls = new LinkedHashMap<>();
    private long next = Long.MAX_VALUE;

    static IceFortressData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, Mushoku.MOD_ID + "_ice_fortresses");
    }

    static IceFortressData load(CompoundTag tag) {
        var data = new IceFortressData();
        for (var value : tag.getList("Walls", Tag.TAG_COMPOUND)) {
            var wall = (CompoundTag) value;
            UUID id = wall.getUUID("Id");
            var lease = new Lease(id, wall.getLong("Until"));
            for (long pos : wall.getLongArray("Blocks")) lease.blocks.add(pos);
            data.walls.put(id, lease);
            data.next = Math.min(data.next, lease.until);
        }
        data.setDirty(false);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        var list = new ListTag();
        for (var lease : walls.values()) {
            var wall = new CompoundTag();
            wall.putUUID("Id", lease.id);
            wall.putLong("Until", lease.until);
            wall.putLongArray("Blocks", lease.blocks.stream().mapToLong(Long::longValue).toArray());
            list.add(wall);
        }
        tag.put("Walls", list);
        return tag;
    }

    void add(UUID id, long until, Collection<BlockPos> positions) {
        var lease = new Lease(id, until);
        for (var pos : positions) lease.blocks.add(pos.asLong());
        walls.put(id, lease);
        next = Math.min(next, until);
        setDirty();
    }

    boolean owns(BlockPos pos) {
        long packed = pos.asLong();
        return walls.values().stream().anyMatch(wall -> wall.blocks.contains(packed));
    }

    /** Called on a successful chunk write, including quiet writes without neighbor updates.
     * A BreakEvent alone may still be vetoed. Never transfer a lease to later player ice. */
    public static void removed(ServerLevel level, BlockPos pos) {
        var data = get(level);
        long packed = pos.asLong();
        for (var it = data.walls.values().iterator(); it.hasNext();) {
            var wall = it.next();
            if (!wall.blocks.remove(packed)) continue;
            if (wall.blocks.isEmpty()) it.remove();
            data.setDirty();
            return;
        }
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        var data = get(level);
        long now = level.getGameTime();
        if (now < data.next) return;
        data.expire(level, now);
    }

    private void expire(ServerLevel level, long now) {
        next = Long.MAX_VALUE;
        var due = new ArrayList<Lease>();
        for (var lease : walls.values()) {
            if (lease.until > now) next = Math.min(next, lease.until);
            else due.add(lease);
        }
        for (var lease : due) {
            // setBlock calls removed synchronously, including for neighboring ice.
            for (long packed : List.copyOf(lease.blocks)) {
                if (!lease.blocks.contains(packed)) continue;
                var pos = BlockPos.of(packed);
                if (!level.hasChunkAt(pos)) continue;
                if (level.getBlockState(pos).is(Blocks.ICE))
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                else removed(level, pos);
            }
            // Unloaded chunks and rejected writes must be retried without forcing chunk loads.
            if (!lease.blocks.isEmpty()) next = Math.min(next, now + 10);
        }
    }
}
