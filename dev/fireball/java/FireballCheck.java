package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.client.vfx.ClientFireball;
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
public final class FireballCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.fireball.report"));
    private static final boolean FIREWORKS = Boolean.getBoolean("mushoku.fireball.fireworks");
    private static final boolean SIDE_ONLY = Boolean.getBoolean("mushoku.fireball.sideOnly");
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, frames;
    private static volatile boolean clear;
    private static BlockPos base;
    private static int recorded;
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
            var settings = new LevelSettings("Fireball", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Fireball", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(FIREWORKS ? 14800 : 12750);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.FIREBALL));
                if (FIREWORKS) {
                    player.setData(PlayerSpells.KNOWN, PlayerSpells.current(player).withMastery(
                            Spell.School.FIRE, new ChantMastery(ChantMastery.THRESHOLD, ChantMastery.THRESHOLD, 0)));
                    PlayerSpells.sync(player);
                    ready = true;
                    return;
                }
                for (int x = -5; x <= 5; x++) for (int y = 0; y < 6; y++) {
                    var wood = Math.abs(x) == 5 || y == 5 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS;
                    level.setBlockAndUpdate(base.offset(x, y, 15),
                            (x == 0 && y == 1 ? Blocks.TARGET : wood).defaultBlockState());
                }
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        if (FIREWORKS) {
            sky(mc, ++world);
            return;
        }
        if (SIDE_ONLY && world == 20) world = 303;
        world++;
        if (SIDE_ONLY && world == 335) {
            finish(mc, CAPTURES.contains("side") ? "PASS crossing sample" : "FAIL no crossing sample");
            return;
        }
        mc.player.setXRot(0);
        mc.player.setYRot(0);
        if (world == 24 || world == 85 || world == 242 || world == 343) key(true);
        if (world == 65 || world == 195 || world == 291 || world == 356) key(false);
        // Move during the cancelled attempt and reset before recording the complete cast.
        if (world == 30) mc.options.keyRight.setDown(true);
        if (world == 38) mc.options.keyRight.setDown(false);
        if (world == 72) server.execute(() -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
        });
        if (world == 222 || world == 332) {
            var mastery = new ChantMastery(THRESHOLD, THRESHOLD, world == 222 ? 0 : THRESHOLD);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE, mastery));
                PlayerSpells.sync(p);
            });
        }
        if (world == 228) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        // At the exact rear angle the player head normally occludes the aim ray.
        if (world == 283) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (world == 304) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = true;
        }
        if (world == 309) server.execute(() -> {
            var level = server.overworld();
            var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
            other.setPos(Vec3.atBottomCenterOf(base.offset(11, 0, 4)));
            other.setYRot(90);
            other.setXRot(0);
            FireballEntity.launch(other);
        });
        if (world == 336) mc.options.hideGui = false;
        if (world == 382) server.execute(() -> {
            var level = server.overworld();
            for (var pos : BlockPos.betweenClosed(base.offset(-5, 0, 12), base.offset(5, 6, 16)))
                if (level.getBlockState(pos).is(Blocks.FIRE)) return;
            clear = level.getBlockState(base.offset(0, 1, 15)).is(Blocks.TARGET);
        });
        if (world == 390) {
            boolean pass = clear && CAPTURES.containsAll(Set.of("first", "third", "flight", "impact", "side",
                    "cancelled", "after", "silent", "shortened", "gather"));
            finish(mc, (pass ? "PASS" : "FAIL") + " cancel, full, shortened, silent, side view, no terrain fire");
        }
    }

    private static int bursts;

    @SubscribeEvent public static void received(FireballBurst.Received event) {
        if (!FIREWORKS) return;
        SAMPLES.add("burst " + world + " " + event.burst);
        bursts++;
    }

    private static void sky(Minecraft mc, int tick) throws Exception {
        var server = mc.getSingleplayerServer();
        mc.player.setYRot(0);
        // Tilt after the second release to keep the player's head out of the centre.
        mc.player.setXRot(tick < 205 ? -90 : tick < 277 ? -90 + Math.min(15, tick - 205) :
                tick < 380 ? -53 : -76);
        if (tick == 30 || tick == 160) key(true);
        if (tick == 80 || tick == 210) key(false);
        if (tick == 150) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (tick == 277) mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.hideGui = (tick >= 81 && tick < 150) || tick >= 211;
        if (tick == 380) server.execute(() -> {
            var level = server.overworld();
            level.setDayTime(2800);
            for (int x = 1; x <= 6; x++) for (int z = -4; z <= 6; z++)
                level.setBlockAndUpdate(base.offset(x, 6, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
        });
        if (tick == 291 || tick == 305 || tick == 400) server.execute(() -> {
            var level = server.overworld();
            var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SkyCaster"));
            var offset = tick == 400 ? base.south(6) : base.offset(tick == 291 ? 10 : -10, 0, 18);
            other.setPos(Vec3.atBottomCenterOf(offset));
            other.setXRot(-90);
            FireballEntity.launch(other);
        });
        if (tick == 113 && Boolean.getBoolean("mushoku.fireball.coreOnly"))
            finish(mc, (bursts == 1 ? "PASS" : "FAIL") + " core bursts=" + bursts);
        if (tick == 482) finish(mc, (bursts == 5 ? "PASS" : "FAIL") + " sky bursts=" + bursts);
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
        double progress = ClientChant.progress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(FireballEntity.class, mc.player.getBoundingBox().inflate(48));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        String picture = null;
        if (world > 10 && world < 20) picture = "before";
        if (world > 51 && world < 65 && progress > .28) picture = "gather";
        if (world > 77 && world < 84 && progress < 0 && shot == null) picture = "cancelled";
        if (world > 140 && world < 180 && progress > .64) picture = "first";
        if (world > 216 && world < 223 && shot == null) picture = "after";
        if (world > 254 && world < 281 && progress > .65) picture = "third";
        if (shot != null) {
            if (shot.impactTime() < 0) {
                double z = shot.getZ() - base.getZ(), x = shot.getX() - base.getX();
                if (world < 220 && z > 4 && z < 11) picture = "flight";
                if (world > 277 && world < 304 && z > 3 && z < 12) picture = "shortened";
                if (world > 309 && world < 333 && Math.abs(x - .5) < 1.3) picture = "side";
                if (world > 343 && z > 4 && z < 12) picture = "silent";
            } else {
                long elapsed = mc.level.getGameTime() - shot.impactTime();
                if (world < 220 && elapsed >= 2 && elapsed < 6) picture = "impact";
            }
        }
        if (FIREWORKS) picture = null;
        boolean still = picture != null && CAPTURES.add(picture);
        boolean record = world > recorded && world >= 15 && (FIREWORKS
                ? Boolean.getBoolean("mushoku.fireball.record") || (world >= 80 && world < 150)
                        || (world >= 210 && world < 277) || world >= 307
                : Boolean.getBoolean("mushoku.fireball.record") && world <= 383);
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
                + " " + (shot == null ? "-" : shot.position() + " view=" + ClientFireball.view(shot, partial) + " stop=" + shot.impactTime()) + " " + picture);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + frames + (FIREWORKS ? "" : " clean=" + clear + " views=" + CAPTURES));
        mc.stop();
    }
}
