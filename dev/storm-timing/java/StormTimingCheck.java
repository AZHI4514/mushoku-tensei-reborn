package com.azhi.mushoku.dev;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.vfx.ClientStorm;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
import com.azhi.mushoku.magic.runtime.StormStrikes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Verify fresh draw passes in each window, not cumulative peaks from earlier in the storm. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class StormTimingCheck {
    private record Pair(UUID storm, UUID lightning, long start) {}
    private record Window(int tick, int clouds, int remnants, int decals, int strikes) {}
    // Lightning fades from S+80 to S+140. Only its decal remains until S+300.
    // The larger storm keeps raining until S+960 and its own decal ends at S+1280.
    private static final List<Window> WINDOWS = List.of(
            new Window(80, 2, 0, 1, 1), new Window(93, 2, 0, 1, 1),
            new Window(106, 2, 0, 1, 1), new Window(121, 2, 0, 1, 1),
            new Window(142, 1, 1, 1, 1), new Window(310, 1, 0, 0, 1),
            new Window(760, 1, 0, 1, 2), new Window(1050, 0, 1, 1, 2),
            new Window(1300, 0, 0, 0, 2));
    private static final Path REPORT = Path.of(System.getProperty("mushoku.storm-timing.report"));
    private static final List<String> LOG = new ArrayList<>();
    private static final List<StormStrikes> HITS = new ArrayList<>();
    private static volatile Pair pair;
    private static boolean started, requested, sampling, done;
    private static int ticks, index;

    private static void finish(String result) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("windows.log"), LOG);
        Files.writeString(REPORT, result);
        Minecraft.getInstance().stop();
    }

    @SubscribeEvent public static void hit(StormStrikes.Received event) {
        HITS.add(event.batch);
        LOG.add(event.batch.toString());
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (done) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 3000) {
            finish("FAIL timed out at window " + index);
            return;
        }
        if (mc.getOverlay() != null) return;
        if (!started && mc.screen instanceof TitleScreen title) {
            started = true;
            var settings = new LevelSettings("StormTiming", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("StormTiming", settings, new WorldOptions(4514L, false, false),
                    r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || requested || mc.player == null || mc.screen != null || !mc.player.onGround()) return;
        requested = true;
        mc.setWindowActive(true);
        mc.options.hideGui = true;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            // A flat world's ground is far below the deck. Frame the actual Lightning core.
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.connection.teleport(player.getX(), 158, player.getZ(), -18, -13);
            var point = player.position().add(0, 0, 42);
            var storm = CumulonimbusEntity.summon(player, point.add(-14, 0, 0), 4513);
            var lightning = CumulonimbusEntity.summonLightning(player, point.add(14, 0, 0), 4514);
            pair = new Pair(storm.getUUID(), lightning.getUUID(), player.level().getGameTime());
        });
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done || pair == null || mc.level == null) return;
        var w = WINDOWS.get(index);
        long age = mc.level.getGameTime() - pair.start();
        if (age < w.tick()) return;
        if (!sampling) {
            ClientStorm.resetMetrics();
            sampling = true;
            return;
        }
        if (age < w.tick() + 4) return;
        String metrics = ClientStorm.metrics();
        LOG.add("S+" + age + " " + metrics);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling("storm-" + age + ".png"));
        }
        if (age > w.tick() + (w.tick() < 140 ? 10 : 24) || HITS.size() != w.strikes()
                || !metrics.startsWith("storms=" + w.clouds() + " remnants=" + w.remnants()
                    + " volumePassPeak=" + w.clouds() + " weatherPassPeak=" + w.clouds()
                    + " gustPassPeak=" + w.clouds() + " scorchPassPeak=" + w.decals() + " ")) {
            finish("FAIL S+" + age + " expected " + w + " hits=" + HITS.size() + " " + metrics);
            return;
        }
        sampling = false;
        if (++index < WINDOWS.size()) return;
        for (var hit : HITS) {
            UUID expected = hit.age() == 80 ? pair.lightning() : hit.age() == 560 ? pair.storm() : null;
            if (!hit.cloud().equals(expected) || hit.strikes().size() != 1 || hit.strikes().getFirst().index() != 0) {
                finish("FAIL unexpected strike " + hit);
                return;
            }
        }
        finish("PASS two single strikes, " + WINDOWS.size() + " cloud, rain, gust and decal windows through tick " + age);
    }
}
