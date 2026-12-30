package com.azhi.mushoku.dev;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.client.ui.DevView;
import com.azhi.mushoku.client.vfx.ClientStorm;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Dev-only acceptance driver for slice 2c. Plays a step script one line at a time on the client tick:
 * waitjoin | wait N | cmd TEXT | look YAW PITCH | keydown K | keyup K | use | click TEXT | close | hud on|off
 * | snap NAME | state NAME | expectwater N | waitstorm | waitage N | waitscreen | quit. Logs to runs/capture/2c/USER-driver.log.
 */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class StormDriver {
    private static final List<String> steps = new ArrayList<>();
    private static int next, waiting;
    private static String pendingSnap;
    private static boolean loaded;
    private static long lastBorn = Long.MIN_VALUE;
    private static String lastChat = "";
    private static boolean locating;
    private static Path log;

    private StormDriver() {}

    private static void load() {
        if (loaded) return;
        loaded = true;
        String script = System.getProperty("mushoku.storm2c.script");
        if (script == null) return;
        try {
            for (String line : Files.readAllLines(Path.of(script), StandardCharsets.UTF_8))
                if (!line.isBlank() && !line.startsWith("#")) steps.add(line.trim());
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    private static void log(String text) {
        var mc = Minecraft.getInstance();
        if (log == null) {
            String user = mc.getUser().getName();
            log = Path.of(System.getProperty("mushoku.storm2c.out", "capture")).resolve(user + "-driver.log");
            try { Files.createDirectories(log.getParent()); } catch (IOException ignored) {}
        }
        try {
            Files.writeString(log, Instant.now() + " " + text + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {}
    }

    private static CumulonimbusEntity newestStorm() {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        CumulonimbusEntity newest = null;
        for (var e : level.entitiesForRendering())
            if (e instanceof CumulonimbusEntity s && (newest == null || s.ageTicks() < newest.ageTicks())) newest = s;
        return newest;
    }

    private static String allStorms() {
        var level = Minecraft.getInstance().level;
        if (level == null) return "[]";
        var out = new ArrayList<String>();
        for (var e : level.entitiesForRendering())
            if (e instanceof CumulonimbusEntity s) out.add(s.getUUID().toString().substring(0, 8) + "@" + s.ageTicks() + "/retired=" + s.retiredAt());
        return out.toString();
    }

    private static String state() {
        var mc = Minecraft.getInstance();
        var view = DevView.view();
        var storm = newestStorm();
        return "screen=" + (mc.screen == null ? "world" : mc.screen.getClass().getSimpleName())
                + " mana=" + ClientMana.current() + " cap=" + ClientMana.cap()
                + " view=" + (view == null ? "null" : view.entries() + " water=" + view.practice(com.azhi.mushoku.magic.core.Spell.School.WATER)
                + " selected=" + view.selected())
                + " storm=" + (storm == null ? "none" : storm.getUUID() + "@" + storm.ageTicks() + " retired=" + storm.retiredAt())
                + " storms=" + allStorms()
                + " pos=" + (mc.player == null ? "-" : mc.player.blockPosition()) + " " + ClientStorm.metrics()
                + " widgets=" + (mc.screen == null ? "[]" : mc.screen.children().stream()
                .filter(w -> w instanceof AbstractWidget).map(w -> ((AbstractWidget) w).getMessage().getString() + "/" + ((AbstractWidget) w).active).toList());
    }

    @SubscribeEvent public static void chat(ClientChatReceivedEvent event) {
        lastChat = event.getMessage().getString();
        log("CHAT " + lastChat);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        load();
        var mc = Minecraft.getInstance();
        if (next >= steps.size() || pendingSnap != null) return;
        if (waiting > 0) { waiting--; return; }
        String step = steps.get(next);
        String[] parts = step.split(" ", 2);
        String arg = parts.length > 1 ? parts[1] : "";
        switch (parts[0]) {
            case "waitjoin" -> { if (mc.player == null || ClientMana.current().isEmpty() || DevView.view() == null) return; }
            case "wait" -> waiting = Integer.parseInt(arg);
            case "cmd" -> mc.player.connection.sendCommand(arg);
            case "addstorm" -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                    new com.azhi.mushoku.magic.runtime.SpellUiPackets.EditBar(
                            net.minecraft.resources.ResourceLocation.parse(com.azhi.mushoku.magic.core.Spell.STORM), true));
            case "look" -> {
                String[] a = arg.split(" ");
                mc.player.setYRot(Float.parseFloat(a[0]));
                mc.player.setXRot(Float.parseFloat(a[1]));
                mc.player.yRotO = mc.player.getYRot();
                mc.player.xRotO = mc.player.getXRot();
            }
            case "keydown" -> {
                var key = InputConstants.getKey("key.keyboard." + arg);
                KeyMapping.set(key, true);
                KeyMapping.click(key);
            }
            case "keyup" -> KeyMapping.set(InputConstants.getKey("key.keyboard." + arg), false);
            case "use" -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            case "click" -> {
                if (mc.screen == null) return;
                var target = mc.screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().contains(arg))
                        .map(w -> (Button) w).findFirst();
                if (target.isEmpty()) return;
                target.get().onPress();
            }
            case "close" -> { if (mc.screen != null) mc.screen.onClose(); }
            case "hud" -> mc.options.hideGui = arg.equals("off");
            case "view" -> mc.options.setCameraType(net.minecraft.client.CameraType.valueOf(arg));
            case "hand" -> mc.options.mainHand().set(net.minecraft.world.entity.HumanoidArm.valueOf(arg));
            case "gui" -> {
                mc.options.guiScale().set(Integer.parseInt(arg));
                mc.resizeDisplay();
            }
            case "waitwater" -> {
                if (mc.level.players().stream().noneMatch(p -> p != mc.player
                        && com.azhi.mushoku.client.ClientChant.waterProgress(p, 0) >= 0)) return;
            }
            case "snap" -> pendingSnap = arg;
            case "state" -> log("STATE " + arg + " " + state());
            case "expectwater" -> {
                var view = DevView.view();
                if (view == null || view.practice(Spell.School.WATER).mastery().full() != Long.parseLong(arg)
                        || ClientMana.current().orElse(-1) != 0) {
                    log("FAIL expected " + arg + " full water casts and an empty pool: " + state());
                    throw new AssertionError("Water practice did not finish. See " + log);
                }
            }
            case "waitstorm" -> { if (newestStorm() == null) return; }
            case "waitage" -> {
                // Ages past the entity's removal are followed on the client clock from the last storm seen.
                var storm = newestStorm();
                if (storm != null) { lastBorn = mc.level.getGameTime() - storm.ageTicks(); }
                if (lastBorn == Long.MIN_VALUE || mc.level.getGameTime() - lastBorn < Integer.parseInt(arg)) return;
            }
            case "locatetp" -> {
                // locatetp BIOME Y : find the nearest biome and teleport above it.
                String[] a = arg.split(" ");
                if (!locating) {
                    lastChat = "";
                    mc.player.connection.sendCommand("locate biome " + a[0]);
                    locating = true;
                    return;
                }
                var m = java.util.regex.Pattern.compile("\\[(-?\\d+), [^,]+, (-?\\d+)\\]").matcher(lastChat);
                if (!m.find()) return;
                locating = false;
                mc.player.connection.sendCommand("tp @s " + m.group(1) + " " + a[1] + " " + m.group(2));
            }
            case "ground" -> {
                // ground DX DZ DY : teleport to the surface at this offset, DY blocks above it.
                String[] a = arg.split(" ");
                int x = (int) Math.floor(mc.player.getX() + Double.parseDouble(a[0]));
                int z = (int) Math.floor(mc.player.getZ() + Double.parseDouble(a[1]));
                int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
                mc.player.connection.sendCommand("tp @s " + (x + 0.5) + " " + (y + Double.parseDouble(a[2])) + " " + (z + 0.5));
            }
            case "waitstormchant" -> {
                boolean seen = false;
                for (var p : mc.level.players())
                    if (p != mc.player && com.azhi.mushoku.client.ClientChant.stormProgress(p, 0) >= 0) seen = true;
                if (!seen) return;
            }
            case "waitplayer" -> {
                if (mc.getConnection().getOnlinePlayers().stream().noneMatch(p -> p.getProfile().getName().equals(arg))) return;
            }
            case "waitscreen" -> { if (mc.screen == null) return; }
            case "quit" -> { log("QUIT"); mc.stop(); }
            default -> log("UNKNOWN " + step);
        }
        log("STEP " + step);
        next++;
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (pendingSnap == null) return;
        var mc = Minecraft.getInstance();
        String name = mc.getUser().getName() + "-" + pendingSnap + ".png";
        Path dir = Path.of(System.getProperty("mushoku.storm2c.out", "capture"));
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(name).toFile());
            log("SNAP " + name + " " + state());
        } catch (IOException e) {
            log("SNAP failed " + e);
        }
        pendingSnap = null;
    }
}
