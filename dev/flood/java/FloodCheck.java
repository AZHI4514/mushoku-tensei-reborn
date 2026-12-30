package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.Villager;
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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** One interrupted hold and one full R cast in an isolated flat world. Move the camera only after payment. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class FloodCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.flood.report"));
    private static final Set<String> SHOTS = new HashSet<>();
    private static final ArrayList<String> LOG = new ArrayList<>();
    private static boolean started, done, entered, firstRow;
    private static ArmorStand camera;
    private static volatile boolean walking, serverEntered;
    private static volatile int serverDry;
    private static volatile String problem;
    private static int clientDry;
    private static volatile boolean ready;
    private static int ticks, world, cancelMana, rows, maxSources, finalWidth;
    private static volatile long first = -1;
    private static BlockPos base;

    @SubscribeEvent public static void wave(FloodFront.Received event) {
        if (!ready) return;
        if (rows++ == 0) {
            first = event.front.born();
            firstRow = event.front.tops().contains(base.south().above(4))
                    && event.front.tops().stream().allMatch(pos -> pos.getZ() == base.getZ() + 1);
        }
        finalWidth = event.front.tops().size();
        LOG.add("row " + rows + " at " + (event.front.born() - first) + " width " + event.front.tops().size());
    }

    @SubscribeEvent public static void serverTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide() || first < 0 || !ready) return;
        if (!player.level().getFluidState(base).isEmpty() || !player.level().getFluidState(base.above()).isEmpty())
            problem = "Water returned to the launch spot on the server";
        if (!walking) {
            if (player.isInWater() || player.position().distanceToSqr(Vec3.atBottomCenterOf(base)) > .0001)
                problem = "Caster wet or displaced before moving on the server";
            serverDry++;
        } else if (player.isInWater() && player.getZ() >= base.getZ() + 1) serverEntered = true;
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
            var settings = new LevelSettings("Flood", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Flood", settings, new WorldOptions(235711L, false, false),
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
                level.setDayTime(10000);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, server);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                SpellCommands.grant(player, SpellData.catalog().find(Spell.FLOOD));
                for (int x = -10; x <= 10; x++) for (int z = 0; z <= 22; z++) {
                    if (Math.abs(x) == 10 || z == 22 || z == 0 || z % 5 == 0)
                        level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState());
                }
                for (int side : new int[]{-1, 1}) for (int z : new int[]{2, 10, 18, 22}) {
                    var mark = base.offset(side * 10, 0, z);
                    for (int i = 0; i < 2; i++) level.setBlockAndUpdate(mark.above(i), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                    level.setBlockAndUpdate(mark.above(2), Blocks.LANTERN.defaultBlockState());
                }
                for (int x = -5; x <= 5; x++) level.setBlockAndUpdate(base.offset(x, 0, 15), Blocks.FIRE.defaultBlockState());
                // Recess the source. Surface lava spreads during the chant and forms a stone obstruction.
                level.setBlockAndUpdate(base.offset(-3, -1, 11), Blocks.LAVA.defaultBlockState());
                for (int x : new int[]{-2, 0, 2}) {
                    var mob = new Villager(EntityType.VILLAGER, level);
                    mob.setPos(Vec3.atBottomCenterOf(base).add(x, 0, 8 + x));
                    mob.setNoAi(true);
                    level.addFreshEntity(mob);
                }
                ready = true;
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        world++;
        var key = InputConstants.getKey("key.keyboard.r");
        switch (world) {
            case 25, 110 -> {
                KeyMapping.set(key, true);
                KeyMapping.click(key);
            }
            case 83, 285 -> KeyMapping.set(key, false);
            case 103 -> cancelMana = mc.player.getData(PlayerMana.MANA);
            case 180 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.keyRight.setDown(true);
            }
            case 192 -> mc.options.keyRight.setDown(false);
            case 210 -> server.execute(() -> server.getPlayerList().getPlayer(id).connection.teleport(
                    base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0));
        }
        if (first < 0) return;
        long age = mc.level.getGameTime() - first;
        if (camera == null) {
            // Move a local camera only. The former observation teleport hid backwash on the caster.
            camera = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            camera.moveTo(base.getX() + 18.5, base.getY() + 11, base.getZ() - 3.5, 50, 23);
            camera.setYHeadRot(50); // Camera reads the living entity's head yaw, independent of its body.
        }
        boolean observe = age < 50 || age >= 100;
        if (mc.getCameraEntity() != (observe ? camera : mc.player)) {
            mc.setCameraEntity(observe ? camera : mc.player);
            mc.options.setCameraType(observe ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        }
        if (!mc.level.getFluidState(base).isEmpty() || !mc.level.getFluidState(base.above()).isEmpty())
            problem = "Water returned to the launch spot on the client";
        if (age < 68) {
            if (mc.player.isInWater() || mc.player.position().distanceToSqr(Vec3.atBottomCenterOf(base)) > .0001)
                problem = "Caster wet or displaced before moving on the client";
            clientDry++;
        } else {
            walking = true;
            mc.options.keyUp.setDown(age < 87);
            if (mc.player.isInWater() && mc.player.getZ() >= base.getZ() + 1) entered = true;
        }
        if (age < 0 || age % 5 != 0) return;
        int sources = 0;
        int runoff = 0;
        int fire = 0;
        for (int x = -9; x <= 9; x++) for (int z = -2; z <= 21; z++) for (int y = 0; y < 5; y++) {
            var state = mc.level.getBlockState(base.offset(x, y, z));
            if (state.is(Blocks.WATER)) {
                if (state.getFluidState().isSource()) sources++;
                else runoff++;
            }
            if (state.is(Blocks.FIRE)) fire++;
        }
        maxSources = Math.max(sources, maxSources);
        boolean obsidian = mc.level.getBlockState(base.offset(-3, -1, 11)).is(Blocks.OBSIDIAN);
        int mana = mc.player.getData(PlayerMana.MANA);
        LOG.add("age " + age + " mana " + mana + " sources " + sources + " fire " + fire + " obsidian " + obsidian + " flowing " + runoff);
        if (age >= 400) {
            LOG.add("front +1=" + firstRow + " dry ticks client/server=" + clientDry + "/" + serverDry
                    + " walked into water=" + entered + "/" + serverEntered + " problem=" + problem);
            boolean pass = runoff == 0 && firstRow && problem == null && clientDry >= 40 && serverDry >= 40 && entered && serverEntered
                    && rows == 20 && finalWidth == 17 && maxSources >= 1000 && sources == 0 && fire == 0 && obsidian && cancelMana == 100
                    && mana == 88 && SHOTS.containsAll(Set.of("first", "third", "cancelled", "wave", "full", "dry", "entered", "drained"));
            finish(mc, (pass ? "PASS" : "FAIL") + " rows=" + rows + " endWidth=" + finalWidth + " peak=" + maxSources + " residual=" + sources
                    + " fire=" + fire + " obsidian=" + obsidian + " mana=" + cancelMana + "/" + mana
                    + " " + LOG.getLast() + " runoff=" + runoff);
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        double progress = ClientChant.floodProgress(mc.player, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        String label = null;
        if (world > 91 && world < 108 && progress < 0) label = "cancelled";
        if (world > 110 && world < 180 && progress > .34) label = "first";
        if (world > 185 && world < 204 && progress > .4) label = "moving";
        if (world > 225 && progress > .8) label = "third";
        if (first >= 0 && mc.getCameraEntity() == camera) {
            long age = mc.level.getGameTime() - first;
            if (age >= 5 && age < 10) label = "rise";
            if (age >= 11 && age < 17) label = "wave";
            if (age >= 18 && age < 22) label = "crest";
            if (age >= 34 && age < 60) label = "full";
            if (age >= 110 && age < 120) label = "recede";
            if (age >= 375) label = "drained";
        }
        if (first >= 0 && mc.getCameraEntity() == mc.player && mc.level.getGameTime() - first >= 54) {
            if (!walking) label = "dry";
            if (entered && mc.player.isInWater()) label = "entered";
        }
        if (label != null && SHOTS.add(label)) {
            try (var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                frame.writeToFile(REPORT.resolveSibling(label + ".png"));
            }
            LOG.add(label + " tick=" + world + " progress=" + progress + " " + mc.options.getCameraType());
        }
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
        Files.writeString(REPORT, status + " views=" + SHOTS);
        mc.stop();
    }
}
