package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.client.ui.MagicUi;
import com.azhi.mushoku.client.vfx.ClientHeatHand;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Play a real cancellation and a complete cast in a disposable snow clearing. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class HeatCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.heat.report"));
    private static final Set<String> SHOTS = new HashSet<>();
    private static final ArrayList<String> LOG = new ArrayList<>();
    private static final ArrayList<BlockPos> HITS = new ArrayList<>();
    private static final InputConstants.Key KEY = InputConstants.getKey("key.keyboard.r");
    private static volatile boolean ready;
    private static BlockPos base;
    private static int ticks, world;
    private static boolean started, done, cancelled, thawed, expired, area;
    private static double distance;

    private static void setup(ServerPlayer p) {
        var level = p.serverLevel();
        level.setDayTime(12150);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0, level.getServer());
        for (int x = -15; x <= 15; x++) for (int z = -15; z <= 15; z++) {
            var ground = base.offset(x, -1, z);
            var floor = z < 2 && Math.abs(x) < 5 ? Blocks.SMOOTH_QUARTZ
                    : (x + z) % 3 == 0 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK;
            level.setBlockAndUpdate(ground, floor.defaultBlockState());
            if (x*x + z*z > 20) level.setBlockAndUpdate(ground.above(), Blocks.SNOW.defaultBlockState());
        }
        for (int[] tree : new int[][] {{-6,7}, {0,11}, {6,8}, {11,3}, {9,-4}, {4,-8}, {-1,-10}, {-7,-6}, {-9,1}}) {
            var trunk = base.offset(tree[0], 0, tree[1]);
            for (int y = 2; y <= 7; y++) {
                int width = (8 - y) / 3 + y % 2;
                for (int x = -width; x <= width; x++) for (int z = -width; z <= width; z++) {
                    if (x*x + z*z > width*width + 1) continue;
                    var leaf = trunk.offset(x, y, z);
                    level.setBlockAndUpdate(leaf, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                    level.setBlockAndUpdate(leaf.above(), Blocks.SNOW.defaultBlockState());
                }
            }
            for (int y = 0; y < 6; y++) level.setBlockAndUpdate(trunk.above(y), Blocks.SPRUCE_LOG.defaultBlockState());
        }
        p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
        level.setBlockAndUpdate(base.south(3), Blocks.SNOW_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(base.south(3).above(), Blocks.POWDER_SNOW.defaultBlockState());
        level.setBlockAndUpdate(base.south(3).east().above(), Blocks.POWDER_SNOW.defaultBlockState());
        for (int x = -4; x <= 4; x++) {
            level.setBlockAndUpdate(base.offset(x, 0, 4), Blocks.BLUE_ICE.defaultBlockState());
            level.setBlockAndUpdate(base.offset(x, 0, 5), Blocks.ICE.defaultBlockState());
        }
        level.setBlockAndUpdate(base.east(3), Blocks.SNOW.defaultBlockState());
        SpellCommands.grant(p, SpellData.catalog().find(Spell.HEAT_HAND));
        ready = true;
    }

    @SubscribeEvent public static void receive(HeatHandView.Received event) {
        if (!ready || done) return;
        LOG.add(world + " packet " + event.view);
        event.view.melted().ifPresent(HITS::add);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2400) {
            finish(mc, "FAIL timeout at " + world);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Heat", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Heat", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            server.execute(() -> setup(server.getPlayerList().getPlayer(id)));
        }
        if (!ready || !Spell.HEAT_HAND.equals(MagicUi.selectedSpell())) return;
        mc.setWindowActive(true);
        ++world;
        boolean turn = world >= 217 && world < 265;
        // The melt creates real water at eye height. Raise the front camera above
        // the new pool so the third-person check can actually see the hand.
        boolean front = world >= 280 && world < 306;
        boolean overview = world >= 265 && world < 280;
        mc.player.setYRot(turn ? -90 : 0);
        mc.player.setXRot(front ? -23 : turn || overview ? 27 : 0);
        switch (world) {
            case 28, 103 -> {
                KeyMapping.set(KEY, true);
                KeyMapping.click(KEY);
            }
            case 77, 212 -> KeyMapping.set(KEY, false);
            case 98 -> cancelled = HITS.isEmpty() && ClientHeatHand.age(mc.player, 0) < 0
                    && ClientMana.current().orElse(-1) == 10 && mc.level.getBlockState(base.south(3).above()).is(Blocks.POWDER_SNOW);
            case 215 -> area = mc.level.getBlockState(base.south(3).above()).is(Blocks.WATER)
                    && mc.level.getBlockState(base.south(3).east().above()).is(Blocks.WATER)
                    && mc.level.getBlockState(base.south(3)).is(Blocks.WATER)
                    && mc.level.getBlockState(base.east(3)).isAir()
                    && mc.level.getBlockState(base.offset(4, 0, 4)).is(Blocks.WATER)
                    && mc.level.getBlockState(base.offset(-4, 0, 5)).is(Blocks.WATER)
                    && mc.level.getBlockState(base.offset(0, -1, 8)).is(Blocks.SNOW_BLOCK);
            case 216 -> server.execute(() -> server.overworld().setBlockAndUpdate(
                    base.east(3), Blocks.SNOW.defaultBlockState()));
            case 282 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 308 -> mc.options.keyRight.setDown(true);
            case 320 -> mc.options.keyRight.setDown(false);
            case 333 -> {
                distance = Math.abs(mc.player.getX() - base.getX() - .5);
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.serverLevel().setBlockAndUpdate(p.blockPosition(), Blocks.POWDER_SNOW.defaultBlockState());
                });
            }
            case 418 -> thawed = mc.player.getTicksFrozen() == 0 && ClientHeatHand.age(mc.player, 0) >= 0;
            case 470 -> expired = ClientHeatHand.age(mc.player, 0) < 0 && mc.player.getTicksFrozen() > 0;
            case 478 -> {
                boolean pass = cancelled && thawed && expired && distance > 1 && ClientMana.current().orElse(-1) == 6
                        && HITS.equals(java.util.List.of(base.south(3).above())) && area
                        && mc.level.getBlockState(base.east(3)).is(Blocks.SNOW)
                        && SHOTS.containsAll(Set.of("before", "cancel", "chant", "melt", "steam", "turn", "overview", "third", "moving", "warm", "end"));
                finish(mc, pass ? "PASS" : "FAIL");
            }
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || done || world < 10 || mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        double age = ClientHeatHand.age(mc.player, partial);
        String picture = null;
        if (world < 26) picture = "before";
        if (world > 90 && world < 102 && progress < 0 && age < 0) picture = "cancel";
        if (world > 104 && progress > .72 && progress < .94) picture = "chant";
        if (HITS.size() == 1 && age >= 2 && world < 217) picture = "melt";
        if (HITS.size() == 1 && age >= 7 && age < 12) picture = "steam";
        if (HITS.size() == 1 && age >= 32 && age < 39) picture = "turn";
        if (world > 268 && world < 278 && age > 0) picture = "overview";
        if (world > 290 && world < 305 && age > 0) {
            if (mc.gameRenderer.getMainCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) {
                finish(mc, "FAIL front camera submerged");
                return;
            }
            picture = "third";
        }
        if (world > 314 && world < 324 && age > 0) picture = "moving";
        if (world > 375 && world < 419 && age > 0) picture = "warm";
        if (world > 461 && age < 0) picture = "end";
        if (picture == null || !SHOTS.add(picture)) return;
        try (var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(REPORT.resolveSibling(picture + ".png"));
        }
        LOG.add(world + " " + picture + " age=" + age + " chant=" + progress + " mana="
                + ClientMana.current().orElse(-1) + " frozen=" + mc.player.getTicksFrozen()
                + " camera=" + mc.options.getCameraType() + " position=" + mc.player.position());
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
        Files.writeString(REPORT, status + " area=" + area + " cancelled=" + cancelled + " thawed=" + thawed + " expired=" + expired
                + " moved=" + distance + " hits=" + HITS + " frames=" + SHOTS);
        mc.stop();
    }
}
