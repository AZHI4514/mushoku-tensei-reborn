package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.SpellMode;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** -Pforest first, then -PreopenForest=<sample UUID>. Only opens this probe's disposable world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ForestCheck {
    private static final boolean REOPEN = Boolean.getBoolean("mushoku.healing.reopen");
    private static final Path REPORT = Path.of(System.getProperty("mushoku.healing.report"));
    private static boolean started, queued;
    private static int ticks, age;
    private static volatile String result;
    private static BlockPos source;
    private static long firstTick = -1;
    private static long due;
    private static boolean hasFootprint;
    private static boolean observedFlow;

    // The player may enter after the lease expires. Inspect it on the server's first tick.
    @SubscribeEvent public static void onLoad(LevelTickEvent.Pre event) throws Exception {
        if (!REOPEN || !(event.getLevel() instanceof ServerLevel level)
                || level != level.getServer().overworld() || result != null) return;
        if (firstTick >= 0) {
            if (hasFootprint && level.getGameTime() < due) {
                if (!level.isEmptyBlock(source.north())) result = "FAIL backflow reached saved launch footprint";
                if (!level.getFluidState(source.east(2).north()).isEmpty()) observedFlow = true;
            }
            return;
        }
        var sample = Files.readString(REPORT.resolveSibling("water.txt")).split(" ");
        source = BlockPos.of(Long.parseLong(sample[0]));
        due = Long.parseLong(sample[1]);
        firstTick = level.getGameTime();
        var water = FloodWater.get(level);
        if (firstTick >= due) result = "FAIL sample expired before restart";
        else if (!water.owns(source) || water.owns(source.east(2)))
            result = "FAIL lost temporary water ownership on restart";
        else if (!level.getBlockState(source).is(Blocks.WATER))
            result = "FAIL saved water block missing";
        // Old samples checked source expiry only. Open identical outlets only in new samples.
        hasFootprint = sample.length == 3 && sample[2].equals("footprint");
        if (hasFootprint && result == null) {
            for (var cell : java.util.List.of(source, source.east(2))) {
                if (!level.getBlockState(cell.north()).is(Blocks.STONE))
                    throw new AssertionError("Missing outlet wall");
                level.setBlockAndUpdate(cell.north(), Blocks.AIR.defaultBlockState());
            }
        }
    }

    // Two isolated cells in the spawn chunk. Only the first one belongs to Flood Flush.
    private static void saveWater(ServerPlayer player) throws Exception {
        var level = player.serverLevel();
        var temporary = player.chunkPosition().getBlockAt(6, level.getMaxBuildHeight() - 8, 6);
        for (var cell : java.util.List.of(temporary, temporary.east(2))) {
            for (var side : Direction.values()) {
                level.setBlockAndUpdate(cell.relative(side), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(cell.north().relative(side), Blocks.STONE.defaultBlockState());
            }
            level.setBlockAndUpdate(cell, Blocks.WATER.defaultBlockState());
        }
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FloodProbe"));
        caster.setPos(Vec3.atBottomCenterOf(temporary.north()));
        FloodWater.get(level).hold(temporary, level.getGameTime(), new FloodOrigin(caster));
        Files.writeString(REPORT.resolveSibling("water.txt"),
                temporary.asLong() + " " + (level.getGameTime() + 100) + " footprint");
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (!Boolean.getBoolean("mushoku.healing.forest")) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 2800 || result != null) {
            Files.writeString(REPORT, result == null ? "FAIL timeout" : result);
            mc.stop();
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            if (REOPEN) mc.createWorldOpenFlows().openWorld("HealingForest", () -> mc.setScreen(title));
            else {
                var settings = new LevelSettings("HealingForest", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                        false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("HealingForest", settings, new WorldOptions(1L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL)
                                .value().createWorldDimensions(), title);
            }
        }
        if (!started || queued || mc.player == null || mc.screen != null || mc.getOverlay() != null || ++age < 120) return;
        queued = true;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            try {
                var p = server.getPlayerList().getPlayer(id);
                if (REOPEN) reopen(p);
                else find(p);
            } catch (Throwable t) { result = "FAIL " + t; }
        });
    }

    private static void find(ServerPlayer p) throws Exception {
        var level = p.serverLevel();
        var centre = p.blockPosition();
        for (int r = 1; r <= 54; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                var root = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.offset(dx, 0, dz)).below();
                if (!level.getBlockState(root).is(BlockTags.LOGS)) continue;
                while (level.getBlockState(root.below()).is(BlockTags.LOGS)) root = root.below();
                if (!level.getBlockState(root.below()).is(BlockTags.DIRT)
                        || !level.getBlockState(root.above(2)).is(BlockTags.LOGS)) continue;
                var loss = root;
                if (Boolean.getBoolean("mushoku.healing.leaf")) {
                    while (level.getBlockState(loss).is(BlockTags.LOGS)) loss = loss.above();
                    if (!level.getBlockState(loss).is(BlockTags.LEAVES)) continue;
                }
                if (!p.gameMode.destroyBlock(loss) || !level.isEmptyBlock(loss))
                    throw new AssertionError("Cannot damage tree at " + loss);
                var states = TreeHistory.get(level, root);
                if (states == null || !states.containsKey(loss) || !states.containsKey(root)
                        || states.values().stream().noneMatch(s -> s.is(BlockTags.LEAVES)))
                    throw new AssertionError("No worldgen provenance at " + root);
                saveWater(p);
                String extra = loss.equals(root) ? "" : " " + loss.asLong();
                Files.writeString(REPORT.resolveSibling("tree.txt"), root.asLong() + " " + states.size() + extra);
                result = "PASS natural " + states.get(root) + " " + root + " size=" + states.size()
                        + " removed=" + states.get(loss) + " at " + loss;
                return;
            }
        }
        throw new AssertionError("No straight tree in sample");
    }

    private static void reopen(ServerPlayer p) throws Exception {
        var args = Files.readString(REPORT.resolveSibling("tree.txt")).split(" ");
        var root = BlockPos.of(Long.parseLong(args[0]));
        var level = p.serverLevel();
        var states = TreeHistory.get(level, root);
        if (firstTick < 0 || level.getGameTime() < due) throw new AssertionError("Did not observe the water deadline");
        var water = FloodWater.get(level);
        if (hasFootprint && !observedFlow) throw new AssertionError("No control flow before the water deadline");
        if (water.owns(source) || !level.isEmptyBlock(source)
                || water.owns(source.east(2)) || !level.getBlockState(source.east(2)).is(Blocks.WATER))
            throw new AssertionError("Temporary water did not drain independently of original water");
        var loss = args.length == 3 ? BlockPos.of(Long.parseLong(args[2])) : root;
        if (!level.isEmptyBlock(loss) || states == null || states.size() != Integer.parseInt(args[1])
                || !states.containsKey(loss))
            throw new AssertionError("Lost natural cut on disk");
        boolean repaired;
        if (loss.equals(root)) {
            var hit = new BlockHitResult(Vec3.atBottomCenterOf(root), Direction.UP, root.below(), false);
            repaired = GrownTrees.restore(p, hit);
        } else {
            if (!states.get(loss).is(BlockTags.LEAVES)
                    || states.keySet().stream().filter(level::isEmptyBlock).count() != 1)
                throw new AssertionError("Expected just one missing leaf after restart");
            var side = Direction.Plane.HORIZONTAL.stream().filter(d -> level.isEmptyBlock(root.above().relative(d))
                    && level.isEmptyBlock(root.above().relative(d, 2)) && level.isEmptyBlock(root.relative(d, 2)))
                    .findFirst().orElseThrow();
            var stand = Vec3.atBottomCenterOf(root.relative(side, 2));
            p.connection.teleport(stand.x, stand.y, stand.z, side.getOpposite().toYRot(), 0);
            repaired = HealingCast.cast(p, SpellMode.TREE, false);
        }
        if (!repaired || level.getBlockState(loss) != states.get(loss))
            throw new AssertionError("Natural restoration or surviving provenance lost");
        for (var entry : states.entrySet())
            if (!level.getBlockState(entry.getKey()).is(entry.getValue().getBlock()))
                throw new AssertionError("Tree block missing at " + entry.getKey());
        if (TreeHistory.get(level, root) != null)
            throw new AssertionError("First cut not cleared");
        if (!p.gameMode.destroyBlock(root.above()) || TreeHistory.get(level, root) == null)
            throw new AssertionError("Missing second cut");
        result = "PASS reloaded and restored " + states.size() + " tree blocks, repaired " + states.get(loss) + ", second cut recorded"
                + ", water owned at " + firstTick + ", drained after deadline " + due + ", original water intact"
                + (hasFootprint ? ", dry launch and flowing control" : "");
    }
}
