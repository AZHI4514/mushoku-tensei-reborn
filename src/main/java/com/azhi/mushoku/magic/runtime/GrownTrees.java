package com.azhi.mushoku.magic.runtime;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Chunk-local provenance. Coordinates come only from TreeFeature or a committed repair.
 * Worldgen workers write only to the chunks owned by their generation region. */
public final class GrownTrees implements INBTSerializable<CompoundTag> {
    private static final Supplier<AttachmentType<GrownTrees>> TREES = PlayerMana.ATTACHMENTS.register(
            "grown_trees", () -> AttachmentType.serializable(GrownTrees::new).build());
    private record Part(long[] chunks, LongOpenHashSet positions) {}
    private final Map<BlockPos, Part> trees = new HashMap<>();
    private BlockPos breaking;
    private long tick;

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, GrownTrees::beforeBreak);
        TreeHistory.register(bus);
    }

    static boolean wood(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(Blocks.MANGROVE_ROOTS) || state.is(Blocks.MUDDY_MANGROVE_ROOTS);
    }

    static boolean part(BlockState state) {
        return !state.hasBlockEntity() && (wood(state) || state.is(BlockTags.LEAVES));
    }

    public static void record(WorldGenLevel level, Set<BlockPos> roots, Set<BlockPos> logs, Set<BlockPos> leaves) {
        // Trunk placers also write dirt. Never attach the soil or adjacent player blocks.
        var root = logs.stream().filter(p -> level.getBlockState(p).is(BlockTags.LOGS))
                .min(BlockPos::compareTo).orElse(null);
        if (root == null || leaves.isEmpty()) return;
        var groups = new HashMap<ChunkPos, LongOpenHashSet>();
        for (var set : List.of(roots, logs, leaves)) {
            for (var pos : set) {
                if (part(level.getBlockState(pos)))
                    groups.computeIfAbsent(new ChunkPos(pos), k -> new LongOpenHashSet()).add(pos.asLong());
            }
        }
        long[] chunks = groups.keySet().stream().mapToLong(ChunkPos::toLong).toArray();
        groups.forEach((key, positions) -> {
            var chunk = level.getChunk(key.x, key.z);
            var memory = chunk.getData(TREES);
            memory.trees.values().forEach(old -> old.positions.removeAll(positions));
            memory.trees.values().removeIf(old -> old.positions.isEmpty());
            memory.trees.put(root, new Part(chunks, positions));
            chunk.setUnsaved(true);
        });
        if (level instanceof ServerLevel server) TreeHistory.forget(server, root);
    }

    private static void beforeBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !wood(event.getState())) return;
        var memory = level.getChunkAt(event.getPos()).getExistingDataOrNull(TREES);
        if (memory != null) {
            memory.breaking = event.getPos().immutable();
            memory.tick = level.getGameTime();
        }
    }

    private BlockPos owner(BlockPos pos) {
        for (var entry : trees.entrySet())
            if (entry.getValue().positions.contains(pos.asLong())) return entry.getKey();
        return null;
    }

    public static void removed(LevelChunk chunk, BlockPos pos, BlockState previous) {
        if (!(chunk.getLevel() instanceof ServerLevel level) || !part(previous)) return;
        var memory = chunk.getExistingDataOrNull(TREES);
        if (memory == null) return;
        var root = memory.owner(pos);
        if (root == null) return;
        var part = memory.trees.get(root);
        if (pos.equals(memory.breaking) && memory.tick == level.getGameTime() && wood(previous)) {
            memory.breaking = null;
            if (TreeHistory.get(level, root) == null)
                snapshot(level, root, part.chunks, pos, previous);
        }
        part.positions.remove(pos.asLong());
        if (part.positions.isEmpty()) memory.trees.remove(root);
    }

    private static void snapshot(ServerLevel level, BlockPos root, long[] chunks, BlockPos cut, BlockState previous) {
        var states = new HashMap<BlockPos, BlockState>();
        for (long key : chunks) {
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) return; // Don't force load a canopy or issue a partial receipt.
            var memory = chunk.getExistingDataOrNull(TREES);
            var part = memory == null ? null : memory.trees.get(root);
            if (part == null) continue;
            for (long packed : part.positions) {
                var pos = BlockPos.of(packed);
                var state = pos.equals(cut) ? previous : chunk.getBlockState(pos);
                if (part(state)) states.put(pos, state);
            }
        }
        if (states.containsKey(cut)) TreeHistory.remember(level, root, states);
    }

    static boolean restore(ServerPlayer caster, BlockHitResult hit) {
        var level = caster.serverLevel();
        var pos = hit.getBlockPos();
        var memory = level.getChunkAt(pos).getExistingDataOrNull(TREES);
        var root = memory == null ? null : memory.owner(pos);
        if (root == null && hit.getDirection() == Direction.UP) root = TreeHistory.stump(level, pos.above());
        var states = root == null ? null : TreeHistory.get(level, root);
        if (states == null) {
            PlayerSpells.message(caster, "tree_aim");
            return false;
        }
        if (!rebuild(caster, root, states)) {
            PlayerSpells.message(caster, "tree_blocked");
            return false;
        }
        TreeHistory.forget(level, root);
        HealingBloom.send(level, -1, hit.getLocation());
        return true;
    }

    private static boolean rebuild(ServerPlayer caster, BlockPos root, Map<BlockPos, BlockState> states) {
        var level = caster.serverLevel();
        if (!caster.mayBuild()) return false;
        var missing = new ArrayList<BlockPos>();
        var groups = new HashMap<ChunkPos, LongOpenHashSet>();
        for (var entry : states.entrySet()) {
            var pos = entry.getKey();
            var expected = entry.getValue();
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
            var current = level.getBlockState(pos);
            var memory = level.getChunkAt(pos).getExistingDataOrNull(TREES);
            if (memory == null || !root.equals(memory.owner(pos))) {
                // Matching hand-placed logs are obstacles too. Never adopt them as tree parts.
                if (!current.isAir() && (expected.getFluidState().isEmpty()
                        || current != expected.getFluidState().createLegacyBlock())) return false;
                if (!caster.mayInteract(level, pos) || level.getBlockEntity(pos) != null
                        || !level.isUnobstructed(expected, pos, net.minecraft.world.phys.shapes.CollisionContext.empty()))
                    return false;
                missing.add(pos);
            } else if (!current.is(expected.getBlock())) return false;
            groups.computeIfAbsent(new ChunkPos(pos), k -> new LongOpenHashSet()).add(pos.asLong());
        }
        if (missing.isEmpty()) return false;
        missing.sort(BlockPos::compareTo);
        if (!BlockPlacement.commit(caster, () -> {
            for (var pos : missing)
                if (!level.setBlock(pos, states.get(pos), Block.UPDATE_ALL)) return false;
            return true;
        })) return false;
        long[] chunks = groups.keySet().stream().mapToLong(ChunkPos::toLong).toArray();
        groups.forEach((key, positions) -> {
            var chunk = level.getChunk(key.x, key.z);
            chunk.getData(TREES).trees.put(root, new Part(chunks, positions));
            chunk.setUnsaved(true);
        });
        return true;
    }

    @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var result = new CompoundTag();
        var list = new ListTag();
        trees.forEach((root, part) -> {
            var tag = new CompoundTag();
            tag.putLong("root", root.asLong());
            tag.putLongArray("chunks", part.chunks);
            tag.putLongArray("blocks", part.positions.toLongArray());
            list.add(tag);
        });
        result.put("trees", list);
        return result;
    }

    @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        trees.clear();
        for (var item : tag.getList("trees", Tag.TAG_COMPOUND)) {
            var data = (CompoundTag) item;
            trees.put(BlockPos.of(data.getLong("root")), new Part(data.getLongArray("chunks"),
                    new LongOpenHashSet(data.getLongArray("blocks"))));
        }
    }
}
