package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.IceLance;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Use actual R input and record both sides of each cast in an isolated flat world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IceLanceCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.iceLance.report"));
    private static final Set<String> VIEWS = new HashSet<>();
    private static final java.util.Map<String, com.mojang.blaze3d.platform.NativeImage> FRAMES =
            new java.util.LinkedHashMap<>();
    private static final List<String> LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final String[] CASES = {"center", "dodge", "swap", "roof", "miss"};
    private static final float PITCH = (float) Math.toDegrees(Math.atan2(1.62, 8));
    private static boolean started, done, selected;
    private static int ticks, t, index, cooldowns;
    private static volatile boolean ready, checked;
    private static volatile String problem;
    private static UUID playerId;
    private static BlockPos base;
    // Only the integrated server touches these fields.
    private static int scene;
    private static Villager middle, other;
    private static boolean moved, seen;
    private static long release;
    private static long practice;

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.ICE_LANCE)
                    && v.data().bar().equals(List.of(Spell.ICE_LANCE));
        if (event.payload instanceof SpellUiPackets.Cooldown cd && cd.spell().toString().equals(Spell.ICE_LANCE)) {
            if (cd.duration() != (cooldowns == 0 ? 10 : 20)) problem = "Wrong cooldown " + cd;
            cooldowns++;
        }
    }

    private static Vec3 spot() { return Vec3.atBottomCenterOf(base.south(8)); }

    private static Villager stand(ServerLevel level, double x, double y, double z) {
        var mob = EntityType.VILLAGER.create(level);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setInvulnerable(false);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setPos(spot().add(x, y, z));
        if (!level.addFreshEntity(mob)) problem = "Missing test subject";
        return mob;
    }

    private static void prepare(ServerPlayer p, int next) {
        scene = next;
        var level = p.serverLevel();
        if (middle != null) middle.discard();
        if (other != null) other.discard();
        moved = seen = checked = false;
        release = -1;
        var server = level.getServer();
        if (scene == 0) {
            level.setDayTime(12700);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 5);
            for (int x = -13; x <= 13; x++) for (int y = 0; y < 10; y++) {
                var block = x % 5 == 3 || x % 5 == -3 || y == 6 ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_PLANKS;
                level.setBlockAndUpdate(base.offset(x, y, 13), block.defaultBlockState());
            }
            for (int x = -10; x <= 10; x++) for (int z = 3; z <= 12; z++)
                level.setBlockAndUpdate(base.offset(x, -1, z), (z == 8 || x == 0
                        ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState());
            PlayerMana.setCap(p, 100);
            PlayerMana.fill(p);
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),
                    "mushoku spell learn @s water_ice_lance");
        }
        if (scene == 1) server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),
                "mushoku mastery set @s water all 365");
        practice = PlayerSpells.current(p).practice(Spell.School.WATER);
        for (int x = -2; x <= 2; x++)
            level.setBlockAndUpdate(base.offset(x, 2, 8), (scene == 3 ? Blocks.BRICKS : Blocks.AIR).defaultBlockState());
        middle = stand(level, scene == 4 ? 2 : 0, scene == 3 ? 3 : 0, 0);
        // In the first scene the second box overlaps the frost but not the axis.
        other = stand(level, scene == 0 ? .54 : -2, 0, scene == 0 ? .68 : 0);
        ready = true;
    }

    @SubscribeEvent public static void serverTick(LevelTickEvent.Post event) {
        if (!ready || checked || problem != null || !(event.getLevel() instanceof ServerLevel level)
                || level != level.getServer().overworld()) return;
        var p = level.getServer().getPlayerList().getPlayer(playerId);
        if (p == null) return;
        var shots = level.getEntitiesOfClass(IceLanceEntity.class, new AABB(base).inflate(40));
        if (shots.size() > 1 || scene == 4 && !shots.isEmpty()) problem = "Unexpected lance count " + shots.size();
        if (scene == 4) return;
        if (!shots.isEmpty()) {
            var shot = shots.getFirst();
            int age = (int) shot.age(0);
            release = level.getGameTime() - age;
            double limit = scene == 3 ? 2 : 4;
            double dy = IceLance.tip(age, limit);
            if (shot.height() != limit || !shot.position().closerThan(spot(), .015))
                problem = "Wrong tip base or height " + shot.position() + " " + shot.height();
            if ((scene == 1 || scene == 2) && age >= 3 && !moved) {
                middle.setPos(spot().add(1.7, 0, 0));
                if (scene == 2) other.setPos(spot());
                moved = true;
            }
            if (age >= 8 && age <= 14) LOG.add("server " + CASES[scene] + " age=" + age + " tip=" + dy
                    + " middle=" + middle.getHealth() + " other=" + other.getHealth());
            if (age <= 8 && (middle.getHealth() != 20 || other.getHealth() != 20)) problem = "Frost dealt damage";
            if (age == 14) {
                seen = true;
                middle.invulnerableTime = other.invulnerableTime = 0;
            }
        } else if (release >= 0 && level.getGameTime() > release + IceLance.END) {
            if (!seen || middle.getHealth() != (scene == 0 ? 6 : 20) || other.getHealth() != (scene == 2 ? 6 : 20)
                    || PlayerSpells.current(p).practice(Spell.School.WATER) != practice + 1)
                problem = "Damage or training mismatch " + CASES[scene] + " " + middle.getHealth() + "/" + other.getHealth();
            for (int y = 0; y <= 4; y++) {
                var state = level.getBlockState(base.offset(0, y, 8));
                if (scene == 3 && y == 2 ? !state.is(Blocks.BRICKS) : !state.isAir()) problem = "Blocked lane " + state;
            }
            if (!level.getBlockState(base.offset(0, -1, 8)).is(Blocks.POLISHED_ANDESITE)) problem = "Damaged floor";
            LOG.add("final " + CASES[scene] + " " + middle.getHealth() + "/" + other.getHealth() + " clean");
            checked = true;
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (problem != null || ++ticks > 2400) {
            finish(mc, "FAIL " + problem + " phase=" + index + " t=" + t + " mana=" + ClientMana.current());
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("IceLance", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("IceLance", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            playerId = mc.player.getUUID();
            server.execute(() -> prepare(server.getPlayerList().getPlayer(playerId), 0));
        }
        if (!ready || !selected || t == 0 && ClientMana.current().orElse(0) != 100 - 12 * index) return;
        mc.setWindowActive(true);
        mc.player.setYRot(0);
        mc.player.setXRot(index == 4 ? -65 : index == 3 ? PITCH : 5);
        t++;
        var key = InputConstants.getKey("key.keyboard.r");
        if (t == 24 || index == 0 && t == 74) {
            KeyMapping.set(key, true);
            KeyMapping.click(key);
        }
        if (index == 0 ? t == 46 || t == 244 : t == 38) KeyMapping.set(key, false);
        if (index == 0 && t == 112) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (index == 0 && t == 172) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (index == 4 && t == 54) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(playerId);
            if (PlayerChants.active(p) || p.getData(PlayerMana.MANA) != 52
                    || PlayerSpells.current(p).practice(Spell.School.WATER) != practice) problem = "Miss charged or trained";
            checked = true;
        });
        if (t > (index == 0 ? 310 : 110)) problem = "No server verdict for " + CASES[index];
        if (!checked || t < (index == 0 ? 282 : 82)) return;
        ready = false;
        if (index == 4) {
            var required = List.of("cancel", "hand", "third", "center-frost", "center-full", "center-after",
                    "dodge-frost", "dodge-rise", "dodge-full", "dodge-shatter", "dodge-after", "swap-full",
                    "roof-full", "roof-after", "miss");
            boolean ok = VIEWS.containsAll(required) && cooldowns == 4 && ClientMana.current().orElse(0) == 52;
            finish(mc, (ok ? "PASS" : "FAIL") + " center, edge, dodge, swap, roof, miss, cleanup, mana="
                    + ClientMana.current() + " cooldowns=" + cooldowns);
            return;
        }
        t = 0;
        int next = ++index;
        server.execute(() -> prepare(server.getPlayerList().getPlayer(playerId), next));
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!ready || t < 5 || done || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.iceLanceProgress(mc.player, partial);
        var shots = mc.level.getEntitiesOfClass(IceLanceEntity.class, mc.player.getBoundingBox().inflate(40));
        String view = null;
        if (index == 0 && t > 55 && t < 70 && progress < 0 && shots.isEmpty() && ClientMana.current().orElse(0) == 100)
            view = "cancel";
        if (index == 0 && progress > .45 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) view = "third";
        if (index == 0 && progress > .88 && mc.options.getCameraType() == CameraType.FIRST_PERSON) view = "hand";
        if (index == 4 && t >= 37 && t <= 50 && shots.isEmpty()) view = "miss";
        if (index < 4 && checked && shots.isEmpty()) view = CASES[index] + "-after";
        if (shots.size() == 1) {
            var lance = shots.getFirst();
            double age = lance.age(partial);
            var stage = age >= 4 && age < 8 ? "frost" : age >= 9 && age < 12 ? "rise"
                    : age >= 13 && age < 18 ? "full" : age >= 21 && age < 25 ? "shatter" : null;
            if (stage != null) view = CASES[index] + "-" + stage;
            if (view != null && !VIEWS.contains(view)) LOG.add("client " + view + " age=" + age
                    + " base=" + lance.position() + " tip=" + IceLance.tip(age, lance.height()));
        }
        if (view == null || !VIEWS.add(view)) return;
        LOG.add("capture " + t + " " + view + " " + progress + " " + ClientMana.current());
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
