package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

/** Actual R binding, client/server collision and two JVM lifetimes in a disposable world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ConfinementCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.confinement.report"));
    private static final boolean REOPEN = Boolean.getBoolean("mushoku.confinement.reopen");
    private static final boolean RECORD = Boolean.getBoolean("mushoku.confinement.record");
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();
    private static boolean started, done, pending;
    private static volatile boolean ready, verified;
    private static int ticks, world, recorded;
    private static Vec3 center;
    private static float pitch = 6;

    private static void setup(ServerPlayer p) throws Exception {
        var level = p.serverLevel();
        var data = ConfinementData.get(level);
        if (REOPEN) {
            if (data.all().size() != 1) throw new AssertionError("Missing or duplicate saved seal");
            var seal = data.all().iterator().next();
            if (!seal.toString().equals(Files.readString(REPORT.resolveSibling("sealed.txt"))))
                throw new AssertionError("Seal changed during restart");
            center = seal.origin();
            PlayerMana.fill(p);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                    .withMastery(Spell.School.BARRIER, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        } else {
            level.setDayTime(13100);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            center = Vec3.atBottomCenterOf(p.blockPosition().offset(0, 0, 10));
            var sheep = EntityType.SHEEP.create(level);
            sheep.setPos(center);
            sheep.setNoAi(true);
            sheep.setPersistenceRequired();
            level.addFreshEntity(sheep);
            SpellCommands.grant(p, SpellData.catalog().find(Spell.CONFINEMENT));
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                    .withMastery(Spell.School.BARRIER, new ChantMastery(THRESHOLD, THRESHOLD, 0)));
        }
        PlayerSpells.sync(p);
        p.connection.teleport(center.x, center.y, center.z - 10, 0, pitch);
        ready = true;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (ERROR.get() != null || ++ticks > 2400) {
            finish(mc, "FAIL " + (ERROR.get() == null ? "timeout" : ERROR.get()));
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            if (REOPEN) mc.createWorldOpenFlows().openWorld("Confinement", () -> mc.setScreen(title));
            else {
                var settings = new LevelSettings("Confinement", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("Confinement", settings, new WorldOptions(235711L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), title);
            }
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (!pending && mc.player.onGround()) {
            pending = true;
            server.execute(() -> {
                try { setup(server.getPlayerList().getPlayer(id)); }
                catch (Throwable error) { ERROR.set(error); }
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        world++;
        mc.player.setXRot(pitch);
        mc.player.setYRot(0);
        if (!REOPEN) {
            if (world == 25 || world == 94) press(true);
            if (world == 62 || world == 350) press(false);
            if (world == 170) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (world == 245) mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (world == 351) {
                mc.options.hideGui = true;
                pitch = -2;
            }
            if (world == 388) {
                pitch = 42;
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    var data = ConfinementData.get(p.serverLevel());
                    if (data.all().size() != 1 || p.getData(PlayerMana.MANA) != 0) {
                        ERROR.set(new AssertionError("Failed cast or payment, count=" + data.all().size()));
                        return;
                    }
                    var view = data.all().iterator().next();
                    try { Files.writeString(REPORT.resolveSibling("sealed.txt"), view.toString()); }
                    catch (Exception e) { ERROR.set(e); }
                    p.serverLevel().setBlockAndUpdate(BlockPos.containing(center.add(0, 8, -8)), Blocks.STONE.defaultBlockState());
                    p.connection.teleport(center.x, center.y + 9, center.z - 8, 0, 42);
                    verified = view.origin().distanceTo(center) < .01 && view.owner().equals(id);
                });
            }
            if (world == 443) {
                pitch = 88;
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.connection.teleport(center.x, center.y + 10, center.z - .3, 0, 88);
                });
            }
            if (world == 499) {
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.connection.teleport(center.x, center.y, center.z - 10, 0, 6);
                    p.setGameMode(GameType.SURVIVAL);
                });
                pitch = 6;
            }
            if (world >= 515) {
                boolean ok = verified && CAPTURES.containsAll(Set.of("before", "cancel", "first", "third", "closing",
                        "sealed", "high", "overhead"));
                finish(mc, ok ? "PASS one paid seal" : "FAIL missing samples or wrong origin");
            }
        } else {
            if (world == 31) mc.options.keyUp.setDown(true);
            if (world == 86) {
                mc.options.keyUp.setDown(false);
                double z = center.z - mc.player.getZ();
                if (z < 4 || z > 4.8) ERROR.set(new AssertionError("Client walked through reloaded wall " + z));
            }
            if (world == 92) server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                double z = center.z - p.getZ();
                if (z < 4 || z > 4.8) ERROR.set(new AssertionError("Server walk " + z));
                p.connection.teleport(center.x + 1.5, center.y, center.z - 1, 0, 0);
            });
            if (world == 108) mc.options.keyUp.setDown(true);
            if (world == 151) {
                mc.options.keyUp.setDown(false);
                double z = mc.player.getZ() - center.z;
                if (z < 2.5 || z > 4) ERROR.set(new AssertionError("Client escaped from inside " + z));
                mc.player.setYRot(180);
            }
            if (world == 166) press(true);
            if (world == 191) press(false);
            if (world == 207) mc.options.keyUp.setDown(true);
            if (world == 231) {
                mc.options.keyUp.setDown(false);
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    verified = ConfinementData.get(p.serverLevel()).all().isEmpty()
                            && p.getData(PlayerMana.MANA) == 0 && p.getZ() > center.z + 5;
                });
            }
            if (world >= 239) finish(mc, verified && CAPTURES.containsAll(Set.of("reload", "inside", "free"))
                    ? "PASS disk reload, blocked both ways, opened inside and walked out" : "FAIL open or walk");
        }
    }

    private static void press(boolean down) {
        var key = InputConstants.getKey("key.keyboard.r");
        KeyMapping.set(key, down);
        if (down) KeyMapping.click(key);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || done || world < 4 || mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        String label = null;
        if (REOPEN) {
            if (world >= 20 && world < 30) label = "reload";
            if (world >= 100 && world < 108) label = "inside";
            if (world >= 198 && world < 207) label = "free";
        } else {
            if (world >= 14 && world < 22) label = "before";
            if (world >= 74 && world < 92 && progress < 0) label = "cancel";
            if (world >= 151 && world < 164 && progress > .15) label = "first";
            if (world >= 215 && world < 240 && progress > .4) label = "third";
            if (progress > .86 && progress < .99) label = "closing";
            if (world >= 368 && world < 383) label = "sealed";
            if (world >= 411 && world < 440) label = "high";
            if (world >= 470 && world < 490) label = "overhead";
        }
        boolean still = label != null && CAPTURES.add(label);
        boolean record = !REOPEN && RECORD && world > recorded && world >= 94 && world < 496;
        if (record || still) {
            var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            int at = world;
            String name = label;
            if (record) recorded = at;
            WRITER.execute(() -> {
                try (frame) {
                    if (still) frame.writeToFile(REPORT.resolveSibling(name + ".png"));
                    if (record) frame.writeToFile(REPORT.resolveSibling("tick-" + at + ".png"));
                } catch (Throwable e) { ERROR.set(e); }
            });
        }
        SAMPLES.add(world + " " + progress + " " + mc.player.position().subtract(center) + " " + mc.options.getCameraType());
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null) status = "FAIL " + ERROR.get();
        Files.write(REPORT.resolveSibling(REOPEN ? "reopened.tsv" : "samples.tsv"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + SAMPLES.size() + " views=" + CAPTURES);
        mc.stop();
    }
}
