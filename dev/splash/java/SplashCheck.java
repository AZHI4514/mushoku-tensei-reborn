package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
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

/** A fresh offline flat world. Exercise R, both views, wet tracking, field priority and a survival victim. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SplashCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.splash.report"));
    private static final List<String> LOG = new ArrayList<>();
    private static final Set<String> VIEWS = new HashSet<>();
    private static int ticks, t, bursts;
    private static boolean started, done, selected, cooldown, sawWet, sawBind, released;
    private static long born;
    private static volatile boolean ready, firstFront, playerWet, denied, permitted;
    private static BlockPos base, center;
    private static final int[] targets = new int[3];
    private static Vec3 pinned;

    @SubscribeEvent public static void burst(SplashBurst.Received event) {
        if (bursts++ == 0) born = event.burst.born();
        LOG.add("burst " + t + " " + event.burst);
    }

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.WATER_SPLASH)
                    && v.data().bar().equals(List.of(Spell.WATER_SPLASH));
        if (event.payload instanceof SpellUiPackets.Cooldown cd && cd.spell().toString().equals(Spell.WATER_SPLASH))
            cooldown = cd.duration() == 10;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2000) {
            finish(mc, "FAIL timeout " + t);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Splash", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Splash", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null || mc.screen != null) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            center = base.south(11);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                var level = p.serverLevel();
                level.setDayTime(2400);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 4);
                for (int i = 0; i < targets.length; i++) {
                    var mob = EntityType.VILLAGER.create(level);
                    mob.setPos(Vec3.atBottomCenterOf(center.east(4 * (i - 1))));
                    mob.setNoAi(true);
                    mob.setPersistenceRequired();
                    level.addFreshEntity(mob);
                    targets[i] = mob.getId();
                }
                PlayerMana.setCap(p, 100);
                PlayerMana.fill(p);
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s water_splash");
                ready = true;
            });
        }
        if (!ready || !selected || t == 0 && ClientMana.current().orElse(0) != 100) return;
        mc.setWindowActive(true);
        t++;
        var key = InputConstants.getKey("key.keyboard.r");
        if (t == 24 || t == 74) {
            KeyMapping.set(key, true);
            KeyMapping.click(key);
        }
        if (t == 46 || t == 241) KeyMapping.set(key, false);
        if (t == 110) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 172) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (t == 264) {
            sawWet = !WaterFilm.wet(mc.player);
            for (int target : targets) {
                var entity = mc.level.getEntity(target);
                sawWet &= entity != null && WaterFilm.wet(entity);
            }
        }
        if (t == 284) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            var level = p.serverLevel();
            var dry = EntityType.VILLAGER.create(level);
            dry.setPos(Vec3.atBottomCenterOf(center.south(4)));
            dry.setNoAi(true);
            level.addFreshEntity(dry);
            firstFront = IcicleFieldCast.activate(p) && FieldFreeze.trapped(level.getEntity(targets[0]))
                    && !FieldFreeze.trapped(dry);
        });
        if (t == 299) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            var blocked = new FakePlayer(p.serverLevel(), new GameProfile(UUID.randomUUID(), "BlockedCaster"));
            blocked.setPos(Vec3.atBottomCenterOf(base.north(6)));
            blocked.setYRot(0);
            blocked.setXRot(0);
            playerWet = WaterSplashCast.activate(blocked) && WaterFilm.wet(p) && !WaterFilm.wet(blocked);
            IceSmashEntity.launch(blocked);
        });
        if (t == 317) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            // NeoForge FakePlayer denies all PvP. Prove the denial first, then model an
            // allowed attack on just the local survival player in this disposable world.
            denied = p.getHealth() == 20 && WaterFilm.wet(p) && !WaterFilm.frozen(p);
            var other = new FakePlayer(p.serverLevel(), new GameProfile(UUID.randomUUID(), "SplashCaster")) {
                @Override public boolean canHarmPlayer(Player target) { return target == p; }
            };
            other.setPos(Vec3.atBottomCenterOf(base.north(6)));
            other.setYRot(0);
            other.setXRot(0);
            permitted = other.canHarmPlayer(p) && IceSmashEntity.launch(other);
        });
        if (t == 336) LOG.add("survival hp=" + mc.player.getHealth() + " film=" + WaterFilm.wet(mc.player)
                + " frozen=" + WaterFilm.frozen(mc.player));
        if (t >= 318 && t < 382 && WaterFilm.frozen(mc.player)) {
            if (pinned == null) pinned = mc.player.position();
            sawBind = WaterFilm.wet(mc.player);
            mc.options.keyUp.setDown(true);
            mc.options.keyJump.setDown(true);
            if (mc.player.distanceToSqr(pinned) > .01) {
                finish(mc, "FAIL moved during bind");
                return;
            }
        }
        if (t == 384) {
            mc.options.keyUp.setDown(false);
            mc.options.keyJump.setDown(false);
            released = pinned != null && !WaterFilm.frozen(mc.player) && mc.player.distanceToSqr(pinned) > .3;
        }
        if (t == 401) {
            boolean pass = cooldown && sawWet && firstFront && bursts == 2 && playerWet && denied && permitted && sawBind && released
                    && ClientMana.current().orElse(0) == 88
                    && VIEWS.containsAll(List.of("cancel", "third", "hand", "crest", "spread", "film", "field", "bind", "free"));
            finish(mc, (pass ? "PASS" : "FAIL") + " wet=" + sawWet + " priority=" + firstFront + " bursts=" + bursts
                    + " player=" + playerWet + " denied=" + denied + " permitted=" + permitted + " bind=" + sawBind + " released=" + released
                    + " cooldown=" + cooldown + " mana=" + ClientMana.current());
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (t < 5 || done || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.splashProgress(mc.player, partial);
        double age = mc.level.getGameTime() - born + (double) partial;
        String view = null;
        if (t > 55 && t < 70 && progress < 0 && bursts == 0 && ClientMana.current().orElse(0) == 100) view = "cancel";
        if (progress > .45 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) view = "third";
        if (progress > .9 && mc.options.getCameraType() == CameraType.FIRST_PERSON) view = "hand";
        if (bursts == 1 && age >= 4 && age < 8) view = "crest";
        if (bursts == 1 && age >= 9 && age < 14) view = "spread";
        if (t >= 265 && t < 282 && sawWet) view = "film";
        if (t >= 288 && t < 294 && firstFront) view = "field";
        if (t >= 336 && t < 358 && WaterFilm.frozen(mc.player)) view = "bind";
        if (t > 385 && released) view = "free";
        if (view == null || !VIEWS.add(view)) return;
        LOG.add("capture " + t + " " + view + " p=" + progress + " age=" + age + " " + ClientMana.current());
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(view + ".png"));
        }
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("frames.txt"), LOG);
        Files.writeString(REPORT, result + " " + VIEWS);
        mc.stop();
    }
}
