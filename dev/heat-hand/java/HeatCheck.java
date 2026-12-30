package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.client.ui.MagicUi;
import com.azhi.mushoku.magic.core.CastingPose;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Cancel, hit and miss with the real cast key in a disposable snow clearing. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class HeatCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.heat.report"));
    private static final Set<String> SHOTS = new HashSet<>();
    private static final ArrayList<String> LOG = new ArrayList<>();
    private static final ArrayList<BlockPos> HITS = new ArrayList<>();
    private static final InputConstants.Key KEY = InputConstants.getKey("key.keyboard.r");
    private static volatile boolean ready;
    private static BlockPos base;
    private static int ticks, world, completed, hitTick, packets;
    private static boolean started, done, cancelled, thawed, expired, lingering;
    private static volatile boolean sampled, area;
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
        packets++;
        LOG.add(world + " packet " + event.view);
        event.view.melted().ifPresent(HITS::add);
    }

    // The ice line will flow into some of the empty snow cells after a few ticks.
    // Sample actual products on the server before any such flow.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void products(PlayerTickEvent.Post event) {
        if (!ready || sampled || !(event.getEntity() instanceof ServerPlayer p)
                || p.getData(PlayerMana.MANA) != 6) return;
        var level = p.serverLevel();
        area = level.isEmptyBlock(base.south(3).above()) && level.isEmptyBlock(base.south(3).east().above())
                && level.isEmptyBlock(base.south(3)) && level.isEmptyBlock(base.east(3))
                && level.getBlockState(base.offset(4, 0, 4)).is(Blocks.WATER)
                && level.getBlockState(base.offset(-4, 0, 5)).is(Blocks.WATER)
                && level.getBlockState(base.offset(0, -1, 8)).is(Blocks.SNOW_BLOCK);
        sampled = true;
    }

    private static boolean resting(Minecraft mc, float partial) {
        return !ClientChant.heatHand(mc.player) && ClientChant.progress(mc.player, partial) < 0
                && ClientChant.pose(mc.player, partial).equals(CastingPose.Pose.REST);
    }

    // Inspect the completion frame itself, after ClientChant and before key-up.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void state(ChantPackets.StateReceived event) {
        var mc = Minecraft.getInstance();
        var state = event.state;
        if (!ready || done || mc.player == null || state.casterId() != mc.player.getId()
                || state.phase() != ChantPackets.Phase.COMPLETED || !state.spell().toString().equals(Spell.HEAT_HAND)) return;
        if (++completed == 1) hitTick = world;
        boolean rest = resting(mc, 0);
        lingering |= !rest;
        LOG.add(world + " completed=" + completed + " rest=" + rest + " lift=" + ClientChant.weight(mc.player, 0));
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
        boolean front = world >= 113 && world < 158 || world >= 280 && world < 306;
        boolean overview = world >= 265 && world < 280;
        mc.player.setYRot(turn ? -90 : 0);
        mc.player.setXRot(world >= 482 ? -65 : front ? -23 : turn || overview ? 27 : 0);
        switch (world) {
            case 28, 103, 490 -> {
                KeyMapping.set(KEY, true);
                KeyMapping.click(KEY);
            }
            case 77, 228, 614 -> KeyMapping.set(KEY, false);
            case 98 -> cancelled = packets == 0 && completed == 0 && resting(mc, 0)
                    && ClientMana.current().orElse(-1) == 10 && mc.level.getBlockState(base.south(3).above()).is(Blocks.POWDER_SNOW);
            case 113, 282 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 158, 482 -> mc.options.setCameraType(CameraType.FIRST_PERSON);
            case 216 -> server.execute(() -> server.overworld().setBlockAndUpdate(
                    base.east(3), Blocks.SNOW.defaultBlockState()));
            case 308 -> mc.options.keyRight.setDown(true);
            case 320 -> mc.options.keyRight.setDown(false);
            case 333 -> {
                distance = Math.abs(mc.player.getX() - base.getX() - .5);
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.serverLevel().setBlockAndUpdate(p.blockPosition(), Blocks.POWDER_SNOW.defaultBlockState());
                });
            }
            case 418 -> thawed = mc.player.getTicksFrozen() == 0;
            case 470 -> expired = mc.player.getTicksFrozen() > 0;
            case 622 -> {
                boolean pass = cancelled && thawed && expired && distance > 1 && ClientMana.current().orElse(-1) == 2
                        && completed == 2 && packets == 1 && mc.player.getTicksFrozen() == 0
                        && HITS.equals(java.util.List.of(base.south(3).above())) && sampled && area
                        && mc.level.getBlockState(base.east(3)).is(Blocks.SNOW)
                        && SHOTS.containsAll(Set.of("before", "cancel", "chant", "gather", "melt", "steam", "turn",
                                "overview", "third", "moving", "warm", "end", "miss"));
                finish(mc, !pass ? "FAIL sample" : lingering ? "FAIL lingering hand" : "PASS");
            }
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || done || world < 10 || mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        double age = hitTick == 0 ? -1 : world - hitTick + partial;
        if (completed == 1 && world < 490 || completed == 2) lingering |= !resting(mc, partial);
        String picture = null;
        if (world < 26) picture = "before";
        if (world > 90 && world < 102 && progress < 0 && age < 0) picture = "cancel";
        if (world > 130 && world < 155 && progress > .25) picture = "gather";
        if (world > 160 && world < 200 && progress > .72 && progress < .94) picture = "chant";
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
        if (world > 461 && world < 480) picture = "end";
        if (completed == 2 && world > 600 && world < 614) picture = "miss";
        if (picture == null || !SHOTS.add(picture)) return;
        try (var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(REPORT.resolveSibling(picture + ".png"));
        }
        LOG.add(world + " " + picture + " age=" + age + " chant=" + progress
                + " lift=" + ClientChant.weight(mc.player, partial) + " mana="
                + ClientMana.current().orElse(-1) + " frozen=" + mc.player.getTicksFrozen()
                + " camera=" + mc.options.getCameraType() + " position=" + mc.player.position());
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
        Files.writeString(REPORT, status + " area=" + area + " cancelled=" + cancelled + " thawed=" + thawed + " expired=" + expired
                + " completed=" + completed + " packets=" + packets + " lingering=" + lingering
                + " moved=" + distance + " hits=" + HITS + " frames=" + SHOTS);
        mc.stop();
    }
}
