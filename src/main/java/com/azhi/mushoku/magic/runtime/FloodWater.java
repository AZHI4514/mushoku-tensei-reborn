package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Flood;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.CreateFluidSourceEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Dimension-local leases survive a save or chunk unload. Never claim a natural source. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class FloodWater extends SavedData {
    private static final Factory<FloodWater> FACTORY = new Factory<>(FloodWater::new, (tag, lookup) -> load(tag));
    private final Long2LongOpenHashMap expiry = new Long2LongOpenHashMap();
    private final Set<FloodOrigin> origins = new LinkedHashSet<>();
    private long next = Long.MAX_VALUE;
    // Only already placed water needs to persist. A stopped server never resumes terrain edits on login.
    final List<FloodFlush> waves = new ArrayList<>();

    static FloodWater get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, Mushoku.MOD_ID + "_flood_water");
    }

    static FloodWater load(CompoundTag tag) {
        var data = new FloodWater();
        long[] entries = tag.getLongArray("Sources");
        for (int i = 0; i + 1 < entries.length; i += 2) {
            data.expiry.put(entries[i], entries[i + 1]);
            data.next = Math.min(data.next, entries[i + 1]);
        }
        var origins = tag.getList("Origins", Tag.TAG_COMPOUND);
        for (int i = 0; i < origins.size(); i++) data.origins.add(new FloodOrigin(origins.getCompound(i)));
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        long[] entries = new long[expiry.size() * 2];
        int i = 0;
        for (var it = expiry.long2LongEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            entries[i++] = entry.getLongKey();
            entries[i++] = entry.getLongValue();
        }
        tag.putLongArray("Sources", entries);
        var saved = new ListTag();
        for (var origin : origins) saved.add(origin.save());
        tag.put("Origins", saved);
        return tag;
    }

    boolean owns(BlockPos pos) { return expiry.containsKey(pos.asLong()); }

    void hold(BlockPos pos, long now, FloodOrigin origin) {
        hold(pos, now);
        if (origin.remember(pos)) origins.add(origin);
    }

    /** Called only for vanilla water about to spread, never buckets or direct block placement. */
    public static boolean blockReturn(ServerLevel level, BlockPos to, Direction direction) {
        var data = get(level);
        if (data.origins.isEmpty()) return false;
        return data.blockReturn(to.relative(direction.getOpposite()), to);
    }

    boolean blockReturn(BlockPos from, BlockPos to) {
        // Multiple casts can share a source. Check all vetoes before recording any descendants.
        long donor = from.asLong();
        for (var origin : origins) {
            if (origin.contains(donor) && origin.protects(to)) return true;
        }
        for (var origin : origins) {
            if (origin.contains(donor) && origin.remember(to)) setDirty();
        }
        return false;
    }

    void hold(BlockPos pos, long now) {
        long until = now + Flood.HOLD;
        expiry.put(pos.asLong(), until);
        next = Math.min(next, until);
        setDirty();
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        var data = get(level);
        long now = level.getGameTime();
        data.waves.removeIf(wave -> wave.advance(now));
        if (now >= data.next) data.drain(level, now);
        if (data.origins.removeIf(origin -> origin.expired(now))) data.setDirty();
    }

    // NeoForge asks about each donating neighbour. Temporary water flows normally, but must
    // not leave a new, unowned infinite pool around the rim or in a gap after the first row drains.
    @SubscribeEvent public static void source(CreateFluidSourceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getState().is(Blocks.WATER)
                && get(level).owns(event.getPos())) event.setCanConvert(false);
    }

    @SubscribeEvent public static void replaced(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var data = get(level);
        long pos = event.getPos().asLong();
        var state = event.getState().getFluidState();
        if (event.getState().is(Blocks.WATER) && state.isSource() && data.expiry.containsKey(pos)) return;
        if (data.expiry.remove(pos) != 0) data.setDirty();
        if (event.getState().is(Blocks.WATER) && !state.isSource()) return;
        for (var origin : data.origins) {
            if (origin.forget(pos)) data.setDirty();
        }
    }

    void drain(ServerLevel level, long now) {
        next = Long.MAX_VALUE;
        var due = new ArrayList<BlockPos>();
        for (var it = expiry.long2LongEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            long end = entry.getLongValue();
            if (end > now) {
                next = Math.min(next, end);
                continue;
            }
            var pos = BlockPos.of(entry.getLongKey());
            if (!level.hasChunkAt(pos)) {
                next = Math.min(next, now + 10);
                continue;
            }
            due.add(pos);
            it.remove();
        }
        if (due.isEmpty()) return;
        setDirty();
        // Neighbour notifications can re-enter replaced(), so perform writes outside the iterator.
        for (var pos : due) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.WATER) && state.getFluidState().isSource())
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
