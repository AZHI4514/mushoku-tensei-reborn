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
public final class RockBulletCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.rockBullet.report"));
    private static final boolean OBSERVER = Boolean.getBoolean("mushoku.rockBullet.observer");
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
            var settings = new LevelSettings("RockBullet", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("RockBullet", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(6000);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 20);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.ROCK_BULLET));
                for (int x = -4; x <= 4; x++) for (int y = 0; y <= 4; y++) {
                    var wood = Math.abs(x) == 4 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.CYAN_TERRACOTTA;
                    var block = x == 0 && y == 1 ? Blocks.TARGET : y == 4 ? Blocks.DARK_OAK_SLAB : wood;
                    level.setBlockAndUpdate(base.offset(x, y, 17), block.defaultBlockState());
                }
                for (int x : new int[]{-4, 4}) {
                    level.setBlockAndUpdate(base.offset(x, 0, 16), Blocks.STONE_BRICKS.defaultBlockState());
                    level.setBlockAndUpdate(base.offset(x, 1, 16), Blocks.LANTERN.defaultBlockState());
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
                p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH, mastery));
                PlayerSpells.sync(p);
            });
        }
        if (world == 270) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        // The release packet can arrive before tick 320. Switch once the third-person windup is on disk or queued.
        if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && CAPTURES.contains("third"))
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (world == 380) mc.options.hideGui = true;
        if (world == 386) server.execute(() -> {
            var level = server.overworld();
            var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
            other.setPos(Vec3.atBottomCenterOf(base.offset(12, 0, 4)));
            other.setYRot(90);
            other.setXRot(0);
            RockBulletEntity.launch(other);
        });
        if (world == 416) mc.options.hideGui = false;
        if (world == 503) server.execute(() -> {
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().getFirst();
            clear = level.getBlockState(base.offset(0, 1, 17)).is(Blocks.TARGET)
                    && player.getData(PlayerMana.MANA) == 8
                    && PlayerSpells.current(player).mastery(Spell.School.EARTH).silent() == THRESHOLD + 1
                    && level.getEntitiesOfClass(RockBulletEntity.class, player.getBoundingBox().inflate(30)).isEmpty();
        });
        if (world == 516) {
            boolean pass = clear && CAPTURES.containsAll(Set.of("first", "third", "flight", "impact", "side",
                    "cancelled", "after", "silent", "shortened", "gather", "side-empty", "far", "before"));
            finish(mc, (pass ? "PASS" : "FAIL") + " cancel, full, shortened, silent, side, 20->8 mana, clean target");
        }
    }

    private static int trackedId;
    private static RockBulletEntity original;
    private static RockBulletEntity.Impact contact;
    private static net.minecraft.server.level.ServerEntity pairing;
    private static int removedAt, addedAt;

    // Receive the same stationary burst again mid-flight through its normal tracking packet.
    private static void observer(Minecraft mc) throws Exception {
        var server = mc.getSingleplayerServer();
        int t = world;
        if (t == 3 || t == 42) server.execute(() -> {
            var level = server.overworld();
            for (var pos : BlockPos.betweenClosed(base.offset(-3, 0, 7), base.offset(3, 4, 7)))
                level.setBlockAndUpdate(pos, Blocks.CYAN_TERRACOTTA.defaultBlockState());
            for (var pos : BlockPos.betweenClosed(base.offset(-2, 0, 2), base.offset(2, 4, 2)))
                level.setBlockAndUpdate(pos, (t == 3 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        });
        if (t == 22 || t == 66) server.execute(() -> {
            var level = server.overworld();
            var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ObserverStone"));
            caster.setPos(Vec3.atBottomCenterOf(base.offset(1, 0, 3)));
            caster.setYRot(0);
            caster.setXRot(0);
            RockBulletEntity.launch(caster);
        });
        if (removedAt == 0 && CAPTURES.contains("daylight")) {
            removedAt = t;
            server.execute(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var shot = player.serverLevel().getEntity(trackedId);
                if (!(shot instanceof RockBulletEntity)) return;
                pairing = new net.minecraft.server.level.ServerEntity(player.serverLevel(), shot, 1, true, packet -> {});
                pairing.removePairing(player);
            });
        }
        if (addedAt == 0 && CAPTURES.contains("lost")) {
            addedAt = t;
            server.execute(() -> {
                if (pairing != null) pairing.addPairing(server.getPlayerList().getPlayers().getFirst());
            });
        }
        if (t == 110) {
            boolean pass = CAPTURES.containsAll(Set.of("wall", "covered", "clear", "daylight", "lost", "return", "gone"));
            finish(mc, (pass ? "PASS" : "FAIL") + " remote hit, cover, tracking restart at " + removedAt + "/" + addedAt);
        }
    }

    private static String observerFrame(Minecraft mc, RockBulletEntity shot) {
        boolean wall = mc.level.getBlockState(base.offset(0, 1, 2)).is(Blocks.STONE);
        if (world < 22 && world > 14 && wall && shot == null) return "wall";
        if (world > 55 && world < 66 && !wall && shot == null) return "clear";
        if (world > 95 && shot == null) return "gone";
        if (removedAt != 0 && addedAt == 0 && shot == null) return "lost";
        if (shot == null || shot.impact() == null) return null;
        var hit = shot.impact();
        long age = mc.level.getGameTime() - hit.time();
        if (Math.abs(hit.point().z - base.getZ() - 7) > .001 || hit.normal().z > -.99)
            throw new AssertionError("Remote contact displaced " + hit);
        if (age >= 2 && age < 6 && wall) return "covered";
        if (age >= 2 && age < 5 && !wall && original == null) {
            trackedId = shot.getId();
            contact = hit;
            original = shot;
            return "daylight";
        }
        if (addedAt != 0 && shot != original && trackedId == shot.getId() && hit.equals(contact)
                && age >= 4 && age < 9) return "return";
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
        double progress = ClientChant.rockBulletProgress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(RockBulletEntity.class, mc.player.getBoundingBox().inflate(48));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        int mana = ClientMana.current().orElse(-1);
        String picture = null;
        if (!OBSERVER && world > 12 && world < 21 && mana == 20) picture = "before";
        if (world > 52 && world < 65 && progress > .26) picture = "gather";
        if (world > 76 && world < 85 && progress < 0 && shot == null && mana == 20) picture = "cancelled";
        if (world > 145 && world < 184 && progress > .78) picture = "first";
        if (world > 246 && world < 260 && shot == null && mana == 16) picture = "after";
        if (world > 302 && world < 320 && progress > .72
                && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) picture = "third";
        if (world > 380 && world < 386 && shot == null) picture = "side-empty";
        if (OBSERVER) picture = observerFrame(mc, shot);
        else if (shot != null) {
            double z = shot.getZ() - base.getZ();
            // The tracked position can be a full three blocks ahead of the visible crossing.
            double renderedX = shot.xOld + partial * (shot.getX() - shot.xOld);
            if (shot.impact() == null) {
                if (z > 3 && z < 10 && world < 215) picture = "flight";
                if (z > 12 && world < 215) picture = "far";
                if (z > 4 && world > 310 && world < 345 && mana == 12
                        && mc.options.getCameraType() == CameraType.FIRST_PERSON) picture = "shortened";
                if (world >= 386 && world < 405 && Math.abs(renderedX - (base.getX() + .5)) <= 1.75) picture = "side";
                if (world > 430 && z > 3 && mana == 8) picture = "silent";
            } else if (world < 215) {
                var hit = shot.impact();
                if (Math.abs(hit.point().z - base.getZ() - 17) > .001 || hit.normal().z > -.99)
                    throw new AssertionError("Impact displaced from target face: " + hit);
                long elapsed = mc.level.getGameTime() - hit.time();
                if (elapsed >= 2 && elapsed < 6) picture = "impact";
            }
        }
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
                + (shot.impact() == null ? "-" : mc.level.getGameTime() - shot.impact().time())) + " " + picture);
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
