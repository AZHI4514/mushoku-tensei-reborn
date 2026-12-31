package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.client.vfx.IcicleEdgeRenderer;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Fresh flat world. Exercise real R, the owner HUD and a crossing blade seen by a bystander. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class EdgeCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.edge.report"));
    private static final Set<String> VIEWS = new HashSet<>();
    private static final java.util.Map<String, com.mojang.blaze3d.platform.NativeImage> FRAMES =
            new java.util.LinkedHashMap<>();
    private static final List<String> LOG = new ArrayList<>();
    private static boolean started, done, selected, cooldown;
    private static volatile boolean ready, broken;
    private static volatile int drops;
    private static int ticks, t;
    private static BlockPos base;
    private static final float PITCH = (float) Math.toDegrees(Math.atan(.16));

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.ICICLE_EDGE)
                    && v.data().bar().equals(List.of(Spell.ICICLE_EDGE));
        if (event.payload instanceof SpellUiPackets.Cooldown cd)
            cooldown = cd.spell().toString().equals(Spell.ICICLE_EDGE) && cd.duration() == 10;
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
            var settings = new LevelSettings("Edge", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Edge", settings, new WorldOptions(235711L, false, false),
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
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, -PITCH);
                for (int x = -7; x <= 7; x++) for (int y = 0; y <= 5; y++) {
                    var state = (x % 5 == 0 && y != 1 || y == 5) ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_PLANKS;
                    level.setBlockAndUpdate(base.offset(x, y, 16), state.defaultBlockState());
                }
                // The rising blade crosses four adjacent rows, then the facade flush against stone.
                for (int x = -4; x <= 4; x++) for (int z = 12; z <= 15; z++)
                    level.setBlockAndUpdate(base.offset(x, z == 15 ? 4 : 3, z),
                            (z == 14 ? Blocks.GLASS : Blocks.BIRCH_PLANKS).defaultBlockState());
                for (int x = -7; x <= 7; x++)
                    level.setBlockAndUpdate(base.offset(x, 4, 17), Blocks.STONE.defaultBlockState());
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s water_icicle_edge");
                ready = true;
            });
        }
        if (!ready || !selected || t == 0 && ClientMana.current().orElse(0) != 100) return;
        mc.setWindowActive(true);
        t++;
        if (t < 272) {
            mc.player.setXRot(-PITCH);
            mc.player.setYRot(0);
        }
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
            var id = mc.player.getUUID();
            server.execute(() -> {
                var level = server.overworld();
                broken = true;
                for (int x = -4; x <= 4; x++) {
                    for (int z = 12; z <= 15; z++) {
                        var cell = level.getBlockState(base.offset(x, z == 15 ? 4 : 3, z));
                        broken &= Math.abs(x) <= 2 ? cell.isAir() : cell.is(z == 14 ? Blocks.GLASS : Blocks.BIRCH_PLANKS);
                    }
                    var face = level.getBlockState(base.offset(x, 4, 16));
                    broken &= Math.abs(x) <= 2 ? face.isAir() : face.is(Blocks.SPRUCE_PLANKS);
                    broken &= level.getBlockState(base.offset(x, 4, 17)).is(Blocks.STONE);
                }
                drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(base.offset(0, 3, 14)).inflate(6),
                        e -> e.getItem().is(Items.BIRCH_PLANKS)).stream().mapToInt(e -> e.getItem().getCount()).sum();
                level.setBlockAndUpdate(base.above(4), Blocks.STONE.defaultBlockState());
                var player = server.getPlayerList().getPlayer(id);
                player.connection.teleport(base.getX() + .5, base.getY() + 5, base.getZ() + .5, 0, 25);
                for (int y = 0; y < 3; y++) for (int z = 6; z <= 10; z++)
                    level.setBlockAndUpdate(base.offset(7, y, z), Blocks.RED_TERRACOTTA.defaultBlockState());
            });
        }
        if (t == 292) {
            server.execute(() -> {
                var level = server.overworld();
                var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "IceObserver"));
                other.setPos(Vec3.atBottomCenterOf(base.offset(-9, 3, 8)));
                other.setYRot(-90);
                other.setXRot(PITCH);
                IcicleEdgeEntity.launch(other);
            });
        }
        if (t == 340) {
            boolean pass = broken && drops == 15 && selected && cooldown && ClientMana.current().orElse(0) == 88
                    && VIEWS.containsAll(List.of("cancel", "hand", "third", "flight", "shatter", "after",
                            "side-flight", "side-shatter", "clear"));
            finish(mc, (pass ? "PASS" : "FAIL") + " drops=" + drops + " broken=" + broken + " selection=" + selected
                    + " cooldown=" + cooldown + " mana=" + ClientMana.current());
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (t < 5 || done || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.edgeProgress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(IcicleEdgeEntity.class, mc.player.getBoundingBox().inflate(48));
        String view = null;
        if (t > 55 && t < 70 && progress < 0 && shots.isEmpty() && ClientMana.current().orElse(0) == 100)
            view = "cancel";
        if (progress > .45 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) view = "third";
        if (progress > .88 && mc.options.getCameraType() == CameraType.FIRST_PERSON) view = "hand";
        if (t > 261 && t < 271 && shots.isEmpty()) view = "after";
        if (t > 322 && shots.isEmpty()) view = "clear";
        if (shots.size() == 1) {
            var edge = shots.getFirst();
            boolean shatter = edge.stopped() >= 0;
            boolean side = t >= 272;
            var start = Vec3.atBottomCenterOf(side ? base.offset(-9, 3, 8) : base).add(0, mc.player.getEyeHeight(), 0);
            var direction = (side ? new Vec3(1, -.16, 0) : new Vec3(0, .16, 1)).normalize();
            var expected = start.add(direction.scale(edge.distance()));
            var f = edge.aim().forward();
            if (!edge.position().closerThan(expected, .002)
                    || edge.distance() > 0 && !direction.closerThan(new Vec3(f.x(), f.y(), f.z()), .0001)
                    || shatter && Math.abs(edge.distance() - (side ? 15.5 : 16.5) * Math.hypot(1, .16)) > .001) {
                finish(mc, "FAIL tilted edge " + edge.position() + " vs " + expected + " " + edge.distance() + " " + f);
                return;
            }
            double age = shatter ? mc.level.getGameTime() - edge.stopped() + partial
                    : edge.distance() / 1.6 - 1 + partial;
            var label = (t < 272 ? "" : "side-") + (shatter ? "shatter" : "flight");
            var window = EdgeFrames.window(age);
            if (window != null) view = label + window;
            LOG.add(t + " " + label + " " + age + " " + edge.position() + " " + edge.distance()
                    + " angle=" + IcicleEdgeRenderer.rotation(edge, partial));
        }
        if (view == null || !VIEWS.add(view)) return;
        LOG.add("capture " + t + " " + view + " " + progress + " " + ClientMana.current());
        // Do not stall the crossing to encode full-resolution PNGs.
        FRAMES.put(view, Screenshot.takeScreenshot(mc.getMainRenderTarget()));
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        for (var frame : FRAMES.entrySet()) {
            try (var image = frame.getValue()) {
                image.writeToFile(REPORT.resolveSibling(frame.getKey() + ".png"));
            }
        }
        FRAMES.clear();
        Files.write(REPORT.resolveSibling("frames.txt"), LOG);
        Files.writeString(REPORT, result + " " + VIEWS);
        mc.stop();
    }
}
