package com.azhi.mushoku.client;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.ChantPackets;
import com.azhi.mushoku.magic.runtime.PlayerSpells;
import com.azhi.mushoku.magic.runtime.SpellData;
import com.azhi.mushoku.magic.runtime.SpellUiPackets;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Real R casts plus a simulated remote caster in a disposable integrated world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ChantWorldCheck {
    private static final boolean NARROW = Boolean.getBoolean("mushoku.chantWorld.narrow");
    private static final Path REPORT = Path.of(System.getProperty("mushoku.chantWorld.report"));
    private static final Set<String> views = new HashSet<>();
    private static final ArrayList<String> samples = new ArrayList<>();
    private static final AtomicReference<Throwable> error = new AtomicReference<>();
    private static final java.util.concurrent.ExecutorService writer = Executors.newFixedThreadPool(2);
    private static volatile boolean ready;
    private static boolean started, done;
    private static BlockPos base;
    private static RemotePlayer other;
    private static int ticks, t, phrases;
    private static Vector first, second, remote;
    private static double startZ;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(t + " " + message);
    }

    private static void scripts(Minecraft mc) {
        for (var spell : SpellData.catalog().all()) {
            if (!spell.activation().equals("chant")) continue;
            for (var mode : ChantMode.values()) {
                var text = ChantResources.lookup(ResourceLocation.parse(spell.id()), mode);
                check((text == null) == (mode == ChantMode.SILENT), spell.id() + " " + mode);
                if (text == null) continue;
                double rate = (double) mode.timing(spell).chantTicks() / text.lines().getLast().end();
                for (var line : text.lines()) {
                    var verse = ChantVerse.spawn(line, (line.end() - line.start()) * rate, -1, 0, mc.font::width,
                            new Vector(0, 0, 2), new Vector(-1, 0, 0), 1);
                    var en = new StringBuilder();
                    var zh = new StringBuilder();
                    double lastEn = -1, lastZh = -1;
                    for (var glyph : verse.glyphs()) {
                        if (glyph.value().equals("◇")) continue;
                        boolean english = glyph.y() > 0;
                        check(verse.visible(glyph, .61) && glyph.at() > (english ? lastEn : lastZh), spell.id());
                        if (english) lastEn = glyph.at(); else lastZh = glyph.at();
                        (english ? en : zh).append(glyph.value());
                    }
                    check(en.toString().equals((line.lead() + line.stress() + line.tail()).replace(" ", ""))
                            && zh.toString().equals(line.zh()), spell.id() + " " + line);
                    phrases++;
                }
            }
        }
        check(phrases > 0, "no loaded chants");
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2400 || error.get() != null) {
            finish(mc, "FAIL timeout or " + error.get());
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Chants", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Chants", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            if (!NARROW) scripts(mc);
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                var level = player.serverLevel();
                level.setDayTime(13400);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                player.setData(PlayerSpells.KNOWN, SpellProgress.LEGACY);
                PacketDistributor.sendToPlayer(player, new SpellUiPackets.View(
                        SpellView.of(SpellData.catalog(), SpellProgress.LEGACY)));
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        t++;
        mc.player.setXRot(0);
        mc.player.setYRot(t >= 100 && t < 106 ? 180 : 0);
        var r = InputConstants.getKey("key.keyboard.r");
        if (t == 24 || t == 144) {
            KeyMapping.set(r, true);
            KeyMapping.click(r);
        }
        if (t == 129 || t == 151) KeyMapping.set(r, false);
        if (NARROW && t == 45) {
            finish(mc, views.contains("fits") ? "PASS narrow" : "FAIL missing a complete line within the viewport");
            return;
        }
        mc.options.keyDown.setDown(t >= 45 && t < 52);
        if (t == 69) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 77) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (t == 86) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (t == 172) {
            other = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "Casting"));
            other.moveTo(mc.player.getX(), mc.player.getY(), mc.player.getZ() + 4, 0, 0);
            mc.level.addEntity(other);
        }
        if (t == 185) other.moveTo(other.getX() + 4, other.getY(), other.getZ(), 90, 0);
        if (t == 172 || t == 185) {
            var packet = new ChantPackets.State(other.getId(), ChantPackets.Phase.CHANTING,
                    ResourceLocation.parse(Spell.WATER), ResourceLocation.parse(Spell.WATER_EFFECT), 40, t == 172 ? 34 : 21,
                    new ChantPlan(Spell.Rank.BEGINNER, ChantMode.SHORTENED, false, false));
            server.execute(() -> PacketDistributor.sendToPlayer(server.getPlayerList().getPlayer(id), packet));
        }
        if (t == 194 || t == 201) {
            for (int x = -2; x <= 2; x++) for (int y = 0; y < 4; y++)
                mc.level.setBlock(mc.player.blockPosition().offset(x, y, 2),
                        (t == 194 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
        }
        if (t == 208) mc.level.removeEntity(other.getId(), Entity.RemovalReason.DISCARDED);
        if (t == 218) {
            var required = new HashSet<>(Set.of("typing", "still", "walk", "overlap", "back", "front", "turned",
                    "return", "restart", "cancel", "clear", "observer", "moved", "wall", "uncovered", "removed"));
            required.removeAll(views);
            finish(mc, required.isEmpty() ? "PASS" : "FAIL missing " + required);
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (done || t < 20 || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var player = other == null ? mc.player : other;
        var reading = ClientChant.reading(player, partial);
        int count = ChantOverlay.groups();
        String view = "-";
        String detail = "-";
        if (reading != null) {
            var beat = reading.frame().current();
            var track = ClientChant.verses(player);
            var verse = track.current(beat.index(), () -> { throw new AssertionError("no world verse at " + t); });
            var origin = verse.origin();
            long visible = verse.glyphs().stream().filter(g -> verse.visible(g, beat.fraction())).count();
            float y = verse.offsetY(verse.glyphs().getFirst(), beat.fraction(), reading.age());
            detail = beat.index() + " " + visible + " " + y + " " + origin + " " + reading.released();
            if (t < 60 && beat.index() == 0) {
                if (first == null) { first = origin; startZ = player.getZ(); }
                check(first.equals(origin), "line moved during walk or timer refresh");
                if (count == 1 && visible < verse.glyphs().size() && t >= 28) view = "typing";
                if (count == 1 && visible == verse.glyphs().size() && t < 45) {
                    // Yaw zero, no bob. Project the first character's left edge into the viewport.
                    double left = origin.x() - player.getX() - verse.glyphs().getFirst().x() * verse.scale();
                    double edge = left * mc.gameRenderer.getProjectionMatrix(mc.options.fov().get()).m00() / (origin.z() - startZ);
                    detail += " edge=" + edge;
                    view = edge > .95 ? "clipped" : NARROW ? "fits" : "still";
                }
                if (count == 1 && startZ - player.getZ() > .7) view = "walk";
            }
            if (beat.index() == 1) {
                if (second == null) second = origin;
                check(second.equals(origin), "F5 moved line");
                if (count == 2 && track.previous().origin().equals(first) && first.z() - origin.z() > .7) view = "overlap";
                if (count == 1 && t >= 70 && t <= 76) view = "back";
                if (count == 1 && t >= 79 && t <= 85) view = "front";
            }
            if (beat.index() == 2 && count == 0 && t >= 101 && t < 106) view = "turned";
            if (beat.index() == 2 && count == 1 && t >= 108 && t < 120) view = "return";
            if (t >= 145 && t <= 150 && count == 1 && !origin.equals(first)) view = "restart";
            if (t >= 151 && reading.released() > 0 && count == 1 && visible < verse.glyphs().size()) view = "cancel";
            if (other != null) {
                if (remote == null) remote = origin;
                check(remote.equals(origin), "remote movement or refresh relocated the text");
                if (t < 185 && count == 1) view = "observer";
                if (t >= 187 && t < 194 && count == 1) view = "moved";
                if (t >= 195 && t < 201 && count == 0) view = "wall";
                if (t >= 202 && t < 208 && count == 1) view = "uncovered";
            }
        } else if (count == 0) {
            if (t >= 165 && t < 172) view = "clear";
            if (t >= 209) view = "removed";
        }
        int n = samples.size();
        samples.add(n + " " + t + " " + partial + " " + view + " " + mc.options.getCameraType() + " "
                + count + " " + player.getZ() + " " + detail);
        if (views.add(view) || Boolean.getBoolean("mushoku.chantWorld.record")) {
            var image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            writer.execute(() -> {
                try (image) {
                    image.writeToFile(REPORT.resolveSibling("frame-" + n + ".png"));
                } catch (Exception e) { error.compareAndSet(null, e); }
            });
        }
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        writer.shutdown();
        if (!writer.awaitTermination(30, TimeUnit.SECONDS) || error.get() != null) result = "FAIL " + error.get();
        Files.write(REPORT.resolveSibling("samples.txt"), samples);
        Files.writeString(REPORT, result + " samples=" + samples.size() + " phrases=" + phrases + " views=" + views);
        mc.stop();
    }
}
