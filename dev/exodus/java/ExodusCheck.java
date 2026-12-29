package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.fire.ExodusFlame;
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
import net.neoforged.neoforge.event.level.ExplosionEvent;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

/** Script the real key binding and a crossing shot in a fresh, disposable flat world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ExodusCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.exodus.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static boolean started, done;
    private static volatile boolean ready;
    private static final int STONE_WALL = 30;
    private static volatile double blastZ = Double.NaN;
    private static int ticks, world, maxFire, frames;
    private static BlockPos base;
    private static int recorded;
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();

    // Record the authoritative stop. The blast itself may remove blocks from the stone wall.
    @SubscribeEvent public static void detonate(ExplosionEvent.Detonate event) {
        var explosion = event.getExplosion();
        if (ready && explosion.getDirectSourceEntity() instanceof ExodusFlameEntity shot
                && !(shot.getOwner() instanceof FakePlayer)) {
            blastZ = explosion.center().z - base.getZ();
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2400) {
            finish(mc, "FAIL timed out");
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Exodus", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Exodus", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(13000);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.EXODUS));
                player.setData(PlayerSpells.KNOWN, PlayerSpells.current(player)
                        .withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, THRESHOLD, 0)));
                PlayerSpells.sync(player);
                for (int x = -4; x <= 4; x++) for (int y = 0; y < 6; y++) {
                    level.setBlockAndUpdate(base.offset(x, y, STONE_WALL), Blocks.STONE.defaultBlockState());
                    if (Math.abs(x) <= 2 && y < 4) level.setBlockAndUpdate(base.offset(x, y, 14),
                            Blocks.DIRT.defaultBlockState());
                }
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        world++;
        mc.player.setXRot(0);
        mc.player.setYRot(0);
        if (world == 24 || world == 73) {
            KeyMapping.set(InputConstants.getKey("key.keyboard.r"), true);
            KeyMapping.click(InputConstants.getKey("key.keyboard.r"));
        }
        if (world == 51 || world == 180) KeyMapping.set(InputConstants.getKey("key.keyboard.r"), false);
        if (world == 125) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (world == 191) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (world == 255) {
            mc.options.hideGui = true;
            server.execute(() -> {
                var level = server.overworld();
                var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
                other.setPos(Vec3.atBottomCenterOf(base.offset(19, 1, 11)));
                other.setYRot(90);
                other.setXRot(0);
                for (int y = 0; y < 7; ++y) for (int z = 8; z <= 14; z++)
                    level.setBlockAndUpdate(base.offset(-17, y, z), Blocks.OBSIDIAN.defaultBlockState());
                ExodusFlameEntity.launch(other);
            });
        }
        if (world == 345) {
            boolean pass = maxFire > 30 && CAPTURES.containsAll(Set.of("first", "third", "flight", "sea", "side",
                    "cancelled", "after")) && mc.level.getBlockState(base.offset(0, 1, 14)).isAir()
                    && Math.abs(blastZ - (STONE_WALL - ExodusFlame.RADIUS)) < .001;
            finish(mc, (pass ? "PASS" : "FAIL") + " key, cancel, chant, flight, sea, side view, cleanup, stone blastZ=" + blastZ);
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done || world < 5) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(ExodusFlameEntity.class, mc.player.getBoundingBox().inflate(64));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        String picture = null;
        if (world > 10 && world < 20) picture = "before";
        if (world > 41 && world < 51 && progress > .08) picture = "gather";
        if (world > 61 && world < 71 && progress < 0 && shot == null) picture = "cancelled";
        if (world > 110 && world < 125 && progress > .28) picture = "first";
        if (world > 155 && world < 170 && progress > .68) picture = "third";
        if (world > 245 && world < 253 && shot == null) picture = "after";
        if (shot != null) {
            if (shot.stopped() < 0) {
                double z = shot.getZ() - base.getZ(), x = shot.getX() - base.getX();
                if (world < 240) {
                    if (z > 5 && z < 12) picture = "flight";
                    if (z > 16 && z < 23) picture = "pierce";
                } else if (Math.abs(x) < 4) picture = "side";
            } else {
                long elapsed = mc.level.getGameTime() - shot.stopped();
                if (elapsed > 2 && elapsed < 7) picture = world < 240 ? "landing" : "side-landing";
                if (elapsed >= 12 && elapsed <= 21) {
                    int fire = 0;
                    for (var pos : BlockPos.betweenClosed(shot.blockPosition().offset(-10, -5, -10),
                            shot.blockPosition().offset(10, 0, 10))) {
                        if (mc.level.getBlockState(pos).is(Blocks.FIRE)) ++fire;
                    }
                    maxFire = Math.max(fire, maxFire);
                    picture = world < 240 ? "sea" : "side-sea";
                }
            }
        }
        boolean still = picture != null && CAPTURES.add(picture);
        boolean record = Boolean.getBoolean("mushoku.exodus.record") && world > recorded && world >= 70 && world <= 319;
        if (still || record) {
            var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            int at = world;
            String label = picture;
            if (record) recorded = at;
            WRITER.execute(() -> {
                try (frame) {
                    if (still) frame.writeToFile(REPORT.resolveSibling(label + ".png"));
                    if (record) frame.writeToFile(REPORT.resolveSibling("tick-" + at + ".png"));
                } catch (Throwable error) {
                    ERROR.compareAndSet(null, error);
                }
            });
        }
        SAMPLES.add((frames++) + " " + world + " " + progress + " " + mc.options.getCameraType()
                + " " + (shot == null ? "-" : shot.position() + " stop=" + shot.stopped()) + " " + picture);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + frames + " maxFire=" + maxFire + " views=" + CAPTURES);
        mc.stop();
    }
}
