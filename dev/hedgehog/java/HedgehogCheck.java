package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.registry.ModItems;
import com.azhi.mushoku.client.ClientMana;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import com.azhi.mushoku.magic.core.earth.HedgehogPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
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
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Script the real key binding and a crossing shot in a fresh, disposable flat world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class HedgehogCheck {
    private static final boolean SIDE_ONLY = Boolean.getBoolean("mushoku.hedgehog.sideOnly");
    private static final boolean NARROW_STUDY = Boolean.getBoolean("mushoku.hedgehog.narrowStudy");
    private static final Path REPORT = Path.of(System.getProperty("mushoku.hedgehog.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, maxSpikes, frames;
    private static BlockPos base;
    private static int recorded;
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();

    private static final ArrayList<Cow> TARGETS = new ArrayList<>();
    private static volatile boolean learned, hit;
    private static int flightFrames, riseFrames, observed;
    private static double sideError = Double.POSITIVE_INFINITY;
    private static double minSky = 1;
    private static int nearFrames, visibleStone, bookWait;

    private static SpellView view;
    private static SpellUiPackets.Outcome study;

    @SubscribeEvent public static void book(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View update) view = update.data();
        if (event.payload instanceof SpellUiPackets.Result result) study = result.outcome();
    }

    private static boolean click(Minecraft mc, String key) {
        var text = Component.translatable("ui." + Mushoku.MOD_ID + "." + key).getString();
        var button = mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.visible && b.active && b.getMessage().getString().equals(text)).findFirst();
        button.ifPresent(Button::onPress);
        return button.isPresent();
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
            var settings = new LevelSettings("Hedgehog", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Hedgehog", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            var id = mc.player.getUUID();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                var level = player.serverLevel();
                level.setDayTime(3500);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 3.6f);
                if (!SIDE_ONLY) player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.EARTH_BOOK.toStack());
                for (int x : new int[]{0, -3, 3, 6}) {
                    var cow = EntityType.COW.create(level);
                    cow.setNoAi(true);
                    cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                    cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    cow.setHealth(100);
                    cow.setPos(Vec3.atBottomCenterOf(base.offset(x, 0, 15)));
                    level.addFreshEntity(cow);
                    TARGETS.add(cow);
                }
                if (SIDE_ONLY) world = 377;
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        if (world == 11 && (!mc.player.getMainHandItem().is(ModItems.EARTH_BOOK.get()) || mc.screen != null)) return;
        // Wait for an actual Open response. The integrated server can be several ticks behind.
        if (world == 19 && mc.screen == null) {
            if (++bookWait % 30 == 0) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            return;
        }
        if (world == 43) {
            if (study == null) return;
            if (study != SpellUiPackets.Outcome.LEARNED || !view.selected().orElse("").equals(Spell.HEDGEHOG)) {
                finish(mc, "FAIL Earth book did not teach " + Spell.HEDGEHOG + " result=" + study
                        + " selected=" + view.selected());
                return;
            }
        }
        if (world == 51 && !learned) return;
        if (world == 51 && NARROW_STUDY) {
            finish(mc, "PASS narrow study=" + study + " selected=" + view.selected().orElseThrow());
            return;
        }
        if (world == 59 && mc.screen == null) return;
        world++;
        mc.player.setXRot(3.6f);
        mc.player.setYRot(0);
        if (world == 12) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        if (world == 20) {
            if (mc.screen == null || !mc.screen.getClass().getSimpleName().equals("PrimerScreen")) {
                finish(mc, "FAIL page turn before the book opened");
                return;
            }
            // Follow the synced book order. A new lower-rank spell can move this chapter.
            var chapters = view.inSchool(Spell.School.EARTH);
            int chapter = chapters.indexOf(view.find(Spell.HEDGEHOG).orElseThrow());
            if (chapter < 0) throw new AssertionError("Missing Earth Hedgehog chapter");
            boolean narrow = mc.screen.width < 390;
            if (NARROW_STUDY && !narrow) {
                finish(mc, "FAIL expected single-page layout, width=" + mc.screen.width);
                return;
            }
            // Single-page books start on the description. Learning is on the right page.
            int turns = narrow ? chapter * 2 + 1 : chapter;
            System.out.println("Earth Hedgehog chapter " + (chapter + 1) + "/" + chapters.size()
                    + " width=" + mc.screen.width + " turns=" + turns);
            for (int page = 0; page < turns; page++) {
                if (!click(mc, "next")) {
                    finish(mc, "FAIL Earth book stopped after " + page + " turns");
                    return;
                }
            }
        }
        if (world == 32 && !click(mc, "learn")) {
            finish(mc, "FAIL no active Learn button on Earth Hedgehog page, width=" + mc.screen.width);
            return;
        }
        if (world == 44) {
            mc.setScreen(null);
            var id = mc.player.getUUID();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                var progress = PlayerSpells.current(player);
                learned = Spell.HEDGEHOG.equals(progress.selected()) && progress.practice(Spell.School.EARTH) == 0;
                player.setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            });
        }
        if (world == 52) KeyMapping.click(InputConstants.getKey("key.keyboard.k"));
        if (world == 66) mc.setScreen(null);
        if (world == 74 || world == 120) {
            KeyMapping.set(InputConstants.getKey("key.keyboard.r"), true);
            KeyMapping.click(InputConstants.getKey("key.keyboard.r"));
        }
        if (world == 100 || world == 367) KeyMapping.set(InputConstants.getKey("key.keyboard.r"), false);
        if (world == 222) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (world == 307) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (world == 405) server.execute(() -> {
            hit = TARGETS.stream().map(Cow::getHealth).toList().equals(java.util.List.of(76f, 76f, 76f, 100f));
            System.out.println("Hedgehog health " + TARGETS.stream().map(Cow::getHealth).toList());
        });
        if (world == 415) {
            mc.options.hideGui = true;
            server.execute(() -> {
                var level = server.overworld();
                var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Crossing"));
                other.setPos(Vec3.atBottomCenterOf(base.offset(19, 0, 9)));
                other.setYRot(90);
                // The bottom touches first. Aim the centre one stone radius above the requested mark.
                other.setXRot((float) Math.toDegrees(Math.atan2(other.getEyeHeight() - HedgehogPlan.STONE_RADIUS, 19)));
                EarthHedgehogEntity.launch(other);
            });
        }
        if (world == 482) {
            if (!SIDE_ONLY && (minSky < .7 || nearFrames == 0 || visibleStone < 1000)) {
                finish(mc, "FAIL first-person launch obscured: sky=" + minSky + " near=" + nearFrames
                        + " stone=" + visibleStone);
                return;
            }
            boolean playerPass = learned && hit && ClientMana.current().orElse(-1) == 65 && maxSpikes >= 97
                    && CAPTURES.containsAll(Set.of("PrimerScreen", "MagicPanel", "first", "third", "cancelled",
                    "flight", "burst", "after"));
            boolean pass = (SIDE_ONLY || playerPass) && sideError < .05 && riseFrames > 0 && observed > 0
                    && CAPTURES.containsAll(Set.of("side", "field", "clear"));
            if (sideError >= .05) {
                finish(mc, "FAIL side shot missed camera centre by " + sideError);
                return;
            }
            finish(mc, (pass ? "PASS" : "FAIL") + (SIDE_ONLY ? " side-only" :
                    " study=" + learned + " hits=" + hit + " mana=" + ClientMana.current()) + " sideError=" + sideError
                    + " sky=" + minSky + " near=" + nearFrames + " stone=" + visibleStone
                    + " flight=" + flightFrames + " rise=" + riseFrames + " bystander=" + observed);
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done || world < 5) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(EarthHedgehogEntity.class, mc.player.getBoundingBox().inflate(64));
        var shot = shots.isEmpty() ? null : shots.getFirst();
        String picture = null;
        if ((world >= 27 && world <= 31 || world >= 60 && world <= 65) && mc.screen != null)
            picture = mc.screen.getClass().getSimpleName();
        if (world > 106 && world < 119 && progress < 0 && shot == null && ClientMana.current().orElse(-1) == 100)
            picture = "cancelled";
        if (world > 198 && world < 220 && progress > .3) picture = "gather";
        if (world > 265 && world < 301 && progress > .55) picture = "third";
        if (world > 325 && world < 348 && progress > .8) picture = "first";
        if (world > 408 && world < 415 && shot == null) picture = "after";
        if (world > 468 && shot == null) picture = "clear";
        if (shot != null) {
            if (shot.field() == null) {
                flightFrames++;
                if (world < 400 && shot.distanceToSqr(mc.player) < 25) {
                    // Read the actual frame. An entity spawned at the camera can fill the whole
                    // viewport for a single tick even when every server-side assertion passes.
                    nearFrames++;
                    try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                        int blue = 0, total = 0, stone = 0;
                        int w = image.getWidth(), h = image.getHeight();
                        for (int y = h / 18; y < h / 4; y += 4) for (int x = w / 8; x < w * 7 / 8; x += 4) {
                            int rgb = image.getPixelRGBA(x, y);
                            if ((rgb >> 16 & 255) > (rgb & 255) + 20) blue++;
                            total++;
                        }
                        minSky = Math.min(minSky, (double) blue / total);
                        for (int y = h / 3; y < h * 2 / 3; y += 2) for (int x = w * 2 / 5; x < w * 3 / 5; x += 2) {
                            int rgb = image.getPixelRGBA(x, y);
                            int r = rgb & 255, g = rgb >> 8 & 255, b = rgb >> 16 & 255;
                            if (r > 1.2 * g && g > 1.2 * b && r > 65) stone++;
                        }
                        visibleStone = Math.max(visibleStone, stone);
                    }
                }
                if (world < 400 && shot.getZ() - base.getZ() > 6) picture = "flight";
                if (world > 415 && Math.abs(shot.getX() - (base.getX() + .5)) < 4) picture = "side";
            } else {
                var field = shot.field();
                if (world > 415) sideError = Math.abs(field.origin().x - (base.getX() + .5));
                double age = mc.level.getGameTime() - field.born() + partial;
                maxSpikes = Math.max(maxSpikes, field.spikes().size());
                if (age > 2 && age < 9) {
                    riseFrames++;
                    picture = world < 400 ? "rise" : "side-rise";
                }
                if (age >= 11 && age <= 21) {
                    if (world > 415) observed++;
                    picture = world < 400 ? "burst" : "field";
                }
            }
        }
        boolean still = picture != null && CAPTURES.add(picture);
        boolean record = Boolean.getBoolean("mushoku.hedgehog.record") && world > recorded && world >= 80 && world <= 475;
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
                + " " + (shot == null ? "-" : shot.position() + " stop=" + (shot.field() == null ? -1 : shot.field().born())) + " " + picture);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + frames + " maxSpikes=" + maxSpikes + " views=" + CAPTURES);
        mc.stop();
    }
}
