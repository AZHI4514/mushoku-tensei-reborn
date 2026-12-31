package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** A spectator watches another caster, leaves tracking range and returns before the film expires. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SplashObserver {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.splash.report"));
    private static final List<String> notes = new ArrayList<>();
    private static final Set<BlockPos> first = new HashSet<>();
    private static final List<Integer> sizes = new ArrayList<>();
    private static int ticks, t, bursts, gone, returned, dryId, id;
    private static boolean opened, done, away, back, locked, released;
    private static volatile boolean ready, excluded, priority, unsafeTravel;
    private static volatile int early;
    private static long bloom = -1;
    private static BlockPos center;
    private static FakePlayer caster;
    private static String picture;

    @SubscribeEvent public static void wave(SplashBurst.Received event) {
        bursts++;
        notes.add("wave " + event.burst);
    }

    @SubscribeEvent public static void front(FieldBloom.Received event) {
        var front = event.bloom;
        if (bloom == -1) bloom = front.born();
        if (front.born() == bloom) {
            first.addAll(front.tops());
            sizes.add(front.tops().size());
        }
    }

    private static Villager place(ServerLevel level, BlockPos pos) {
        var v = EntityType.VILLAGER.create(level);
        v.setNoAi(true);
        v.setPersistenceRequired();
        v.setPos(Vec3.atBottomCenterOf(pos));
        level.addFreshEntity(v);
        return v;
    }

    private static void camera(ServerPlayer player, BlockPos at, float pitch) {
        player.connection.teleport(at.getX() + .5, at.getY() + .3, at.getZ() + .5, 0, pitch);
    }

    private static void aim() {
        caster.setPos(Vec3.atBottomCenterOf(center.above(10)));
        caster.setXRot(90);
        caster.setYRot(0);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 1800) {
            finish("FAIL timeout t = " + t);
            return;
        }
        if (unsafeTravel) {
            finish("FAIL observer must not generate distant chunks");
            return;
        }
        if (!opened && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            opened = true;
            var settings = new LevelSettings("Observer", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Observer", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!opened || mc.level == null || mc.player == null || mc.getOverlay() != null || mc.screen != null) return;
        mc.setWindowActive(true);
        var server = mc.getSingleplayerServer();
        var user = mc.player.getUUID();
        if (center == null && mc.player.onGround()) {
            center = mc.player.blockPosition().south(5);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(user);
                var level = p.serverLevel();
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.setDayTime(2400);
                // Keep the arena ticking. Leaving tracking range should not start a second
                // generation region that can still be unloading when the test closes.
                var arena = new ChunkPos(center);
                level.setChunkForced(arena.x, arena.z, true);
                level.getGameRules().getRule(GameRules.RULE_SPECTATORSGENERATECHUNKS).set(false, server);
                p.setGameMode(GameType.SPECTATOR);
                if (!p.isSpectator() || level.getGameRules().getBoolean(GameRules.RULE_SPECTATORSGENERATECHUNKS)) {
                    unsafeTravel = true;
                    return;
                }
                camera(p, center.north(5), 11);
                caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RemoteCaster"));
                aim();
                id = place(level, center.west(2)).getId();
                dryId = place(level, center.east(2)).getId();
                for (int y = 0; y < 3; y++) level.setBlockAndUpdate(center.east().above(y), Blocks.STONE.defaultBlockState());
                ready = true;
            });
        }
        if (!ready) return;
        var wet = mc.level.getEntity(id);
        var dry = mc.level.getEntity(dryId);
        if (t == 0 && (wet == null || dry == null || !mc.player.isSpectator())) return;
        t++;
        if (t == 25) picture = "before";
        if (t == 38) server.execute(() -> {
            var player = server.getPlayerList().getPlayer(user);
            var level = player.serverLevel();
            excluded = WaterSplashCast.activate(caster) && player.isSpectator() && !WaterFilm.wet(player)
                    && WaterFilm.wet(level.getEntity(id)) && !WaterFilm.wet(level.getEntity(dryId));
        });
        if (t == 46) picture = "wave";
        if (t == 70) {
            if (wet == null || dry == null || !WaterFilm.wet(wet) || WaterFilm.wet(dry) || !excluded) {
                finish("FAIL blocked or observer at " + t);
                return;
            }
            picture = "coated";
        }
        if (t == 82) server.execute(() -> caster.serverLevel().getEntity(id).teleportTo(
                center.getX() - 3.5, center.getY(), center.getZ() + .5));
        if (t == 104) {
            if (wet == null || !WaterFilm.wet(wet) || Math.abs(wet.getX() - center.getX() + 3.5) > .01) {
                finish("FAIL motion");
                return;
            }
            picture = "moved";
        }
        if (t == 118) server.execute(() -> camera(server.getPlayerList().getPlayer(user), center.east(180), 0));
        if (t > 118 && !away && wet == null && dry == null) {
            away = true;
            gone = t;
            notes.add("untracked at " + t);
        }
        if (away && t == gone + 18) server.execute(() -> camera(server.getPlayerList().getPlayer(user), center.north(5), 11));
        if (away && t > gone + 18 && !back && wet != null && dry != null && WaterFilm.wet(wet)
                && !WaterFilm.wet(dry) && bursts == 1) {
            back = true;
            notes.add("retracked at " + t + " bursts=" + bursts + " wet=" + wet.blockPosition());
            returned = t;
        }
        if (!back) return;
        int age = t - returned;
        if (age == 22) picture = "back";
        if (age == 31) server.execute(() -> {
            caster.setPos(Vec3.atBottomCenterOf(center.west(4).north(6)));
            caster.setXRot(0);
            IceSmashEntity.launch(caster);
        });
        if (age == 52 && wet != null && WaterFilm.frozen(wet)) {
            locked = true;
            picture = "pinned";
        }
        if (age == 90 && wet != null && WaterFilm.wet(wet) && !WaterFilm.frozen(wet)) {
            released = true;
            picture = "released";
        }
        // All 81 targets in this square fit inside the radius. They must occupy the
        // first front with no duplicates, including the 17 tips in the second packet.
        if (age == 105) server.execute(() -> {
            var level = caster.serverLevel();
            camera(server.getPlayerList().getPlayer(user), center.north(14).above(8), 29);
            level.getEntity(id).discard();
            level.getEntity(dryId).discard();
            for (int y = 0; y < 3; y++) level.removeBlock(center.east().above(y), false);
            aim();
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) place(level, center.offset(x, 0, z));
        });
        if (age == 128) server.execute(() -> WaterSplashCast.activate(caster));
        if (age == 150) server.execute(() -> {
            priority = IcicleFieldCast.activate(caster);
            early = caster.serverLevel().getEntitiesOfClass(Villager.class, new AABB(center).inflate(6),
                    v -> WaterFilm.wet(v) && FieldFreeze.trapped(v)).size();
        });
        if (age == 157) picture = "dense";
        if (age == 177) {
            boolean pass = bursts == 2 && excluded && away && back && locked && released && priority && early == 81
                    && sizes.equals(List.of(64, 17)) && first.size() == 81 && !WaterFilm.wet(mc.player);
            finish((pass ? "PASS" : "FAIL") + " observer=" + excluded + " bursts=" + bursts + " away=" + away + " back=" + back
                    + " bind=" + locked + " free=" + released + " early=" + early + " sizes=" + sizes + " unique=" + first.size());
        }
    }

    @SubscribeEvent public static void capture(RenderFrameEvent.Post event) throws Exception {
        if (picture == null || done) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(picture + ".png"));
        }
        notes.add(picture + " t=" + t + " tick=" + mc.level.getGameTime() + " bursts=" + bursts);
        picture = null;
    }

    private static void finish(String s) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("observer.txt"), notes);
        Files.writeString(REPORT, s);
        Minecraft.getInstance().stop();
    }
}
