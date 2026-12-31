package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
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
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

/** Script the real key binding and survival launches in a fresh, disposable flat world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class WindBlastCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.windBlast.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static final ArrayList<String> FAILURES = new ArrayList<>();
    private static final boolean FOLLOW_UP = Boolean.getBoolean("mushoku.windBlast.followUp");
    private static final ArrayList<Double> LAUNCHES = new ArrayList<>();
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, release, frame, observed;
    // Only touched on the integrated server thread. Travel the fake player with vanilla physics.
    private static FakePlayer runner;
    private static int steps;
    private static volatile double crossing;

    @SubscribeEvent public static void travel(ServerTickEvent.Post event) {
        if (runner == null || steps <= 0) return;
        runner.travel(Vec3.ZERO);
        crossing = runner.getX() - (base.getX() - 3.5);
        if (--steps == 0) {
            runner.serverLevel().removePlayerImmediately(runner, Entity.RemovalReason.DISCARDED);
            runner = null;
        }
    }
    private static BlockPos base;
    private static double peak, dash;
    private static float lowerHealth, rescueHealth;
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();

    @SubscribeEvent public static void gust(WindGust.Received event) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        if (event.gust.caster() != player.getId()) {
            if (world > 688 && event.gust.axis().x > .999) observed = world;
            return;
        }
        boolean up = world >= 310 && world < 410 || world >= 480;
        require(up ? event.gust.axis().y > .999 : event.gust.axis().z > .999,
                "Wrong release direction at " + world + " " + event.gust.axis());
        LAUNCHES.add(event.gust.centre().y - player.getBbHeight() * .5 - base.getY());
        release = world;
    }

    private static void require(boolean pass, String detail) {
        if (!pass) FAILURES.add(detail);
    }

    private static void stage(Minecraft mc, int height, ChantMastery mastery) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            var level = p.serverLevel();
            if (height > 0) level.setBlockAndUpdate(base.above(height - 1), Blocks.STONE.defaultBlockState());
            p.connection.teleport(base.getX() + .5, base.getY() + height, base.getZ() + .5, 0, 0);
            p.setHealth(20);
            p.resetFallDistance();
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WIND, mastery));
            PlayerSpells.sync(p);
        });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2700) {
            finish(mc, "FAIL timed out");
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("WindBlast", GameType.SURVIVAL, false, Difficulty.NORMAL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("WindBlast", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            var id = mc.player.getUUID();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                var level = player.serverLevel();
                level.setDayTime(13700);
                for (var rule : java.util.List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_DOMOBSPAWNING,
                        GameRules.RULE_NATURAL_REGENERATION)) level.getGameRules().getRule(rule).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.WIND_BLAST));
                for (int x = -10; x <= 10; x++) for (int y = 0; y < 9; y++)
                    level.setBlockAndUpdate(base.offset(x, y, 16), (x % 4 == 0
                            ? Blocks.POLISHED_DEEPSLATE : Blocks.STONE_BRICKS).defaultBlockState());
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        world++;
        if (FOLLOW_UP && world == 20) world = 555;
        var p = mc.player;
        // Turn back to level before each teleport, so the next upward turn reaches the server.
        p.setXRot(world >= 359 && world < 383 || world >= 480 && world < 520
                || world >= 570 && world < 645 ? -90 : 0);
        p.setYRot(world > 382 && world < 420 ? -70 : 0);
        var key = InputConstants.getKey("key.keyboard.r");
        var silent = new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD);
        switch (world) {
            case 20, 108, 310, 432, 488, 580, 614 -> {
                KeyMapping.set(key, true);
                KeyMapping.click(key);
            }
            case 77, 281, 381, 446, 504, 595, 628 -> KeyMapping.set(key, false);
            case 100 -> require(p.getData(PlayerMana.MANA) == 100 && LAUNCHES.isEmpty(), "cancelled launch");
            case 204 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 296 -> {
                dash = p.getZ() - base.getZ() - .5;
                require(Math.abs(dash - 8) < .45 && Math.abs(p.getY() - base.getY()) < .01, "level dash " + dash);
                stage(mc, 0, new ChantMastery(THRESHOLD, THRESHOLD, 0));
            }
            case 416 -> {
                require(Math.abs(peak - 8) < .35 && p.getHealth() == 20 && p.onGround(), "vertical " + peak + " hp " + p.getHealth());
                stage(mc, 0, silent);
                server.execute(() -> {
                    for (int i = 0; i < 3; i++)
                        server.overworld().setBlockAndUpdate(base.offset(0, i, 4), Blocks.GLASS.defaultBlockState());
                });
            }
            case 462 -> {
                require(Math.abs(p.getZ() - base.getZ() - 3.7) < .03
                        && mc.level.getBlockState(base.offset(0, 1, 4)).is(Blocks.GLASS), "wall " + p.position());
                stage(mc, 6, silent);
            }
            case 503, 596 -> {
                int platform = world == 503 ? 5 : 15;
                server.execute(() -> server.overworld().removeBlock(base.above(platform), false));
            }
            case 555 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                if (!FOLLOW_UP) {
                    lowerHealth = p.getHealth();
                    require(p.onGround() && lowerHealth == 17, "6-block drop hp " + lowerHealth);
                }
                stage(mc, 16, silent);
            }
            case 636 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 688 -> {
                rescueHealth = p.getHealth();
                int casts = FOLLOW_UP ? 2 : 6;
                require(LAUNCHES.size() == casts && p.onGround() && p.getData(PlayerMana.MANA) == 100 - casts * 12, "missing cast or landing");
                if (LAUNCHES.size() == casts) {
                    require(Math.abs(LAUNCHES.get(casts - 2) - 16) < .01, "missing high platform");
                    double last = LAUNCHES.getLast();
                    require(last > 4 && last < 15 && rescueHealth == 20 - Math.ceil(last - 3), "rescue " + last + " hp " + rescueHealth);
                }
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = true;
                var id = p.getUUID();
                server.execute(() -> {
                    var viewer = server.getPlayerList().getPlayer(id);
                    var level = viewer.serverLevel();
                    viewer.connection.teleport(base.getX() + .5, base.getY(), base.getZ() - 11.5, 0, 0);
                    runner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crosswind"));
                    runner.setPos(base.getX() - 3.5, base.getY(), base.getZ() - 3.5);
                    runner.setYRot(-90);
                    runner.setYHeadRot(-90);
                    runner.setOnGround(true);
                    viewer.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(java.util.List.of(runner)));
                    level.addNewPlayer(runner);
                });
            }
            case 714 -> server.execute(() -> {
                WindBlastCast.activate(runner);
                steps = 28;
            });
            case 768 -> {
                require(observed > 0 && Math.abs(crossing - 8) < .5, "tracking or travel " + observed + "/" + crossing);
                finish(mc, FAILURES.isEmpty() ? "PASS survival" : "FAIL " + FAILURES);
            }
        }
        if (world > 365 && world < 416) peak = Math.max(peak, p.getY() - base.getY());
        SAMPLES.add(world + " " + (p.getZ() - base.getZ() - .5) + " " + (p.getY() - base.getY())
                + " " + p.getHealth() + " " + p.getData(PlayerMana.MANA) + " " + LAUNCHES.size());
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!ready || done || mc.player == null || mc.screen != null) return;
        String still = world >= 91 && world < 100 ? "cancelled"
                : world >= 180 && world < 200 ? "first"
                : world >= 244 && world < 260 ? "third"
                : world >= 290 && world < 295 ? "after"
                : world >= 395 && world < 400 ? "land"
                : world >= 663 && world < 676 ? "rescued" : null;
        if (world >= 588 && world < 652 && world % 3 == 0) still = "rescue-" + world;
        if (world > 704 && world < 712) still = "observer-before";
        if (world > 750 && world < 760) still = "observer-after";
        if (observed != 0 && world - observed <= 18) still = "side-" + (world - observed);
        if (still != null && !CAPTURES.add(still)) still = null;
        int step = world - release;
        if (LAUNCHES.size() > 0 && step >= 0 && step <= 12) {
            String label = "cast" + (LAUNCHES.size() + (FOLLOW_UP ? 4 : 0)) + "-" + step;
            if (CAPTURES.add(label)) still = label;
        }
        if (still == null) return;
        String file = still;
        var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        WRITER.execute(() -> {
            try (shot) {
                shot.writeToFile(REPORT.resolveSibling(file + ".png"));
            } catch (Throwable error) {
                ERROR.compareAndSet(null, error);
            }
        });
        frame++;
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + (FOLLOW_UP ? " follow-up" : " full") + " frames=" + frame
                + (FOLLOW_UP ? "" : " dash=" + dash + " rise=" + peak + " lower=" + lowerHealth)
                + " launches=" + LAUNCHES + " side=" + crossing + " rescue=" + rescueHealth);
        mc.stop();
    }
}
