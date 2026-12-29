package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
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

/** Exercise the real pairing packets, without needing a second account or an external server. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class HedgehogTracking {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.hedgehog.report"));
    private static final ArrayList<String> samples = new ArrayList<>();
    private static boolean started, done, gone, both, secondAlone;
    private static int ticks, world, missing;
    private static int firstId = -1;
    private static HedgehogField before;
    private static double startX;
    private static long rejoined = -1;

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2400) {
            finish(mc, "FAIL timeout");
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Tracking", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Tracking", settings, new WorldOptions(235711L, false, false),
                    r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        if (world == 0 && !mc.player.onGround()) return;
        mc.setWindowActive(true);
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        mc.player.setXRot(7);
        mc.player.setYRot(0);
        if (++world == 18) {
            startX = mc.player.getX();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                p.setXRot(7);
                p.setYRot(0);
                EarthHedgehogEntity.launch(p);
            });
        }
        if (world < 18) return;
        var shots = mc.level.getEntitiesOfClass(EarthHedgehogEntity.class, mc.player.getBoundingBox().inflate(48));
        var first = shots.stream().filter(s -> s.getId() == firstId).findFirst().orElse(null);
        long now = mc.level.getGameTime();
        samples.add(world + " " + now + " x=" + mc.player.getX() + " " + shots.stream()
                .map(s -> s.getId() + ":" + (s.field() == null ? "flight" : now - s.field().born())).toList());
        if (before == null && shots.size() == 1 && shots.getFirst().field() != null) {
            var shot = shots.getFirst();
            if (now - shot.field().born() < 6) return;
            firstId = shot.getId();
            before = shot.field();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                var level = p.serverLevel();
                // Drop only the tracking entry. The original server entity keeps ticking.
                level.getChunkSource().removeEntity(level.getEntity(firstId));
                p.connection.teleport(p.getX() + 3, p.getY(), p.getZ(), 0, 7);
                EarthHedgehogEntity.launch(p);
            });
        } else if (before != null && first == null && !gone) {
            if (++missing == 6) {
                gone = true;
                server.execute(() -> {
                    var level = server.overworld();
                    var shot = level.getEntity(firstId);
                    if (shot != null) level.getChunkSource().addEntity(shot);
                });
            }
        } else if (gone && first != null && first.field() != null) {
            if (!first.field().equals(before) || before.spikes().isEmpty()) {
                finish(mc, "FAIL different snapshot on re-entry");
                return;
            }
            if (rejoined < 0) rejoined = now - before.born();
            both |= shots.stream().anyMatch(s -> s != first && s.field() != null
                    && s.field().born() > before.born() && s.field().origin().distanceTo(before.origin()) > 2);
        } else if (both && first == null && shots.size() == 1) secondAlone = true;
        if (world >= 95) {
            boolean pass = rejoined >= 10 && both && secondAlone && shots.isEmpty()
                    && Math.abs(mc.player.getX() - startX - 3) < .01;
            finish(mc, (pass ? "PASS" : "FAIL") + " missing=" + missing + " rejoinedAt=" + rejoined
                    + " both=" + both + " secondAlone=" + secondAlone + " remaining=" + shots.size());
        }
    }

    private static void finish(Minecraft mc, String message) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("tracking.txt"), samples);
        Files.writeString(REPORT, message);
        mc.stop();
    }
}
