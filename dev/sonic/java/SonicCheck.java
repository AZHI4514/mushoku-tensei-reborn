package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import net.neoforged.neoforge.common.util.FakePlayer;

/** Fresh flat world. Exercise real R, the owner HUD and a crossing shock wave seen by a bystander. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SonicCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.sonic.report"));
    private static final java.util.Map<String, NativeImage> FRAMES = new java.util.LinkedHashMap<>();
    private static final List<String> LOG = new ArrayList<>();
    private static boolean started, done, selected, cooldown, sawMaterial;
    private static volatile boolean ready, broken;
    private static int ticks, t, targetId;
    private static double clientPeak;
    private static BlockPos base;

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.SONIC_BLAST)
                    && v.data().bar().equals(List.of(Spell.SONIC_BLAST));
        if (event.payload instanceof SpellUiPackets.Cooldown cd)
            cooldown = cd.spell().toString().equals(Spell.SONIC_BLAST) && cd.duration() == 20;
    }

    @SubscribeEvent public static void observe(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || base == null || t >= 359) return;
        for (var wave : mc.level.getEntitiesOfClass(SonicBlastEntity.class, mc.player.getBoundingBox().inflate(4))) {
            if (wave.material().isAir()) continue;
            int z = wave.impact().getZ() - base.getZ();
            LOG.add("material " + wave.impactTick() + " read at age " + wave.age() + " " + wave.impact() + " " + wave.material());
            if (z >= 16 && z <= 18 && wave.impactTick() >= 8 && wave.impactTick() <= 9) sawMaterial = true;
        }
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
            var settings = new LevelSettings("Sonic", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Sonic", settings, new WorldOptions(235711L, false, false),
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
                // Three contrasting layers. The stone sill in the foreground stays intact.
                for (int x = -12; x <= 12; x++) for (int y = 0; y <= 8; y++) {
                    boolean arch = Math.abs(x) <= 3 && y < 6;
                    var facade = y == 0 || y == 8 || x % 6 == 0 && !arch ? Blocks.POLISHED_DEEPSLATE
                            : arch ? Blocks.OAK_PLANKS : Blocks.STONE_BRICKS;
                    level.setBlockAndUpdate(base.offset(x, y, 16), facade.defaultBlockState());
                    level.setBlockAndUpdate(base.offset(x, y, 17), Blocks.ACACIA_PLANKS.defaultBlockState());
                    level.setBlockAndUpdate(base.offset(x, y, 18), Blocks.GLASS.defaultBlockState());
                }
                for (int x = -12; x <= 12; x += 6)
                    level.setBlockAndUpdate(base.offset(x, 9, 16), Blocks.LANTERN.defaultBlockState());
                level.setBlockAndUpdate(base.offset(0, -1, 16), Blocks.STONE.defaultBlockState());
                var target = new Villager(EntityType.VILLAGER, level);
                target.setPos(Vec3.atBottomCenterOf(base).add(1, 0, 9));
                target.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
                target.setHealth(60);
                level.addFreshEntity(target);
                targetId = target.getId();
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s wind_sonic_blast");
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
        if (t == 46 || t == 320) KeyMapping.set(key, false);
        if (t == 112) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 172) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (t == 359) {
            mc.options.hideGui = true;
            server.execute(() -> {
                var level = server.overworld();
                broken = level.getBlockState(base.offset(0, 1, 16)).isAir()
                        && level.getBlockState(base.offset(0, 1, 17)).isAir()
                        && level.getBlockState(base.offset(0, 1, 18)).isAir()
                        && level.getBlockState(base.offset(0, 0, 16)).is(Blocks.POLISHED_DEEPSLATE)
                        && level.getBlockState(base.offset(0, 0, 17)).is(Blocks.ACACIA_PLANKS)
                        && level.getBlockState(base.offset(0, -1, 16)).is(Blocks.STONE)
                        && level.getBlockState(base.offset(9, 1, 16)).is(Blocks.STONE_BRICKS);
                var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WindObserver"));
                other.setPos(Vec3.atBottomCenterOf(base.offset(-15, 0, 12)));
                other.setYRot(-90);
                other.setXRot(0);
                SonicBlastEntity.launch(other);
            });
        }
        if (t == 412) {
            boolean pass = sawMaterial && broken && selected && cooldown && ClientMana.current().orElse(0) == 68
                    && FRAMES.keySet().containsAll(List.of("cancel", "hand", "third", "flight", "breach", "lift", "after",
                            "side-flight", "side-fade", "clear"));
            finish(mc, (pass ? "PASS" : "FAIL") + " debris=" + sawMaterial + " broken=" + broken + " selection=" + selected
                    + " cooldown=" + cooldown + " mana=" + ClientMana.current() + " clientPeak=" + clientPeak);
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (t < 5 || done || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.sonicBlast(mc.player) ? ClientChant.progress(mc.player, partial) : -1;
        var shots = mc.level.getEntitiesOfClass(SonicBlastEntity.class, mc.player.getBoundingBox().inflate(48));
        String view = null;
        if (t > 55 && t < 70 && progress < 0 && shots.isEmpty() && ClientMana.current().orElse(0) == 100)
            view = "cancel";
        if (progress > .25 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) view = "third";
        if (progress > .75 && mc.options.getCameraType() == CameraType.FIRST_PERSON) view = "hand";
        if (progress > .93 && progress < .99) view = "ready";
        if (t > 348 && t < 357 && shots.isEmpty()) view = "after";
        if (t > 399 && shots.isEmpty()) view = "clear";
        if (shots.size() == 1) {
            var wave = shots.getFirst();
            boolean side = t >= 359;
            double age = wave.age() - 1 + partial;
            if (wave.forward().dot(side ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1)) < .999 && wave.age() > 0) {
                finish(mc, "FAIL wrong wave axis " + wave.forward());
                return;
            }
            if (age >= 1 && age < 3) view = "early";
            if (age >= 3 && age < 6) view = "flight";
            if (age >= 6 && age < 8) view = "front";
            if (age >= 8 && age < 11) view = "breach";
            if (age >= 11 && age < 14) view = "late";
            if (age >= 14 && age < 16) view = "rim";
            if (age >= 16 && age < 19) view = "fade";
            if (age >= 20 && age < 23) view = "residual";
            if (view != null && side) view = "side-" + view;
            LOG.add(t + " " + age + " " + wave.forward() + " " + ClientMana.current());
        }
        // The client interpolates the server position. Keep the apex separate from the impact frames.
        if (t < 359 && mc.level.getEntity(targetId) instanceof Villager mob && mob.getHealth() == 45) {
            double rise = mob.getY() - base.getY();
            clientPeak = Math.max(clientPeak, rise);
            if (rise >= 6.6 && !FRAMES.containsKey("lift")) {
                LOG.add("lift " + t + " " + rise + " health=" + mob.getHealth());
                FRAMES.put("lift", Screenshot.takeScreenshot(mc.getMainRenderTarget()));
            }
        }
        if (view == null || FRAMES.containsKey(view)) return;
        LOG.add("capture " + t + " " + view + " " + progress + " " + ClientMana.current());
        // Defer PNG compression until both waves have finished. Encoding each screenshot
        // on the render thread can skip the entire two-tick wall contact on a slow machine.
        FRAMES.put(view, Screenshot.takeScreenshot(mc.getMainRenderTarget()));
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("frames.txt"), LOG);
        try {
            for (var entry : FRAMES.entrySet())
                entry.getValue().writeToFile(REPORT.resolveSibling(entry.getKey() + ".png"));
        } finally {
            FRAMES.values().forEach(NativeImage::close);
        }
        Files.writeString(REPORT, result + " " + FRAMES.keySet());
        mc.stop();
    }
}
