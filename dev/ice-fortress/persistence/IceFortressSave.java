package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Close a live pair of overlapping walls, then check ownership before the player rejoins. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IceFortressSave {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.iceFortress.report"));
    private static final Path SAMPLE = REPORT.resolveSibling("walls.txt");
    private static final boolean REOPEN = REPORT.endsWith("reopened.txt");
    private static boolean started, done, restored, firstGone;
    private static int ticks;
    private static volatile BlockPos first;
    private static long start = -1, loaded;
    private static volatile String result;

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (done) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 2300) result = "FAIL timeout";
        if (result != null && (result.startsWith("FAIL") || mc.player != null)) {
            done = true;
            Files.writeString(REPORT, result);
            mc.stop();
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            if (REOPEN) {
                var lines = Files.readAllLines(SAMPLE);
                start = Long.parseLong(lines.get(1));
                first = BlockPos.of(Long.parseLong(lines.getFirst()));
                mc.createWorldOpenFlows().openWorld("WallSave", () -> mc.setScreen(title));
            } else {
                var settings = new LevelSettings("WallSave", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("WallSave", settings, new WorldOptions(8135L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), title);
            }
        }
        if (started && !REOPEN && first == null && mc.player != null && mc.player.onGround())
            first = mc.player.blockPosition().south(8);
    }

    private static boolean cast(ServerLevel level, BlockPos target) {
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SaveCheck"));
        p.setPos(Vec3.atBottomCenterOf(target.north(6)));
        p.setYRot(0);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 6)));
        return IceFortressCast.activate(p);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void level(LevelTickEvent.Post event) throws Exception {
        if (first == null || result != null || !(event.getLevel() instanceof ServerLevel level)
                || level != level.getServer().overworld()) return;
        var next = first.east(5);
        var common = first.east(3);
        var control = first.west(3);
        var patch = first.above(2);
        var data = IceFortressData.get(level);
        long now = level.getGameTime();
        if (!REOPEN) {
            if (start == -1) {
                start = now;
                level.setBlockAndUpdate(control, Blocks.ICE.defaultBlockState());
                if (!cast(level, first)) result = "FAIL first placement";
                level.removeBlock(patch, false);
                level.setBlockAndUpdate(patch, Blocks.ICE.defaultBlockState());
            }
            if (now == start + 60 && !cast(level, next)) result = "FAIL second placement";
            if (now == start + 80) {
                Files.write(SAMPLE, List.of(Long.toString(first.asLong()), Long.toString(start)));
                result = data.owns(first) && data.owns(common) && data.owns(next)
                        && !data.owns(control) && !data.owns(patch) ? "PASS closed live pair at " + now : "FAIL save setup";
            }
            return;
        }
        if (!restored) {
            loaded = now;
            if (now >= start + 480 || !data.owns(first) || !data.owns(common) || !data.owns(next)
                    || data.owns(control) || data.owns(patch)) {
                result = "FAIL missing live leases on first tick " + now;
                return;
            }
            restored = true;
        }
        if (now == start + 479 && (!level.getBlockState(common).is(Blocks.ICE)
                || !level.getBlockState(first).is(Blocks.ICE))) result = "FAIL early first expiry";
        if (now == start + 480) {
            firstGone = level.isEmptyBlock(first) && level.isEmptyBlock(common)
                    && level.getBlockState(next).is(Blocks.ICE) && data.owns(next);
            if (!firstGone) result = "FAIL overlapping cells changed owner";
        }
        if (now == start + 539 && !level.getBlockState(next).is(Blocks.ICE)) result = "FAIL early second expiry";
        if (now == start + 540) result = firstGone && level.isEmptyBlock(next) && !data.owns(next)
                && level.getBlockState(control).is(Blocks.ICE) && level.getBlockState(patch).is(Blocks.ICE)
                ? "PASS restored at " + loaded + ", independent expiry " + (now - 60) + "/" + now
                        + ", natural and replaced ice intact" : "FAIL second expiry or controls";
    }
}
