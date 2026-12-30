package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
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
import net.minecraft.server.level.ServerEntity;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

/** Script the real key binding and a crossing shot in a fresh, disposable flat world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IceSmashCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.iceSmash.report"));
    private static final boolean OBSERVER = Boolean.getBoolean("mushoku.iceSmash.observer");
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, frames;
    private static volatile boolean clear;
    private static BlockPos base;
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2400) {
            finish(mc, "FAIL timed out");
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("IceSmash", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("IceSmash", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(12400);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 20);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.ICE_SMASH));
                for (int x = -4; x <= 4; x++) for (int y = 0; y <= 4; y++) {
                    var wood = Math.abs(x) == 4 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS;
                    var block = x == 0 && y == 1 ? Blocks.TARGET : y == 4 ? Blocks.DARK_OAK_SLAB : wood;
                    level.setBlockAndUpdate(base.offset(x, y, 11), block.defaultBlockState());
                }
                for (int x : new int[]{-4, 4}) {
                    level.setBlockAndUpdate(base.offset(x, 0, 10), Blocks.STONE_BRICKS.defaultBlockState());
                    level.setBlockAndUpdate(base.offset(x, 1, 10), Blocks.LANTERN.defaultBlockState());
                }
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        mc.player.setXRot(0);
        mc.player.setYRot(0);
        world++;
        if (OBSERVER) {
            mc.options.hideGui = true;
            observer(mc);
            return;
        }
        if (world == 24 || world == 85 || world == 278 || world == 430) key(true);
        if (world == 65 || world == 198 || world == 330 || world == 446) key(false);
        if (world == 30) mc.options.keyRight.setDown(true);
        if (world == 38) mc.options.keyRight.setDown(false);
        if (world == 72) server.execute(() -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
        });
        if (world == 262 || world == 414) {
            var mastery = new ChantMastery(THRESHOLD, THRESHOLD, world == 262 ? 0 : THRESHOLD);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER, mastery));
                PlayerSpells.sync(p);
            });
        }
        if (world == 270) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (world == 320) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (world == 380) mc.options.hideGui = true;
        if (world == 386) server.execute(() -> {
            var level = server.overworld();
            var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
            other.setPos(Vec3.atBottomCenterOf(base.offset(11, 0, 4)));
            other.setYRot(90);
            other.setXRot(0);
            IceSmashEntity.launch(other);
        });
        if (world == 416) mc.options.hideGui = false;
        if (world == 503) server.execute(() -> {
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().getFirst();
            clear = level.getBlockState(base.offset(0, 1, 11)).is(Blocks.TARGET)
                    && player.getData(PlayerMana.MANA) == 8
                    && level.getEntitiesOfClass(IceSmashEntity.class, player.getBoundingBox().inflate(30)).isEmpty();
        });
        if (world == 516) {
            boolean pass = clear && CAPTURES.containsAll(Set.of("first", "third", "flight", "impact", "side",
                    "cancelled", "after", "silent", "shortened", "gather", "fade", "hold", "before"));
            finish(mc, (pass ? "PASS" : "FAIL") + " cancel, full, shortened, silent, side, 20->8 mana, clean target");
        }
    }

    // Use the vanilla stop/start tracking messages while the server keeps the same ice and clock.
    private static ServerEntity pairing;
    private static long firstImpact = -1;
    private static int firstId;
    private static IceSmashEntity firstClient;

    private static void observer(Minecraft mc) throws Exception {
        var server = mc.getSingleplayerServer();
        int t = world;
        if (t == 5 || t == 38) server.execute(() -> {
            var level = server.overworld();
            for (var pos : BlockPos.betweenClosed(base.offset(-3, 0, 5), base.offset(3, 4, 5)))
                level.setBlockAndUpdate(pos, (t == 5 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        });
        if (t == 24 || t == 36) server.execute(() -> {
            var level = server.overworld();
            var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "IceObserver"));
            other.setPos(Vec3.atBottomCenterOf(base.offset(t == 24 ? 2 : -2, 0, 6)));
            other.setYRot(0);
            other.setXRot(0);
            IceSmashEntity.launch(other);
        });
        if (t == 47 || t == 55) server.execute(() -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.serverLevel();
            if (t == 47) {
                var shot = level.getEntity(firstId);
                if (!(shot instanceof IceSmashEntity)) return;
                pairing = new ServerEntity(level, shot, 1, true, packet -> {});
                pairing.removePairing(player);
            } else if (pairing != null) pairing.addPairing(player);
        });
        if (t == 102) {
            boolean pass = CAPTURES.containsAll(Set.of("covered", "pair", "left", "rejoin", "single", "gone"));
            finish(mc, (pass ? "PASS" : "FAIL") + " observer occlusion, tracking and independent expiry");
        }
    }

    private static String observerFrame(Minecraft mc, java.util.List<IceSmashEntity> shots) {
        var first = shots.stream().filter(s -> s.getX() > base.getX() + .5 && s.impactTime() >= 0)
                .findFirst().orElse(null);
        var second = shots.stream().filter(s -> s.getX() < base.getX() + .5 && s.impactTime() >= 0)
                .findFirst().orElse(null);
        if (first != null && (Math.abs(first.getZ() - base.getZ() - 11) > .001 || first.normal().z > -.99))
            throw new AssertionError("Ice shattered on the rear wall instead of the target: " + first.position());
        if (first != null && firstImpact < 0) {
            firstImpact = first.impactTime();
            firstId = first.getId();
            firstClient = first;
        }
        long age = mc.level.getGameTime() - firstImpact;
        if (world < 38 && first != null && age >= 6 && mc.level.getBlockState(base.offset(0, 1, 5)).is(Blocks.STONE))
            return "covered";
        if (world >= 44 && world < 47 && first != null && second != null && mc.level.getGameTime() - second.impactTime() >= 3
                && mc.level.getBlockState(base.offset(0, 1, 5)).isAir()) return "pair";
        if (world >= 48 && world < 55 && first == null && second != null) return "left";
        if (world >= 56 && first != null && first != firstClient && first.impactTime() == firstImpact
                && first.getId() == firstId && first.normal().z < -.99 && second != null && age >= 27 && age <= 32)
            return "rejoin";
        if (age > 41 && first == null && second != null) return "single";
        if (world > 90 && shots.isEmpty()) return "gone";
        return null;
    }

    private static void key(boolean down) {
        var r = InputConstants.getKey("key.keyboard.r");
        KeyMapping.set(r, down);
        if (down) KeyMapping.click(r);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done || world < 5) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.iceSmashProgress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(IceSmashEntity.class, mc.player.getBoundingBox().inflate(48));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        int mana = ClientMana.current().orElse(-1);
        String picture = null;
        if (world > 12 && world < 21 && mana == 20) picture = "before";
        if (world > 52 && world < 65 && progress > .26) picture = "gather";
        if (world > 76 && world < 85 && progress < 0 && shot == null && mana == 20) picture = "cancelled";
        if (world > 145 && world < 184 && progress > .78) picture = "first";
        if (world > 246 && world < 260 && shot == null && mana == 16) picture = "after";
        if (world > 302 && world < 320 && progress > .72) picture = "third";
        if (shot != null) {
            double z = shot.getZ() - base.getZ(), x = shot.getX() - base.getX();
            if (shot.impactTime() < 0) {
                if (world < 215 && z > 3 && z < 8) picture = "flight";
                if (world > 316 && world < 345 && z > 3 && z < 10 && mana == 12) picture = "shortened";
                if (world > 386 && world < 410 && Math.abs(x - .5) < 1.6) picture = "side";
                if (world > 430 && z > 3 && z < 10 && mana == 8) picture = "silent";
            } else if (world < 245 && Math.abs(z - 11) < .01 && shot.normal().z < -.99) {
                long elapsed = mc.level.getGameTime() - shot.impactTime();
                if (elapsed >= 2 && elapsed < 6) picture = "impact";
                if (elapsed >= 10 && elapsed < 23) picture = "hold";
                if (elapsed >= 36 && elapsed < 39) picture = "fade";
            }
        }
        if (OBSERVER) picture = observerFrame(mc, shots);
        if (picture != null && CAPTURES.add(picture)) {
            var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            String label = picture;
            WRITER.execute(() -> {
                try (frame) {
                    frame.writeToFile(REPORT.resolveSibling(label + ".png"));
                } catch (Throwable error) {
                    ERROR.compareAndSet(null, error);
                }
            });
        }
        SAMPLES.add((frames++) + " " + world + " " + progress + " " + mc.options.getCameraType()
                + " mana=" + mana + " " + (shot == null ? "-" : shot.position() + " impactAge="
                + (shot.impactTime() < 0 ? "-" : mc.level.getGameTime() - shot.impactTime())) + " " + picture);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + frames + (OBSERVER ? "" : " clean=" + clear) + " views=" + CAPTURES);
        mc.stop();
    }
}
