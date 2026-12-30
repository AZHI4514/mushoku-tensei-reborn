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
import net.minecraft.world.entity.ai.attributes.Attributes;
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
public final class SonicBoomCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.sonicBoom.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static final int CLEAR_BY = 540;
    // Allow the last impact gust and cloud particles to dissipate before the occlusion control.
    private static final int AFTER = CLEAR_BY + 44;
    private static final int HIDDEN_SHOT = AFTER + 10;
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, frames;
    private static BlockPos base;
    private static Villager front, flank, distant, covered;
    private static volatile String settlement = "no sample";
    private static volatile boolean damage;
    private static double displacement;
    private static int cancelMana, fullMana, shortMana;
    private static int lastStep = -1;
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
            var settings = new LevelSettings("Sonic", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Sonic", settings, new WorldOptions(235711L, false, false),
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
                SpellCommands.grant(player, SpellData.catalog().find(Spell.SONIC_BOOM));
                for (int x = -6; x <= 6; x++) for (int y = 0; y < 5; y++) {
                    if (x == 0 && y == 1) continue;
                    level.setBlockAndUpdate(base.offset(x, y, 9),
                            (x % 3 == 0 ? Blocks.DEEPSLATE_TILES : Blocks.STONE_BRICKS).defaultBlockState());
                }
                front = dummy(level, 0, 4);
                flank = dummy(level, 1.85, 6.4);
                level.setBlockAndUpdate(base.offset(0, 1, 12), Blocks.GLASS_PANE.defaultBlockState());
                distant = dummy(level, 0, 18);
                covered = dummy(level, 1, 18);
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        world++;
        mc.player.setXRot(0);
        mc.player.setYRot(0);
        var key = InputConstants.getKey("key.keyboard.r");
        // Sidestep during the third-person cast to expose any detached palm effect.
        if (world == 341 || world == 362) mc.options.keyRight.setDown(world == 341);
        switch (world) {
            case 20, 125, 330, 450 -> {
                KeyMapping.set(key, true);
                KeyMapping.click(key);
            }
            case 98, 297, 403, 464 -> KeyMapping.set(key, false);
            case 112 -> cancelMana = mc.player.getData(PlayerMana.MANA);
            case 315 -> {
                fullMana = mc.player.getData(PlayerMana.MANA);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    settlement = "targets=" + front.getHealth() + "/" + flank.getHealth()
                            + "/" + distant.getHealth() + "/" + covered.getHealth()
                            + " travel=" + (front.getZ() - base.getZ() - 4.5) + "/"
                            + (distant.getZ() - base.getZ() - 18.5) + " at tick " + world;
                    damage = front.getHealth() == 9 && flank.getHealth() == 9
                            && distant.getHealth() == 9 && covered.getHealth() == 20
                            && Math.abs(front.getZ() - base.getZ() - 8.5) < .25
                            && Math.abs(distant.getZ() - base.getZ() - 22.5) < .25;
                    System.out.println("Wind settlement " + settlement);
                    front.discard();
                    flank.discard();
                    distant.discard();
                    covered.discard();
                    // Close the same window for the next two shots.
                    p.serverLevel().setBlockAndUpdate(base.offset(0, 1, 9), Blocks.DEEPSLATE_TILES.defaultBlockState());
                    p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                            .withMastery(Spell.School.WIND, new ChantMastery(THRESHOLD, THRESHOLD, 0)));
                    PlayerSpells.sync(p);
                });
            }
            case 425 -> {
                shortMana = mc.player.getData(PlayerMana.MANA);
                displacement = Math.abs(mc.player.getX() - base.getX() - .75);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                    p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                            .withMastery(Spell.School.WIND, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
                    PlayerSpells.sync(p);
                });
            }
            case 485 -> mc.options.hideGui = true;
            case 500, HIDDEN_SHOT -> {
                boolean hidden = world == HIDDEN_SHOT;
                server.execute(() -> {
                    var level = server.overworld();
                    var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
                    other.setPos(Vec3.atBottomCenterOf(base.offset(5, 0, 5)));
                    other.setYRot(90);
                    other.setXRot(-7);
                    if (hidden) {
                        for (int x = -6; x <= 6; x++) for (int y = 0; y < 6; y++)
                            level.setBlockAndUpdate(base.offset(x, y, 2), Blocks.STONE.defaultBlockState());
                    }
                    SonicBoomEntity.launch(other);
                });
            }
            case HIDDEN_SHOT + 28 -> {
                boolean pass = CAPTURES.containsAll(Set.of("first", "third", "flight", "impact", "side", "silent",
                        "cancelled", "after", "covered", "third-flight", "through", "range")) && damage && displacement > 2
                        && cancelMana == 100 && fullMana == 85 && shortMana == 70 && mc.player.getData(PlayerMana.MANA) == 55
                        && mc.level.getBlockState(base.offset(0, 1, 9)).is(Blocks.DEEPSLATE_TILES)
                        && mc.level.getEntitiesOfClass(SonicBoomEntity.class, mc.player.getBoundingBox().inflate(35)).isEmpty();
                finish(mc, (pass ? "PASS" : "FAIL") + " key, cancel, first, third, silent, off-centre 1x1, pane, 32m, hit, side, obstruction, cleanup");
            }
        }
    }

    private static Villager dummy(ServerLevel level, double x, double z) {
        var villager = new Villager(EntityType.VILLAGER, level);
        villager.setPos(Vec3.atBottomCenterOf(base).add(x, 0, z));
        villager.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        level.addFreshEntity(villager);
        return villager;
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done || world < 5) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(SonicBoomEntity.class, mc.player.getBoundingBox().inflate(35));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        String picture = null;
        if (world > 10 && world < 20) picture = "before";
        if (world < 97 && progress > .41) picture = "gather";
        if (world > 115 && world < 125 && progress < 0 && shot == null) picture = "cancelled";
        if (world > 125 && world < 296 && progress > .58 && progress < .65) picture = "verse";
        if (world > 125 && world < 296 && progress > .84 && progress < .95) picture = "first";
        if (world > 330 && world < 400 && progress > .81 && progress < .95) picture = "third";
        if (world >= CLEAR_BY && world < HIDDEN_SHOT) {
            if (shot != null) throw new AssertionError("Crossing blade still present at tick " + world);
            if (world >= AFTER) picture = "after";
        }
        if (shot != null) {
            if (shot.stopped() < 0 && shot.distance() >= 4 && shot.distance() <= 6) {
                if (world < 315) picture = "flight";
                else if (world < 425) picture = "third-flight";
                else if (world < 480) picture = "silent";
                else if (world < 530) picture = "side";
                else picture = "covered";
            } else if (world < 315 && shot.distance() > 13 && shot.distance() < 21) {
                picture = "through";
            } else if (shot.stopped() >= 0 && mc.level.getGameTime() - shot.stopped() <= 3) {
                if (world < 315 && shot.distance() == 32) picture = "range";
                if (world > 450 && world < 485 && Math.abs(shot.distance() - 8.5) < .01) picture = "impact";
            }
        }
        boolean still = picture != null && CAPTURES.add(picture);
        boolean record = shot != null && lastStep != world;
        // Position updates can arrive between renders of the same client tick. The first frame
        // alone can jump from the palm to a distant blade, missing the wide crest entirely.
        boolean front = shot != null && world > 125 && world < 315 && shot.distance() <= 10;
        if (still || record || front) {
            int index = frames;
            var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            int at = world;
            String label = picture;
            if (record) lastStep = at;
            WRITER.execute(() -> {
                try (frame) {
                    if (still) frame.writeToFile(REPORT.resolveSibling(label + ".png"));
                    if (record) frame.writeToFile(REPORT.resolveSibling("tick-" + at + ".png"));
                    if (front) frame.writeToFile(REPORT.resolveSibling("front-" + index + ".png"));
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
