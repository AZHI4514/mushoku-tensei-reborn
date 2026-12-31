package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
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
public final class SliceCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.slice.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static final int CLEAR_BY = 428;
    // Vanilla small flames (RisingParticle) live up to 44 ticks after emission.
    private static final int AFTER = CLEAR_BY + 44;
    private static final int HIDDEN_SHOT = AFTER + 10;
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, frames;
    private static BlockPos base;
    private static final float PITCH = (float) -Math.toDegrees(Math.atan(2.0 / 9));
    private static Villager front, flank, distant, covered;
    private static volatile String settlement = "no sample";
    private static volatile boolean damage;
    private static double displacement;
    private static int cancelMana, fullMana, shortMana;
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
            var settings = new LevelSettings("Slice", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Slice", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(13400);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .75, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.FLAME_SLICE));
                for (int x = -6; x <= 6; x++) for (int y = 0; y < 5; y++) {
                    if (x == 0 && y == 3) continue;
                    level.setBlockAndUpdate(base.offset(x, y, 9),
                            (x % 3 == 0 ? Blocks.DEEPSLATE_TILES : Blocks.STONE_BRICKS).defaultBlockState());
                }
                front = dummy(level, 0, 4);
                flank = dummy(level, 1.85, 6.4);
                level.setBlockAndUpdate(base.offset(0, 4, 12), Blocks.GLASS_PANE.defaultBlockState());
                distant = dummy(level, 0, 18);
                covered = dummy(level, 1, 18);
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        world++;
        mc.player.setXRot(world >= 165 && world <= 250 ? PITCH : 0);
        mc.player.setYRot(0);
        var key = InputConstants.getKey("key.keyboard.r");
        // Sidestep during the third-person cast to expose any detached palm effect.
        if (world == 288 || world == 313) mc.options.keyRight.setDown(world == 288);
        switch (world) {
            case 20, 120, 276, 357 -> {
                KeyMapping.set(key, true);
                KeyMapping.click(key);
            }
            case 97, 233, 327, 368 -> KeyMapping.set(key, false);
            case 112 -> cancelMana = mc.player.getData(PlayerMana.MANA);
            case 251 -> {
                fullMana = mc.player.getData(PlayerMana.MANA);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    settlement = "targets=" + front.getHealth() + "/" + flank.getHealth()
                            + "/" + distant.getHealth() + "/" + covered.getHealth();
                    damage = front.getHealth() == 15 && flank.getHealth() == 15
                            && distant.getHealth() == 15 && covered.getHealth() == 20;
                    front.discard();
                    flank.discard();
                    distant.discard();
                    covered.discard();
                    // Close the same window for the next two shots.
                    p.serverLevel().setBlockAndUpdate(base.offset(0, 3, 9), Blocks.DEEPSLATE_TILES.defaultBlockState());
                    p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                            .withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, THRESHOLD, 0)));
                    PlayerSpells.sync(p);
                });
            }
            case 341 -> {
                shortMana = mc.player.getData(PlayerMana.MANA);
                displacement = Math.abs(mc.player.getX() - base.getX() - .75);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                    p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                            .withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
                    PlayerSpells.sync(p);
                });
            }
            case 386 -> mc.options.hideGui = true;
            case 395, HIDDEN_SHOT -> {
                boolean hidden = world == HIDDEN_SHOT;
                server.execute(() -> {
                    var level = server.overworld();
                    var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
                    other.setPos(Vec3.atBottomCenterOf(base.offset(5, 1, 5)));
                    other.setYRot(90);
                    other.setXRot(12);
                    if (hidden) {
                        for (int x = -6; x <= 6; x++) for (int y = 0; y < 6; y++)
                            level.setBlockAndUpdate(base.offset(x, y, 2), Blocks.STONE.defaultBlockState());
                    }
                    FlameSliceEntity.launch(other);
                });
            }
            case HIDDEN_SHOT + 28 -> {
                boolean pass = CAPTURES.containsAll(Set.of("first", "third", "flight", "impact", "side", "silent",
                        "cancelled", "after", "covered", "third-flight", "through", "range")) && damage && displacement > 2
                        && cancelMana == 100 && fullMana == 96 && shortMana == 92 && mc.player.getData(PlayerMana.MANA) == 88
                        && mc.level.getBlockState(base.offset(0, 3, 9)).is(Blocks.DEEPSLATE_TILES)
                        && mc.level.getEntitiesOfClass(FlameSliceEntity.class, mc.player.getBoundingBox().inflate(32)).isEmpty();
                finish(mc, (pass ? "PASS" : "FAIL") + " key, cancel, first, third, silent, off-centre 1x1, pane, 24m, hit, side, obstruction, cleanup");
            }
        }
    }

    private static Villager dummy(ServerLevel level, double x, double z) {
        var villager = new Villager(EntityType.VILLAGER, level);
        villager.setPos(Vec3.atBottomCenterOf(base).add(x, .7 + z * 2 / 9, z));
        villager.setNoGravity(true);
        villager.setNoAi(true);
        level.addFreshEntity(villager);
        return villager;
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done || world < 5) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(FlameSliceEntity.class, mc.player.getBoundingBox().inflate(32));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        String picture = null;
        if (world > 10 && world < 20) picture = "before";
        if (world < 97 && progress > .65) picture = "gather";
        if (world > 110 && world < 120 && progress < 0 && shot == null) picture = "cancelled";
        if (world > 120 && world < 230 && progress > .84 && progress < .95) picture = "first";
        if (world > 276 && world < 324 && progress > .81 && progress < .95) picture = "third";
        if (world >= CLEAR_BY && world < HIDDEN_SHOT) {
            if (shot != null) throw new AssertionError("Crossing blade still present at tick " + world);
            if (world >= AFTER) picture = "after";
        }
        if (shot != null) {
            if (shot.distance() > 0 && (world < 251 || world >= 395)) {
                boolean side = world >= 395;
                var start = Vec3.atBottomCenterOf(side ? base.offset(5, 1, 5) : base)
                        .add(side ? 0 : .25, mc.player.getEyeHeight(), 0);
                var direction = (side ? new Vec3(-1, -Math.tan(Math.toRadians(12)), 0)
                        : new Vec3(0, 2.0 / 9, 1)).normalize();
                var expected = start.add(direction.scale(shot.distance()));
                var f = shot.edge().forward();
                if (!shot.position().closerThan(expected, .002)
                        || !direction.closerThan(new Vec3(f.x(), f.y(), f.z()), .0001)) {
                    finish(mc, "FAIL tilted flame " + shot.position() + " vs " + expected + " " + f);
                    return;
                }
            }
            if (shot.stopped() < 0 && shot.distance() >= 3.75 && shot.distance() <= 6.25) {
                if (world < 245) picture = "flight";
                else if (world < 341) picture = "third-flight";
                else if (world < 385) picture = "silent";
                else if (world < 420) picture = "side";
                else picture = "covered";
            } else if (world < 251 && shot.distance() > 13 && shot.distance() < 21) {
                picture = "through";
            } else if (shot.stopped() >= 0 && mc.level.getGameTime() - shot.stopped() <= 3) {
                if (world < 251 && shot.distance() == 24) picture = "range";
                if (world > 357 && world < 386 && Math.abs(shot.distance() - 8.41) < .01) picture = "impact";
            }
        }
        boolean still = picture != null && CAPTURES.add(picture);
        boolean record = Boolean.getBoolean("mushoku.slice.record") && world > recorded && world >= 15 && world <= HIDDEN_SHOT + 24;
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
                + " " + (shot == null ? "-" : shot.position() + " distance=" + shot.distance() + " stop=" + shot.stopped()) + " " + picture);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + frames + " mana=" + cancelMana + "/" + fullMana + "/" + shortMana + "/" + mc.player.getData(PlayerMana.MANA) + " strafe=" + displacement + " " + settlement + " views=" + CAPTURES);
        mc.stop();
    }
}
