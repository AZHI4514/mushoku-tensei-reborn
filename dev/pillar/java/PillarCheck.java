package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.magic.core.earth.PillarPlan;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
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

/** A real R press and an independent caster in a disposable world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class PillarCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.pillar.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();
    private static final boolean IMPACT_ONLY = Boolean.getBoolean("mushoku.pillar.impactOnly");
    private static boolean started, done, sawRock;
    private static volatile boolean ready, cancelled, struck, shielded;
    private static int ticks, world, recorded, frames;
    private static BlockPos base;
    private static Cow cow;

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2400) {
            finish(mc, "FAIL timed out");
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Pillar", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Pillar", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                var level = player.serverLevel();
                level.setDayTime(12700);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 3);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.PILLAR));
                cow = EntityType.COW.create(level);
                cow.setNoAi(true);
                cow.setPos(Vec3.atBottomCenterOf(base.south(18)));
                cow.setYRot(90);
                cow.setYBodyRot(90);
                cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                cow.setHealth(100);
                level.addFreshEntity(cow);
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        ++world;
        mc.player.setYRot(0);
        mc.player.setXRot(sawRock || IMPACT_ONLY ? -13 : 3);
        if (IMPACT_ONLY) {
            if (world == 30) server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                var caster = new FakePlayer(player.serverLevel(), new GameProfile(UUID.randomUUID(), "Impact"));
                caster.setPos(player.position());
                caster.setYRot(0);
                caster.setXRot(3);
                EarthPillarEntity.launch(caster);
            });
            if (world == 110) finish(mc, CAPTURES.containsAll(Set.of("impact", "after")) ? "PASS impact" : "FAIL impact");
            return;
        }
        var r = InputConstants.getKey("key.keyboard.r");
        if (world == 24 || world == 72) {
            KeyMapping.set(r, true);
            KeyMapping.click(r);
        }
        if (world == 50 || world == 245) KeyMapping.set(r, false);
        if (world == 63) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            cancelled = !PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 100
                    && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0;
        });
        if (world == 135) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (world == 199) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (world == 300) {
            mc.options.hideGui = true;
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                var level = player.serverLevel();
                struck = player.getData(PlayerMana.MANA) == 88 && PlayerSpells.current(player).practice(Spell.School.EARTH) == 1
                        && cow.getHealth() == 89 && level.getBlockState(base.south(18).below()).is(Blocks.GRASS_BLOCK);
                for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++)
                    level.setBlockAndUpdate(base.offset(i, 3, 18 + k), Blocks.GLASS.defaultBlockState());
            });
        }
        if (world == 325) server.execute(() -> {
            var level = server.overworld();
            var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ObserverShot"));
            other.setPos(Vec3.atBottomCenterOf(base.offset(10, 0, 18)));
            other.setYRot(90);
            other.setXRot(5);
            EarthPillarEntity.launch(other);
        });
        if (world == 380) server.execute(() -> shielded = cow.getHealth() == 89
                && server.overworld().getBlockState(base.offset(0, 3, 18)).is(Blocks.GLASS));
        if (world == 401) {
            boolean pass = cancelled && struck && shielded && CAPTURES.containsAll(Set.of("first", "third", "cancelled",
                    "floating", "forming", "ready", "fall", "impact", "after", "observer-forming", "observer", "roof"))
                    && mc.level.getEntitiesOfClass(EarthPillarEntity.class, mc.player.getBoundingBox().inflate(60)).isEmpty();
            finish(mc, (pass ? "PASS" : "FAIL") + " cancelled=" + cancelled + " hit=" + struck + " cover=" + shielded);
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done || world < 5) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(EarthPillarEntity.class, mc.player.getBoundingBox().inflate(64));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        String picture = null;
        if (world > 59 && world < 70 && progress < 0 && shot == null) picture = "cancelled";
        if (world > 118 && world < 130 && progress > .20) picture = "first";
        if (world > 174 && world < 188 && progress > .56) picture = "third";
        if ((IMPACT_ONLY && world > 96 || world > 292 && world < 299) && shot == null) picture = "after";
        if (world > 314 && world < 323 && shot == null) picture = "before-roof";
        if (shot != null) {
            sawRock = true;
            int age = shot.age();
            if (shot.impactAge() < 0) {
                if (world < 300) {
                    if (age >= 5 && age <= 7) picture = "floating";
                    if (age >= 10 && age <= 13) picture = "forming";
                    if (age >= 19 && age <= 22) picture = "ready";
                    if (age >= PillarPlan.GATHER + 9 && age <= PillarPlan.GATHER + 11) picture = "fall";
                } else if (age >= 9 && age <= 13) picture = "observer-forming";
                else if (age >= 17 && age <= 22) picture = "observer";
            } else if (age - shot.impactAge() >= 4 && age - shot.impactAge() <= 8) {
                picture = world < 300 ? "impact" : "roof";
            }
        }
        boolean still = picture != null && CAPTURES.add(picture);
        boolean record = Boolean.getBoolean("mushoku.pillar.record") && world > recorded && world >= 70 && world <= 396;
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
                + " " + (shot == null ? "-" : shot.position() + " age=" + shot.age() + " stop=" + shot.impactAge()
                + " height=" + (shot.getY() - base.getY())) + " " + picture);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + frames + " views=" + CAPTURES);
        mc.stop();
    }
}
