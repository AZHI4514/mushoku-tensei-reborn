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

/** Fresh flat world. Exercise real R, the owner HUD and a second caster's sand wall. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SandstormCheck {
    private static final boolean WALL_ONLY = Boolean.getBoolean("mushoku.sandstorm.wallOnly");
    private static final Path REPORT = Path.of(System.getProperty("mushoku.sandstorm.report"));
    private static final Set<String> VIEWS = new HashSet<>();
    private static final List<String> LOG = new ArrayList<>();
    private static boolean started, done, selected, cooldown;
    private static volatile boolean ready, settled;
    private static boolean cancelled, entered, covered, left, observer;
    private static int ticks, t;
    private static BlockPos base;
    private static SandstormView storm, other;

    @SubscribeEvent public static void cloud(SandstormView.Received event) {
        if (storm == null) storm = event.view;
        else other = event.view;
        LOG.add("snapshot " + event.view);
    }

    // An open avenue, two distant gates and a small glass shelter make depth and coverage measurable.
    private static void build(net.minecraft.server.level.ServerLevel level) {
        for (int z = -6; z <= 60; z++) {
            for (int x = -31; x <= 31; x++) {
                var block = Math.abs(x) == 3 ? Blocks.RED_SANDSTONE : Math.abs(x) < 3
                        ? Blocks.SMOOTH_SANDSTONE : (x * x + z * 7) % 13 == 0 ? Blocks.SANDSTONE : Blocks.SAND;
                level.setBlock(base.offset(x, -1, z), block.defaultBlockState(), 2);
            }
        }
        for (int z : new int[]{14, 34, 50}) {
            for (int x : new int[]{-24, -12, 0, 12, 24}) {
                if (z == 14 && Math.abs(x) != 24) continue;
                for (int dx = -5; dx <= 5; dx++) {
                    for (int y = 0; y <= 9; y++) {
                        if (Math.abs(dx) < 4 && y < 7 && Math.abs(dx) + y < 9) continue;
                        var stone = y == 8 || y == 2 ? Blocks.RED_TERRACOTTA
                                : y == 0 || y == 9 ? Blocks.CUT_SANDSTONE : Blocks.SANDSTONE;
                        level.setBlock(base.offset(x + dx, y, z), stone.defaultBlockState(), 2);
                    }
                }
            }
        }
        for (int x = 6; x <= 10; x++) for (int z = 20; z <= 24; z++)
            level.setBlock(base.offset(x, 3, z), Blocks.GLASS.defaultBlockState(), 2);
        for (int y = 0; y < 3; y++)
            level.setBlock(base.offset(2, y, 26), Blocks.BLUE_CONCRETE.defaultBlockState(), 2);
    }

    private static void move(Minecraft mc, int x, int z) {
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> server.getPlayerList().getPlayer(id).connection.teleport(
                base.getX() + x + .5, base.getY(), base.getZ() + z + .5, 0, -5));
    }

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.SANDSTORM)
                    && v.data().bar().equals(List.of(Spell.SANDSTORM));
        if (event.payload instanceof SpellUiPackets.Cooldown cd)
            cooldown = cd.spell().toString().equals(Spell.SANDSTORM) && cd.duration() == 60;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 3700) {
            finish(mc, "FAIL timeout " + t);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Sandstorm", GameType.SURVIVAL, false, Difficulty.NORMAL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Sandstorm", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(9800);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
                build(level);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 3.09f);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s earth_sandstorm");
                ready = true;
            });
        }
        if (!ready || !selected || mc.screen != null || t == 0 && ClientMana.current().orElse(0) != 100) return;
        mc.setWindowActive(true);
        t++;
        var key = InputConstants.getKey("key.keyboard.r");
        mc.player.setYRot(0);
        mc.player.setXRot(storm == null ? 3.09f : -5);
        if (WALL_ONLY) {
            if (t == 40) {
                var id = mc.player.getUUID();
                server.execute(() -> SandstormField.activate(server.getPlayerList().getPlayer(id)));
            }
            if (storm != null && mc.level.getGameTime() - storm.born() > 111)
                finish(mc, VIEWS.contains("wall") ? "PASS" : "FAIL missing wall");
            return;
        }
        if (t >= 372 && t < 410) mc.player.setXRot(-70);
        if (t >= 410 && t < 446) mc.player.setXRot(70);
        if (t == 40 || t == 110) {
            KeyMapping.set(key, true);
            KeyMapping.click(key);
        }
        if (t == 83 || t == 518) KeyMapping.set(key, false);
        if (t == 105) cancelled = storm == null && ClientMana.current().orElse(0) == 100 && !cooldown;
        if (t == 192) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 238) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (t == 285) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (storm == null) return;
        long age = mc.level.getGameTime() - storm.born();
        if (age >= 130 && !entered) {
            entered = true;
            var id = mc.player.getUUID();
            server.execute(() -> {
                var caster = server.getPlayerList().getPlayer(id);
                settled = SandstormField.current(caster).equals(List.of(storm))
                        && PlayerSpells.current(caster).practice(Spell.School.EARTH) == 1
                        && caster.getData(PlayerMana.MANA) == 37;
            });
            move(mc, 0, 22);
        }
        if (age >= 255 && !covered) {
            covered = true;
            LOG.add("after exposure " + mc.player.getHealth());
            if (mc.player.getHealth() != 16) { finish(mc, "FAIL expected two self hits"); return; }
            move(mc, 8, 22);
        }
        if (age >= 375 && !left) {
            left = true;
            LOG.add("after shelter " + mc.player.getHealth());
            if (mc.player.getHealth() != 16) { finish(mc, "FAIL glass roof"); return; }
            move(mc, 0, 0);
        }
        if (age >= 1000 && !observer) {
            observer = true;
            server.execute(() -> {
                var caster = new FakePlayer(server.overworld(), new GameProfile(UUID.randomUUID(), "DustBystander"));
                caster.setPos(Vec3.atBottomCenterOf(base.south(39).above(3)));
                caster.setXRot(90);
                SandstormField.activate(caster);
            });
        }
        if (age >= 1090) {
            boolean pass = cancelled && settled && cooldown && ClientMana.current().orElse(-1) == 37
                    && mc.player.getHealth() == 16 && storm.owner().equals(mc.player.getUUID())
                    && other != null && !other.owner().equals(storm.owner())
                    && VIEWS.containsAll(List.of("cancel", "hand", "third", "face", "drift", "up", "down", "before", "rise", "front", "wall",
                            "inside", "wind", "roof", "outside", "last", "clear", "observer"));
            finish(mc, pass ? "PASS" : "FAIL");
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || done || t < 15 || mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        double age = storm == null ? -1 : mc.level.getGameTime() - storm.born() + partial;
        String picture = null;
        if (t > 94 && t < 109 && progress < 0) picture = "cancel";
        if (t > 213 && t < 238 && progress > .1) picture = "third";
        if (t > 252 && t < 285 && progress > .3) picture = "face";
        if (t > 312 && t < 343 && progress > .4) picture = "hand";
        if (t > 345 && t < 370 && progress > .5) picture = "drift";
        if (t > 388 && t < 410 && progress > .6) picture = "up";
        if (t > 426 && t < 446 && progress > .7) picture = "down";
        if (t > 457 && t < 502 && progress > .8) picture = "before";
        if (age >= 9 && age < 19) picture = "rise";
        if (age >= 25 && age < 34) picture = "front";
        if (age >= 64 && age < 110) picture = "wall";
        if (age >= 159 && age < 180) picture = "inside";
        if (age >= 203 && age < 230) picture = "wind";
        if (age >= 300 && age < 350) picture = "roof";
        if (age >= 430 && age < 480) picture = "outside";
        if (age >= 950 && age < 958) picture = "last";
        if (age >= 972 && age < 995) picture = "clear";
        if (other != null && age >= 1060 && age < 1085) picture = "observer";
        if (picture == null || !VIEWS.add(picture)) return;
        try (var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(REPORT.resolveSibling(picture + ".png"));
        }
        LOG.add(t + " " + picture + " age=" + age + " progress=" + progress + " hp=" + mc.player.getHealth()
                + " mana=" + ClientMana.current().orElse(-1) + " camera=" + mc.options.getCameraType()
                + " pitch=" + mc.player.getXRot() + " position=" + mc.player.position());
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
        Files.writeString(REPORT, status + " cancelled=" + cancelled + " settled=" + settled + " cooldown="
                + cooldown + " observer=" + observer + " frames=" + VIEWS);
        mc.stop();
    }
}
