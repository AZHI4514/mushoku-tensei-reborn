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

/** Fresh flat world. Exercise real R, the owner HUD and a crossing volley seen by a bystander. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IcicleCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.icicle.report"));
    private static final Set<String> VIEWS = new HashSet<>();
    private static final List<String> LOG = new ArrayList<>();
    private static boolean started, done, selected, cooldown;
    private static volatile boolean ready, broken;
    private static int ticks, t;
    private static BlockPos base;

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.ICICLE_BREAK)
                    && v.data().bar().equals(List.of(Spell.ICICLE_BREAK));
        if (event.payload instanceof SpellUiPackets.Cooldown cd)
            cooldown = cd.spell().toString().equals(Spell.ICICLE_BREAK) && cd.duration() == 10;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2400) {
            finish(mc, "FAIL timeout " + t);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Icicle", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Icicle", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(12800);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                for (int x = -7; x <= 7; x++) for (int y = 0; y <= 5; y++) {
                    var state = (x % 5 == 0 && y != 1 || y == 5) ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_PLANKS;
                    level.setBlockAndUpdate(base.offset(x, y, 16), state.defaultBlockState());
                }
                level.setBlockAndUpdate(base.offset(0, 1, 16), Blocks.RED_STAINED_GLASS.defaultBlockState());
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s water_icicle_break");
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
        if (t == 46 || t == 239) KeyMapping.set(key, false);
        if (t == 112) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 172) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (t == 272) {
            mc.options.hideGui = true;
            server.execute(() -> {
                var level = server.overworld();
                broken = level.getBlockState(base.offset(0, 1, 16)).isAir();
                for (int y = 0; y < 4; y++) for (int z = 9; z <= 13; z++)
                    level.setBlockAndUpdate(base.offset(8, y, z), Blocks.RED_TERRACOTTA.defaultBlockState());
                var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "IceObserver"));
                other.setPos(Vec3.atBottomCenterOf(base.offset(-8, 0, 11)));
                other.setYRot(-90);
                other.setXRot(0);
                IcicleBreakEntity.launch(other);
            });
        }
        if (t == 320) {
            boolean pass = broken && selected && cooldown && ClientMana.current().orElse(0) == 88
                    && VIEWS.containsAll(List.of("cancel", "hand", "third", "flight", "shatter", "after",
                            "side-flight", "side-shatter", "clear"));
            finish(mc, (pass ? "PASS" : "FAIL") + " broken=" + broken + " selection=" + selected
                    + " cooldown=" + cooldown + " mana=" + ClientMana.current());
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (t < 5 || done || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.icicleProgress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(IcicleBreakEntity.class, mc.player.getBoundingBox().inflate(48));
        String view = null;
        if (t > 55 && t < 70 && progress < 0 && shots.isEmpty() && ClientMana.current().orElse(0) == 100)
            view = "cancel";
        if (progress > .45 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) view = "third";
        if (progress > .88 && mc.options.getCameraType() == CameraType.FIRST_PERSON) view = "hand";
        if (t > 261 && t < 271 && shots.isEmpty()) view = "after";
        if (t > 302 && shots.isEmpty()) view = "clear";
        if (shots.size() == 1) {
            var wave = shots.getFirst().volley();
            if (wave != null) {
                boolean shatter = wave.finished() >= 0;
                if (wave.paths().size() != 7 || shatter && (wave.impact() == null
                        || wave.finished() - wave.fired() != 8 || wave.paths().stream().anyMatch(path ->
                        !path.hit() || !path.end().closerThan(wave.focus(), .001)))) {
                    finish(mc, "FAIL invalid synchronized volley " + wave);
                    return;
                }
                double age = mc.level.getGameTime() - (shatter ? wave.finished() : wave.fired()) + partial;
                var label = (t < 272 ? "" : "side-") + (shatter ? "shatter" : "flight");
                if (age >= 1 && age < 3) view = label + "-early";
                if (age >= 3 && age < 5.6) view = label;
                if (age >= 5.6 && age < 7.6) view = label + "-late";
                LOG.add(t + " " + label + " " + age + " " + wave.impact());
            }
        }
        if (view == null || !VIEWS.add(view)) return;
        LOG.add("capture " + t + " " + view + " " + progress + " " + ClientMana.current());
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
