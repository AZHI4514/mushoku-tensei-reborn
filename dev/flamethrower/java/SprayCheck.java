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
public final class SprayCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.spray.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, frames;
    private static BlockPos base;
    private static Villager front, flank;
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
            var settings = new LevelSettings("Spray", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Spray", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(12900);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.FLAMETHROWER));
                for (int x = -17; x <= 17; x++) for (int y = 0; y < 9; y++) {
                    level.setBlockAndUpdate(base.offset(x, y, 21),
                            (x % 4 == 0 ? Blocks.DEEPSLATE_TILES : Blocks.STONE_BRICKS).defaultBlockState());
                }
                for (int y = 0; y < 5; y++)
                    level.setBlockAndUpdate(base.offset(0, y, 7), Blocks.OAK_PLANKS.defaultBlockState());
                front = dummy(level, 0, 4);
                flank = dummy(level, 3.5, 8);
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
        if (world == 404 || world == 427) mc.options.keyRight.setDown(world == 404);
        switch (world) {
            case 20, 165, 396, 516 -> {
                KeyMapping.set(key, true);
                KeyMapping.click(key);
            }
            case 131, 334, 468, 529 -> KeyMapping.set(key, false);
            case 156 -> cancelMana = mc.player.getData(PlayerMana.MANA);
            case 373 -> {
                fullMana = mc.player.getData(PlayerMana.MANA);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    settlement = "targets=" + front.getHealth() + "/" + flank.getHealth();
                    damage = front.getHealth() == 9 && flank.getHealth() == 9 && !front.isOnFire() && !flank.isOnFire();
                    front.discard();
                    flank.discard();
                    p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                            .withMastery(Spell.School.FIRE, new ChantMastery(THRESHOLD, THRESHOLD, 0)));
                    PlayerSpells.sync(p);
                });
            }
            case 498 -> {
                shortMana = mc.player.getData(PlayerMana.MANA);
                displacement = Math.abs(mc.player.getX() - base.getX() - .5);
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
            case 561 -> mc.options.hideGui = true;
            case 582, 639 -> {
                boolean hidden = world == 639;
                server.execute(() -> {
                    var level = server.overworld();
                    var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
                    other.setPos(Vec3.atBottomCenterOf(base.offset(9, 0, 11)));
                    other.setYRot(90);
                    other.setXRot(0);
                    if (hidden) {
                        for (int x = -8; x <= 8; x++) for (int y = 0; y < 9; y++)
                            level.setBlockAndUpdate(base.offset(x, y, 2), Blocks.STONE.defaultBlockState());
                    }
                    FlamethrowerEntity.launch(other);
                });
            }
            case 694 -> {
                boolean pass = CAPTURES.containsAll(Set.of("first", "third", "flight", "impact", "side", "silent",
                        "cancelled", "after", "covered", "third-flight", "side-wide", "third-wide", "side-before", "covered-after")) && damage && displacement > 2
                        && cancelMana == 100 && fullMana == 88 && shortMana == 76 && mc.player.getData(PlayerMana.MANA) == 64
                        && mc.level.getBlockState(base.offset(0, 1, 7)).is(Blocks.OAK_PLANKS)
                        && mc.level.getEntitiesOfClass(FlamethrowerEntity.class, mc.player.getBoundingBox().inflate(32)).isEmpty();
                finish(mc, (pass ? "PASS" : "FAIL") + " key, cancel, first, third, silent, hit, side, obstruction, cleanup");
            }
        }
    }

    private static Villager dummy(ServerLevel level, double x, double z) {
        var villager = new Villager(EntityType.VILLAGER, level);
        villager.setPos(Vec3.atBottomCenterOf(base).add(x, 0, z));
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
        var shots = mc.level.getEntitiesOfClass(FlamethrowerEntity.class, mc.player.getBoundingBox().inflate(32));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        String picture = null;
        if (world > 10 && world < 20) picture = "before";
        if (world < 131 && progress > .56) picture = "gather";
        if (world > 154 && world < 165 && progress < 0 && shot == null) picture = "cancelled";
        if (world > 165 && world < 326 && progress > .84 && progress < .95) picture = "first";
        if (world > 396 && world < 456 && progress > .76 && progress < .95) picture = "third";
        if (world > 566 && world < 580 && shot == null) picture = "side-before";
        if (world > 623 && world < 635 && shot == null) picture = "after";
        if (world > 682 && shot == null) picture = "covered-after";
        if (shot != null) {
            int age = shot.age();
            if (age >= 9 && age <= 14) {
                if (world < 370) picture = "flight";
                else if (world < 495) picture = "third-flight";
                else if (world < 557) picture = "silent";
                else if (world < 634) picture = "side";
                else picture = "covered";
            } else if (age >= 17 && age <= 23) {
                if (world < 370) picture = "impact";
                else if (world < 495) picture = "third-wide";
                else if (world > 580 && world < 634) picture = "side-wide";
            }
        }
        boolean still = picture != null && CAPTURES.add(picture);
        boolean record = Boolean.getBoolean("mushoku.spray.record") && world > recorded && world >= 15 && world <= 685;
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
                + " " + (shot == null ? "-" : shot.position() + " age=" + shot.age()) + " " + picture);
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
