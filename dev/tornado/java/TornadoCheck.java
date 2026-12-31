package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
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

/** A disposable flat world. Cycle real key mappings, then observe a second caster over the same ground. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class TornadoCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.tornado.report"));
    private static final Set<String> VIEWS = new HashSet<>();
    private static final List<String> LOG = new ArrayList<>();
    private static final List<Integer> COOLDOWNS = new ArrayList<>();
    private static final InputConstants.Key R = InputConstants.getKey("key.keyboard.r");
    private static final InputConstants.Key ALT = InputConstants.getKey("key.keyboard.left.alt");
    private static boolean started, done, selected, cancelled, observed;
    private static volatile boolean ready, settled;
    private static int ticks, t, stage, since;
    private static BlockPos base;
    private static final SpellMode[] SKY = {SpellMode.RAIN, SpellMode.CLEAR, SpellMode.THUNDER, SpellMode.SNOW};

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.TORNADO) && v.data().bar().equals(List.of(Spell.TORNADO));
        if (event.payload instanceof SpellUiPackets.Cooldown cd && cd.spell().toString().equals(Spell.TORNADO))
            COOLDOWNS.add(cd.duration());
    }

    private static void press() {
        KeyMapping.set(R, true);
        KeyMapping.click(R);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 4300) { finish(mc, "FAIL timeout " + t + " stage " + stage); return; }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Tornado", GameType.SURVIVAL, false, Difficulty.NORMAL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Tornado", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(7500);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
                level.setWeatherParameters(20000, 20000, false, false);
                level.setRainLevel(0);
                level.setThunderLevel(0);
                for (int z = -2; z < 57; z++) {
                    for (int x = -20; x <= 20; x++) {
                        var floor = Math.abs(x) == 3 ? Blocks.SPRUCE_PLANKS
                                : Math.abs(x) <= 2 ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK;
                        level.setBlock(base.offset(x, -1, z), floor.defaultBlockState(), 2);
                    }
                    if (z % 8 == 0 && z > 0) for (int x : new int[]{-6, 6}) {
                        var post = base.offset(x, 0, z);
                        for (int i = 0; i < 3; i++) level.setBlock(post.above(i), Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
                        level.setBlock(post.above(3), Blocks.LANTERN.defaultBlockState(), 2);
                    }
                }
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 3.25f);
                PlayerMana.setCap(player, 200);
                PlayerMana.fill(player);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s wind_tornado");
                ready = true;
            });
        }
        if (!ready || !selected || mc.screen != null || t == 0 && ClientMana.current().orElse(0) != 200) return;
        mc.setWindowActive(true);
        t++;
        var sky = TornadoView.of(mc.level);
        var id = mc.player.getUUID();
        mc.player.setYRot(0);
        mc.player.setXRot(stage == 0 ? 3.25f : -16);
        if (stage == 0) {
            if (t == 40 || t == 110) press();
            if (t == 82) KeyMapping.set(R, false);
            if (t == 105) cancelled = !sky.active() && ClientMana.current().orElse(-1) == 200 && COOLDOWNS.isEmpty();
            if (t == 177) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (t == 226) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            if (t == 280) mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (t == 355) KeyMapping.click(ALT);  // must not alter the locked choice
            if (t > 590) { finish(mc, "FAIL full cast"); return; }
        }
        if (stage < 4 && sky.mode() == SKY[stage]) {
            KeyMapping.set(R, false);
            since = t;
            stage++;
            LOG.add("cast " + stage + " " + sky);
            if (stage == 1) server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                long n = ChantMastery.THRESHOLD;
                p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WIND,
                        new ChantMastery(n, n, n)));
                PlayerSpells.sync(p);
            });
            if (stage == 4) server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                var level = p.serverLevel();
                var ground = base.south(15);
                level.tickPrecipitation(ground);
                settled = p.getData(PlayerMana.MANA) == 0 && level.getBlockState(ground).is(Blocks.SNOW)
                        && PlayerSpells.current(p).mastery(Spell.School.WIND).silent() == ChantMastery.THRESHOLD + 3;
            });
        }
        int elapsed = t - since;
        if (stage >= 1 && stage <= 3) {
            if (elapsed == 161) KeyMapping.click(ALT);
            if (elapsed >= 165) mc.player.setXRot(3.25f);
            if (elapsed == 180) press();
            if (elapsed > 225) { finish(mc, "FAIL next mode " + stage + " " + sky); return; }
        }
        if (stage == 4 && elapsed > 977 && !sky.active() && !observed) {
            observed = true;
            if (mc.level.isRaining() || mc.level.isThundering()) { finish(mc, "FAIL weather leaked"); return; }
            server.execute(() -> {
                var caster = new FakePlayer(server.overworld(), new GameProfile(UUID.randomUUID(), "WindBystander"));
                caster.setPos(Vec3.atBottomCenterOf(base.south(30).above(4)));
                caster.setXRot(90);
                TornadoWeather.cast(caster, SpellMode.CLEAR);
            });
        }
        if (stage == 4 && elapsed > 1070) {
            boolean pass = cancelled && settled && observed && sky.mode() == SpellMode.CLEAR
                    && COOLDOWNS.equals(List.of(60, 100, 100, 100)) && ClientMana.current().orElse(-1) == 0
                    && VIEWS.containsAll(List.of("cancel", "third", "face", "hand", "drift", "before",
                            "rise", "column", "rain", "spin", "clear", "thunder", "snow", "late", "restored", "observer"));
            finish(mc, pass ? "PASS" : "FAIL");
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || done || t < 15 || mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.tornadoProgress(mc.player, partial);
        var sky = TornadoView.of(mc.level);
        double age = sky.active() ? mc.level.getGameTime() - sky.born() + partial : -1;
        String picture = null;
        if (stage == 0) {
            if (t > 94 && t < 109 && progress < 0) picture = "cancel";
            if (t > 197 && t < 226 && progress > .1) picture = "third";
            if (t > 252 && t < 280 && progress > .3) picture = "face";
            if (t > 312 && t < 343 && progress > .4) picture = "hand";
            if (t > 365 && t < 410 && progress > .5) picture = "drift";
            if (t > 465 && t < 501 && progress > .8) picture = "before";
        } else if (stage == 1 && sky.mode() == SpellMode.RAIN) {
            if (age >= 10 && age < 18) picture = "rise";
            if (age >= 30 && age < 40) picture = "column";
            if (age >= 70 && age < 91) picture = "rain";
            if (age >= 105 && age < 131) picture = "spin";
        } else if (stage == 2 && sky.mode() == SpellMode.CLEAR && age >= 80 && age < 118) picture = "clear";
        else if (stage == 3 && sky.mode() == SpellMode.THUNDER && age >= 80 && age < 118) picture = "thunder";
        else if (stage == 4) {
            if (sky.mode() == SpellMode.SNOW && age >= 80 && age < 110) picture = "snow";
            if (sky.mode() == SpellMode.SNOW && age >= 911 && age < 932) picture = "late";
            if (!sky.active() && t - since > 962 && t - since < 978) picture = "restored";
            if (observed && sky.mode() == SpellMode.CLEAR && age >= 60 && age < 84) picture = "observer";
        }
        if (picture == null || !VIEWS.add(picture)) return;
        try (var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(REPORT.resolveSibling(picture + ".png"));
        }
        LOG.add(t + " " + picture + " age=" + age + " progress=" + progress + " mode=" + sky.mode()
                + " mana=" + ClientMana.current().orElse(-1) + " camera=" + mc.options.getCameraType()
                + " rain=" + mc.level.isRaining() + " thunder=" + mc.level.isThundering());
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
        Files.writeString(REPORT, status + " cancelled=" + cancelled + " settled=" + settled + " cooldown="
                + COOLDOWNS + " observer=" + observed + " frames=" + VIEWS);
        mc.stop();
    }
}
