package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** -Pforest first, then -PreopenForest=<sample UUID>. Only opens this probe's disposable world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ForestCheck {
    private static final boolean REOPEN = Boolean.getBoolean("mushoku.healing.reopen");
    private static final Path REPORT = Path.of(System.getProperty("mushoku.healing.report"));
    private static boolean started, queued;
    private static int ticks, age;
    private static volatile String result;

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
        if (!started || queued || mc.player == null || mc.screen != null || mc.getOverlay() != null || ++age < 90) return;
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
                if (!p.gameMode.destroyBlock(root)) throw new AssertionError("Cannot fell tree");
                var states = TreeHistory.get(level, root);
                if (states == null || states.values().stream().noneMatch(s -> s.is(BlockTags.LEAVES)))
                    throw new AssertionError("No worldgen provenance at " + root);
                Files.writeString(REPORT.resolveSibling("tree.txt"), root.asLong() + " " + states.size());
                result = "PASS natural " + states.get(root) + " " + root + " size=" + states.size();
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
        if (!level.isEmptyBlock(root) || states == null || states.size() != Integer.parseInt(args[1]))
            throw new AssertionError("Lost natural cut on disk");
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(root), Direction.UP, root.below(), false);
        if (!GrownTrees.restore(p, hit) || level.getBlockState(root) != states.get(root))
            throw new AssertionError("Natural restoration or surviving provenance lost");
        if (!p.gameMode.destroyBlock(root.above()) || TreeHistory.get(level, root) == null)
            throw new AssertionError("Missing second cut");
        result = "PASS reloaded and restored " + states.size() + " tree blocks, second cut recorded";
    }
}
