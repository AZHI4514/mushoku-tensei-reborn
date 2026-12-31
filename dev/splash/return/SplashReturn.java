package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Open a copy of a successful SplashCheck save without casting anything. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SplashReturn {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.splash.report"));
    private static boolean opened, closed, rebound;
    private static int ticks, bursts;
    private static long tracked, clientWet, clientDry, serverAtDry;
    private static volatile long serverTime, serverWet, serverDry;
    private static volatile boolean frozen;

    @SubscribeEvent public static void burst(SplashBurst.Received event) { bursts++; }

    // Sample on the server thread before the Post hook can remove and sync the attachment.
    @SubscribeEvent public static void server(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long now = player.level().getGameTime();
        if (WaterFilm.wet(player)) serverWet = now;
        else if (serverDry == 0) serverDry = now;
        if (WaterFilm.frozen(player)) frozen = true;
        serverTime = now;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (closed) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 1800) {
            Files.writeString(REPORT, "FAIL timeout at " + serverTime);
            closed = true;
            mc.stop();
            return;
        }
        if (!opened && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            opened = true;
            mc.createWorldOpenFlows().openWorld("Splash", () -> mc.setScreen(title));
            return;
        }
        if (!opened || mc.level == null || mc.screen != null || mc.player == null || mc.getOverlay() != null) return;
        mc.setWindowActive(true);
        long now = mc.level.getGameTime();
        if (tracked == 0) {
            int count = 0;
            for (var entity : mc.level.entitiesForRendering())
                if (entity.getType() == EntityType.VILLAGER && WaterFilm.wet(entity)) count++;
            if (count == 3) tracked = now;
        }
        if (WaterFilm.frozen(mc.player)) frozen = true;
        if (WaterFilm.wet(mc.player)) {
            clientWet = now;
            if (clientDry != 0) rebound = true;
        } else if (clientWet != 0 && clientDry == 0) {
            clientDry = now;
            serverAtDry = serverTime;
        }
        if (serverDry != 0 && serverTime >= serverDry + 12) {
            Files.writeString(REPORT, "PASS capture tracked=" + tracked + " serverWet=" + serverWet
                    + " serverDry=" + serverDry + " clientWet=" + clientWet + " clientDry=" + clientDry
                    + " serverAtDry=" + serverAtDry + " bursts=" + bursts + " frozen=" + frozen + " rebound=" + rebound);
            closed = true;
            mc.stop();
        }
    }
}
