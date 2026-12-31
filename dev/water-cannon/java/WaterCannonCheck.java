package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.ChantMastery;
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
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Disposable survival world. All three scored shots use the real R key and a full ten-slot HUD. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class WaterCannonCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.waterCannon.report"));
    private static final String[] NAMES = {"line", "wall", "high", "side"};
    private static final java.util.Map<String, com.mojang.blaze3d.platform.NativeImage> FRAMES =
            new java.util.LinkedHashMap<>();
    private static final List<String> LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final List<Creeper> MOBS = new ArrayList<>();
    private static final Set<Integer> VICTIMS = new HashSet<>();
    private static final List<Integer> COOLDOWNS = new ArrayList<>();
    private static final Vec3[] CLIENT_END = new Vec3[4];
    private static final Vec3[] SERVER_END = new Vec3[4];
    // Aim at the upper half. WaterCannonGameTests also protects the lower, stone-clipped bearing.
    private static final float PITCH = -(float) Math.toDegrees(Math.atan(7.0 / 14));
    private static int ticks, t, scene, events;
    private static boolean started, done, selected, advancing;
    private static volatile int ready = -1, complete = -1;
    private static volatile String failure;
    private static BlockPos base;
    private static UUID playerId;
    private static WaterCannonEntity tracked;
    private static AABB initial;

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View view) {
            var data = view.data();
            selected = data.selected().orElse("").equals(Spell.WATER_CANNON)
                    && data.bar().size() == 10 && data.bar().getLast().equals(Spell.WATER_CANNON);
        }
        if (event.payload instanceof SpellUiPackets.Cooldown cd && cd.spell().toString().equals(Spell.WATER_CANNON))
            COOLDOWNS.add(cd.duration());
    }

    private static void command(ServerPlayer p, String text) {
        p.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), "mushoku " + text);
    }

    private static void spawn(ServerLevel level, int z, int height) {
        var mob = new Creeper(EntityType.CREEPER, level);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.moveTo(Vec3.atBottomCenterOf(base.offset(0, height, z)), 180, 0);
        level.addFreshEntity(mob);
        MOBS.add(mob);
    }

    private static void setup(ServerPlayer p, int index) {
        var level = p.serverLevel();
        tracked = null;
        MOBS.forEach(Creeper::discard);
        MOBS.clear();
        VICTIMS.clear();
        events = 0;
        if (index == 0) {
            level.setDayTime(12700);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.getServer());
            p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
            PlayerMana.setCap(p, 100);
            PlayerMana.fill(p);
            command(p, "spell learn @s water_water_cannon");
            if (!Spell.WATER_CANNON.equals(PlayerSpells.current(p).selected())) failure = "single grant";
            command(p, "spell learn @s all");
            PlayerSpells.editBar(p, ResourceLocation.parse(Spell.WATER_CANNON), false);
            for (var id : List.of(Spell.WATER, Spell.ICE_SMASH, Spell.FLOOD, Spell.ICICLE_EDGE, Spell.DEEP_MIST,
                    Spell.FIREBALL, Spell.HEALING, Spell.STONE_CANNON, Spell.SONIC_BOOM, Spell.WATER_CANNON))
                PlayerSpells.editBar(p, ResourceLocation.parse(id), true);
            PlayerSpells.select(p, java.util.Optional.of(ResourceLocation.parse(Spell.WATER_CANNON)));
            for (int z = 1; z <= 24; ++z) for (int x = -7; x <= 7; x++)
                level.setBlockAndUpdate(base.offset(x, -1, z), (Math.abs(x) == 3 ? Blocks.POLISHED_ANDESITE
                        : Blocks.STONE_BRICKS).defaultBlockState());
            spawn(level, 14, 0);
            spawn(level, 17, 0);
        } else if (index == 1) {
            command(p, "mastery set @s water full " + ChantMastery.THRESHOLD);
            command(p, "mastery set @s water shortened " + ChantMastery.THRESHOLD);
            spawn(level, 13, 0);
        } else if (index == 2) {
            command(p, "mastery set @s water all " + ChantMastery.THRESHOLD);
            spawn(level, 14, 7);
            for (int x = -1; x <= 1; x++) for (int z = 13; z < 16; z++)
                level.setBlockAndUpdate(base.offset(x, 6, z), Blocks.STONE_BRICKS.defaultBlockState());
        } else {
            for (int y = 0; y <= 5; y++) for (int z = 9; z <= 15; z++)
                level.setBlockAndUpdate(base.offset(7, y, z), Blocks.STONE_BRICKS.defaultBlockState());
        }
        for (int x = -3; x <= 3; x++) for (int y = 0; y <= 3; ++y)
            level.setBlockAndUpdate(base.offset(x, y, 10), (index == 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        if (!MOBS.isEmpty()) initial = MOBS.getFirst().getBoundingBox();
        LOG.add(NAMES[index] + " initial " + (MOBS.isEmpty() ? "observer" : initial) + " origin " + base);
        ready = index;
    }

    @SubscribeEvent public static void damage(LivingDamageEvent.Post event) {
        if (ready < 0 || ready >= 3 || !MOBS.contains(event.getEntity())) return;
        VICTIMS.add(event.getEntity().getId());
        events++;
        LOG.add(NAMES[ready] + " damage mob=" + MOBS.indexOf(event.getEntity()) + " damage=" + event.getNewDamage());
        if (event.getEntity() != MOBS.getFirst() || event.getNewDamage() != 14) failure = "wrong damage";
    }

    @SubscribeEvent public static void observe(ServerTickEvent.Post event) {
        int i = ready;
        if (i < 0 || i <= complete || failure != null) return;
        var level = event.getServer().overworld();
        var p = event.getServer().getPlayerList().getPlayer(playerId);
        if (p == null) return;
        var jets = level.getEntitiesOfClass(WaterCannonEntity.class, new AABB(base).inflate(40));
        if (jets.size() > 1 || !jets.isEmpty() && tracked != null && jets.getFirst() != tracked)
            failure = "multiple shots";
        if (jets.isEmpty()) {
            if (tracked == null) return;
            int n = i == 0 || i == 2 ? 1 : 0;
            LOG.add(NAMES[i] + " end=" + SERVER_END[i] + " damaged=" + VICTIMS.size() + " events=" + events
                    + " hp=" + MOBS.stream().map(Creeper::getHealth).toList() + " mana=" + p.getData(PlayerMana.MANA));
            if (SERVER_END[i] == null || VICTIMS.size() != n || events != n
                    || p.getData(PlayerMana.MANA) != 100 - 12 * Math.min(i + 1, 3)) failure = "settlement " + i;
            for (int j = 0; j < MOBS.size(); j++)
                if (MOBS.get(j).getHealth() != (j == 0 && n == 1 ? 6 : 20)) failure = "unexpected HP";
            complete = i;
            return;
        }
        tracked = jets.getFirst();
        if (tracked.stopped() < 0 || SERVER_END[i] != null) return;
        Vec3 point = tracked.tip();
        SERVER_END[i] = point;
        LOG.add(NAMES[i] + " palm=" + tracked.position() + " tip=" + point + " normal=" + tracked.normal());
        if (i == 1) {
            if (Math.abs(point.z - base.getZ() - 10) > .002 || !level.getBlockState(base.offset(0, 1, 10)).is(Blocks.STONE))
                failure = "wall endpoint " + point;
        } else if (i == 3) {
            if (Math.abs(point.x - base.getX() - 7) > .002) failure = "side endpoint";
        } else if (initial.distanceToSqr(point) > .00001 || Math.abs(point.z - initial.minZ) > .002
                || i == 2 && point.y < base.getY() + 7) failure = "missed actual front surface " + point;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 3300 || failure != null) {
            finish(mc, "FAIL " + failure + " timeout/state " + scene + "/" + t);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("WaterCannon", GameType.SURVIVAL, false, Difficulty.NORMAL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("WaterCannon", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            playerId = mc.player.getUUID();
            server.execute(() -> setup(server.getPlayerList().getPlayer(playerId), 0));
        }
        if (ready != scene || !selected) return;
        mc.setWindowActive(true);
        mc.player.setYRot(0);
        mc.player.setXRot(scene == 2 ? PITCH : scene == 3 ? -4 : 0);
        t++;
        var key = InputConstants.getKey("key.keyboard.r");
        if (scene == 0 && t == 25 || scene < 3 && t == (scene == 0 ? 75 : 30)) {
            KeyMapping.set(key, true);
            KeyMapping.click(key);
        }
        if (scene == 0) {
            if (t == 45) KeyMapping.set(key, false);
            if (t == 110) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (t == 161) mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (scene == 3 && t == 30) server.execute(() -> {
            var other = new FakePlayer(server.overworld(), new GameProfile(UUID.randomUUID(), "JetObserver"));
            other.setPos(Vec3.atBottomCenterOf(base.offset(-10, 1, 12)));
            other.setYRot(-90);
            other.yBodyRot = -90;
            other.setXRot(0);
            WaterCannonEntity.launch(other);
        });
        if (complete != scene) return;
        KeyMapping.set(key, false);
        if (!advancing) {
            advancing = true;
            t = 0;
        }
        if (t < 18) return;
        if (CLIENT_END[scene] == null || !CLIENT_END[scene].closerThan(SERVER_END[scene], .002)) {
            finish(mc, "FAIL endpoint " + scene + " client=" + CLIENT_END[scene] + " server=" + SERVER_END[scene]);
            return;
        }
        if (scene == 3) {
            boolean pass = COOLDOWNS.equals(List.of(10, 10, 20)) && ClientMana.current().orElse(0) == 64;
            finish(mc, (pass ? "PASS" : "FAIL") + " ten slots, cooldowns=" + COOLDOWNS
                    + " mana=" + ClientMana.current() + " endpoints=" + java.util.Arrays.toString(CLIENT_END));
        } else {
            int next = ++scene;
            t = 0;
            advancing = false;
            server.execute(() -> setup(server.getPlayerList().getPlayer(playerId), next));
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (done || mc.level == null || mc.player == null || ready != scene) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.waterCannonProgress(mc.player, partial);
        String name = NAMES[scene];
        if (scene == 0 && t > 56 && t < 70 && progress < 0 && ClientMana.current().orElse(0) == 100)
            capture(mc, "cancel");
        if (progress > .27 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) capture(mc, "third");
        if (scene == 0 && progress > .87) capture(mc, "hand");
        if (scene == 1 && progress > .48) capture(mc, "shortened");
        var jets = mc.level.getEntitiesOfClass(WaterCannonEntity.class, new AABB(base).inflate(40));
        if (jets.isEmpty() && advancing && t > 10) capture(mc, name + "-clear");
        for (var jet : jets) {
            double distance = jet.position().distanceTo(jet.tip());
            long after = jet.stopped() < 0 ? -1 : mc.level.getGameTime() - jet.stopped();
            LOG.add(name + " frame=" + t + "+" + partial + " distance=" + distance + " after=" + after + " tip=" + jet.tip());
            if (jet.stopped() < 0) {
                if (distance > 5.9) capture(mc, name + "-flight");
                if (distance > 11.9) capture(mc, name + "-long");
            } else {
                CLIENT_END[scene] = jet.tip();
                if (after >= 1) capture(mc, name + "-hit");
                if (after >= 4) capture(mc, name + "-spray");
            }
        }
    }

    private static void capture(Minecraft mc, String name) {
        if (FRAMES.containsKey(name)) return;
        FRAMES.put(name, Screenshot.takeScreenshot(mc.getMainRenderTarget()));
        LOG.add("capture " + name + " mana=" + ClientMana.current());
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        for (var frame : FRAMES.entrySet()) {
            try (var image = frame.getValue()) {
                image.writeToFile(REPORT.resolveSibling(frame.getKey() + ".png"));
            }
        }
        Files.write(REPORT.resolveSibling("frames.txt"), LOG);
        Files.writeString(REPORT, result + " images=" + FRAMES.keySet());
        FRAMES.clear();
        mc.stop();
    }
}
