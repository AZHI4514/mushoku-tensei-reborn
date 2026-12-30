package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Healing;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Short-lived snapshots live with the dimension, not with the player who felled the tree. */
final class TreeHistory implements INBTSerializable<CompoundTag> {
    private static final Supplier<AttachmentType<TreeHistory>> CUTS = PlayerMana.ATTACHMENTS.register(
            "tree_cuts", () -> AttachmentType.serializable(TreeHistory::new).build());
    private record Cut(long tick, Map<BlockPos, BlockState> blocks) {}
    private final Map<BlockPos, Cut> recent = new HashMap<>();

    static void register(IEventBus bus) { bus.addListener(TreeHistory::tick); }

    private static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 100 == 0) {
            var history = level.getExistingDataOrNull(CUTS);
            if (history != null) history.recent.values().removeIf(c -> !Healing.fresh(c.tick, level.getGameTime()));
        }
    }

    static Map<BlockPos, BlockState> get(ServerLevel level, BlockPos root) {
        var history = level.getExistingDataOrNull(CUTS);
        var cut = history == null ? null : history.recent.get(root);
        return cut != null && Healing.fresh(cut.tick, level.getGameTime()) ? cut.blocks : null;
    }

    /** A dark oak or a giant spruce can have four separate trunk bases. Resolve by
     * exact recorded wood, never by distance to a neighbouring tree. */
    static BlockPos stump(ServerLevel level, BlockPos pos) {
        if (get(level, pos) != null) return pos;
        var history = level.getExistingDataOrNull(CUTS);
        if (history == null) return null;
        for (var entry : history.recent.entrySet()) {
            var cut = entry.getValue();
            if (!Healing.fresh(cut.tick, level.getGameTime())) continue;
            var block = cut.blocks.get(pos);
            if (block != null && GrownTrees.wood(block) && !cut.blocks.containsKey(pos.below()))
                return entry.getKey();
        }
        return null;
    }

    static void remember(ServerLevel level, BlockPos root, Map<BlockPos, BlockState> states) {
        level.getData(CUTS).recent.put(root, new Cut(level.getGameTime(), states));
    }

    static void forget(ServerLevel level, BlockPos root) {
        var history = level.getExistingDataOrNull(CUTS);
        if (history != null) history.recent.remove(root);
    }

    @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var result = new CompoundTag();
        var trees = new ListTag();
        recent.forEach((root, cut) -> {
            var data = new CompoundTag();
            data.putLong("root", root.asLong());
            data.putLong("time", cut.tick);
            var blocks = new ListTag();
            cut.blocks.forEach((pos, state) -> {
                var tag = NbtUtils.writeBlockState(state);
                tag.putLong("pos", pos.asLong());
                blocks.add(tag);
            });
            data.put("blocks", blocks);
            trees.add(data);
        });
        result.put("cuts", trees);
        return result;
    }

    @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        recent.clear();
        var registry = provider.lookupOrThrow(Registries.BLOCK);
        for (var item : tag.getList("cuts", Tag.TAG_COMPOUND)) {
            var data = (CompoundTag) item;
            var states = new HashMap<BlockPos, BlockState>();
            for (var block : data.getList("blocks", Tag.TAG_COMPOUND)) {
                var entry = (CompoundTag) block;
                var state = NbtUtils.readBlockState(registry, entry);
                if (GrownTrees.part(state)) states.put(BlockPos.of(entry.getLong("pos")), state);
            }
            recent.put(BlockPos.of(data.getLong("root")), new Cut(data.getLong("time"), states));
        }
    }
}
