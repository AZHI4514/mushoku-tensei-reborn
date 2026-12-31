package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Persist only placed ice. A restart must not replay placement or recover a mined block. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class FieldIceData extends SavedData {
    private static final Factory<FieldIceData> FACTORY = new Factory<>(FieldIceData::new, (tag, lookup) -> load(tag));
    private record Lease(boolean source, long until) {}
    private final Map<BlockPos, Lease> cells = new HashMap<>();
    private long next = Long.MAX_VALUE;
    final List<IcicleFieldCast> casts = new ArrayList<>();
    final FieldFreeze freeze = new FieldFreeze();

    static FieldIceData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, Mushoku.MOD_ID + "_icicle_fields");
    }

    static FieldIceData load(CompoundTag tag) {
        var data = new FieldIceData();
        var entries = tag.getLongArray("Ice");
        for (int i = 0; i + 2 < entries.length; i += 3) {
            data.hold(BlockPos.of(entries[i]), entries[i + 2] != 0, entries[i + 1]);
        }
        data.setDirty(false);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        long[] entries = new long[cells.size() * 3];
        int i = 0;
        for (var entry : cells.entrySet()) {
            entries[i++] = entry.getKey().asLong();
            entries[i++] = entry.getValue().until;
            entries[i++] = entry.getValue().source ? 1 : 0;
        }
        tag.putLongArray("Ice", entries);
        return tag;
    }

    boolean owns(BlockPos pos) { return cells.containsKey(pos); }
    boolean empty() { return cells.isEmpty(); }

    void hold(BlockPos pos, boolean source, long until) {
        cells.put(pos.immutable(), new Lease(source, until));
        next = Math.min(next, until);
        setDirty();
    }

    void extend(BlockPos pos, long until) {
        var cell = cells.get(pos);
        if (cell != null && cell.until < until) hold(pos, cell.source, until);
    }

    BlockState thawed(BlockPos pos, boolean evaporates) {
        var cell = cells.get(pos);
        return (!evaporates && cell != null && cell.source ? Blocks.WATER : Blocks.AIR).defaultBlockState();
    }

    @SubscribeEvent public static void changed(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getState().is(ModBlocks.FIELD_ICE.get())) return;
        var data = get(level);
        if (data.cells.remove(event.getPos()) != null) data.setDirty();
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        var data = get(level);
        long now = level.getGameTime();
        data.casts.removeIf(cast -> cast.advance(now));
        if (now >= data.next) data.thaw(level, now);
        // Use the final occupied cells for this tick, including new fronts and expired ice.
        data.freeze.damageTick(level, now);
    }

    void thaw(ServerLevel level, long now) {
        next = Long.MAX_VALUE;
        var due = new ArrayList<BlockPos>();
        for (var entry : cells.entrySet()) {
            if (entry.getValue().until > now) next = Math.min(next, entry.getValue().until);
            else if (!level.hasChunkAt(entry.getKey())) next = Math.min(next, now + 10);
            else due.add(entry.getKey());
        }
        // Block updates may synchronously release other entries. Never write through the map iterator.
        for (var pos : due) {
            var lease = cells.get(pos);
            if (lease == null || lease.until > now) continue;
            if (level.getBlockState(pos).is(ModBlocks.FIELD_ICE.get()))
                level.setBlock(pos, thawed(pos, level.dimensionType().ultraWarm()), Block.UPDATE_ALL);
            cells.remove(pos);
            setDirty();
        }
    }
}
