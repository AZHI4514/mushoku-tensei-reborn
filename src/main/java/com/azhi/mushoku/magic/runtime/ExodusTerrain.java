package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The head consumes material. Only the stopped head can start fires. */
final class ExodusTerrain {
    private static final TagKey<Block> MELTABLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "exodus_meltable"));
    private record Contact(double time, BlockPos pos) {}

    private ExodusTerrain() {}

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.hasChunkAt(pos);
    }

    private static boolean editable(ServerPlayer owner, BlockPos pos) {
        var level = owner.serverLevel();
        return owner.mayBuild() && owner.mayInteract(level, pos) && !level.captureBlockSnapshots
                && !level.restoringBlockSnapshots;
    }

    static double carve(ServerPlayer owner, Vec3 start, AABB bounds, ExodusFlame.Sweep sweep) {
        var level = owner.serverLevel();
        var contacts = new ArrayList<Contact>();
        double barrier = ExodusFlame.MISS;
        // Order by entry time, never by block iteration order. A denied break must
        // stop the front before any voxel on the other side can be changed.
        var min = BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ);
        var max = BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ);
        for (var pos : BlockPos.betweenClosed(min, max)) {
            double x = pos.getX() - start.x, y = pos.getY() - start.y, z = pos.getZ() - start.z;
            var earth = EarthCollision.at(level, pos, Shapes.empty());
            if (!earth.isEmpty()) {
                for (var box : earth.toAabbs()) {
                    barrier = Math.min(barrier, sweep.contact(x + box.minX, y + box.minY, z + box.minZ,
                            x + box.maxX, y + box.maxY, z + box.maxZ));
                }
            }
            if (loaded(level, pos) && passable(level.getBlockState(pos))) continue;
            double at = sweep.contact(x, y, z, x + 1, y + 1, z + 1);
            if (at != ExodusFlame.MISS) contacts.add(new Contact(at, pos.immutable()));
        }
        contacts.sort(Comparator.comparingDouble(Contact::time));
        for (var hit : contacts) {
            if (hit.time >= barrier) break;
            var pos = hit.pos;
            if (!loaded(level, pos)) return hit.time;
            var state = level.getBlockState(pos);
            if (passable(state)) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (!meltable(state) || state.hasBlockEntity() || hardness < 0 || hardness > 3
                    || !state.getFluidState().isEmpty() || !editable(owner, pos)
                    || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, owner)).isCanceled()
                    || level.getBlockState(pos) != state
                    || !level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) return hit.time;
        }
        return barrier;
    }

    private static boolean passable(BlockState state) {
        return state.isAir() || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE);
    }

    /** The data tag is an allowlist, and this guard keeps stone out if another
     * data pack later broadens that tag. Stone-like building materials stop the
     * head instead of being consumed by the continuous melt.
     */
    private static boolean meltable(BlockState state) {
        if (!state.is(MELTABLE) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.BASE_STONE_NETHER)) return false;
        return !state.is(Blocks.SANDSTONE) && !state.is(Blocks.RED_SANDSTONE)
                && !state.is(Blocks.TERRACOTTA) && !state.is(Blocks.WHITE_TERRACOTTA)
                && !state.is(Blocks.ORANGE_TERRACOTTA) && !state.is(Blocks.YELLOW_TERRACOTTA)
                && !state.is(Blocks.BROWN_TERRACOTTA) && !state.is(Blocks.RED_TERRACOTTA)
                && !state.is(Blocks.LIGHT_GRAY_TERRACOTTA) && !state.is(Blocks.CALCITE)
                && !state.is(Blocks.DRIPSTONE_BLOCK) && !state.is(Blocks.POINTED_DRIPSTONE)
                && !state.is(Blocks.END_STONE);
    }

    // Search down from the flight plane, never under a roof or through a fluid.
    private static BlockPos surface(ServerLevel level, BlockPos origin) {
        for (int i = 0; i <= ExodusFlame.SEA_RADIUS; ++i) {
            BlockPos here = origin.below(i);
            if (!loaded(level, here) || !loaded(level, here.below())) break;
            if (!passable(level.getBlockState(here))) break;
            var floor = level.getBlockState(here.below());
            if (floor.isFaceSturdy(level, here.below(), Direction.UP)) return here;
        }
        return null;
    }

    static BlockPos base(ServerLevel level, Vec3 stop) {
        var origin = BlockPos.containing(stop);
        var ground = surface(level, origin);
        return ground == null ? origin : ground;
    }

    static void spread(ServerPlayer owner, Vec3 stop, int tick) {
        var level = owner.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;
        var origin = BlockPos.containing(stop);
        double inner = tick == 0 ? -1 : Math.pow(ExodusFlame.front(tick - 1), 2);
        double outer = Math.pow(ExodusFlame.front(tick), 2);
        int r = ExodusFlame.SEA_RADIUS;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            int d2 = x * x + z * z;
            if (d2 <= inner || d2 > outer) continue;
            var pos = surface(level, origin.offset(x, 0, z));
            if (pos == null || !level.isEmptyBlock(pos) || !editable(owner, pos)) continue;
            var to = Vec3.atCenterOf(pos);
            if (!level.hasChunksAt(Math.min(origin.getX(), pos.getX()), Math.min(origin.getZ(), pos.getZ()),
                    Math.max(origin.getX(), pos.getX()), Math.max(origin.getZ(), pos.getZ())) || level.clip(new ClipContext(stop, to, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.ANY, owner)).getType() != HitResult.Type.MISS) continue;
            ignite(owner, pos);
        }
    }

    private static void ignite(ServerPlayer owner, BlockPos pos) {
        var level = owner.serverLevel();
        var fire = BaseFireBlock.getState(level, pos);
        if (!fire.canSurvive(level, pos)) return;
        // Defer onPlace (including portal creation) and neighbour updates until approved.
        var before = BlockSnapshot.create(level.dimension(), level, pos);
        level.captureBlockSnapshots = true;
        int count = level.capturedBlockSnapshots.size();
        try {
            if (!level.setBlock(pos, fire, Block.UPDATE_ALL)) return;
        } finally {
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.subList(count, level.capturedBlockSnapshots.size()).clear();
        }
        boolean accepted = false;
        try {
            accepted = !EventHooks.onBlockPlace(owner, before, Direction.UP);
        } finally {
            if (!accepted) {
                level.restoringBlockSnapshots = true;
                try {
                    before.restore(Block.UPDATE_CLIENTS);
                } finally {
                    level.restoringBlockSnapshots = false;
                }
            }
        }
        if (accepted) {
            fire.onPlace(level, pos, before.getState(), false);
            level.markAndNotifyBlock(pos, level.getChunkAt(pos), before.getState(), fire, Block.UPDATE_ALL, 512);
        }
    }
}
