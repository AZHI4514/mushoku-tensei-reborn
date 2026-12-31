package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.client.vfx.ClientStorm;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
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

/** A real cast and a second, staggered storm in a disposable world. No commands touch a personal save. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SquallCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.squall.report"));
    private static final List<String> LOG = new ArrayList<>(), SERVER = new ArrayList<>();
    private static final Set<String> SHOTS = new LinkedHashSet<>();
    private static final List<StormStrikes> HITS = new ArrayList<>();
    private static boolean started, selected, done, cooldown, cancelled, interrupted;
    private static volatile boolean ready, complete;
    private static volatile String failure;
    private static int ticks, t, wet;
    private static BlockPos base;
    private static StormView active;
    private static UUID observer;
    private static Pig witness;
    private static CumulonimbusEntity rain, storm;
    private static double normal;
    private static final int STAGGER = 280;

    @SubscribeEvent public static void snapshot(StormView.Received event) {
        var v = event.view;
        if (v.kind() != StormView.Kind.SQUALL) return;
        if (!v.strikes().isEmpty()) failure = "Squall strike in snapshot";
        if (v.cancelled() != StormView.UNSET) cancelled = true;
        if (!v.forming()) {
            if (active != null && (!active.id().equals(v.id()) || active.activated() != v.activated()))
                failure = "A refresh restarted Squall";
            active = v;
        }
    }

    @SubscribeEvent public static void strike(StormStrikes.Received event) {
        HITS.add(event.batch);
        LOG.add(event.batch.toString());
    }

    private static void build(ServerLevel level) {
        // Open sides and a solid overhang allow the same sky and wet ground to be seen from shelter.
        for (int x = 8; x <= 16; ++x) for (int z = -4; z <= 5; ++z) {
            level.setBlockAndUpdate(base.offset(x, 4, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
        }
        for (int x : new int[]{9, 15}) for (int z : new int[]{-3, 4}) {
            for (int y = 0; y < 4; y++)
                level.setBlockAndUpdate(base.offset(x, y, z), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            level.setBlockAndUpdate(base.offset(x, 2, z), Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        }
        for (int z = -50; z < 48; z++) for (int x = -2; x <= 2; x++)
            level.setBlockAndUpdate(base.offset(x, -1, z), (Math.abs(x) == 2 ? Blocks.MOSSY_COBBLESTONE
                    : (x + z) % 4 == 0 ? Blocks.GRAVEL : Blocks.DIRT_PATH).defaultBlockState());
        for (int i = 0; i < 22; ++i) {
            int x = (10 + 7 * i % 26) * (i % 2 == 0 ? -1 : 1);
            int z = 10 + 17 * i % 40;
            int height = 5 + i * 3 % 5;
            for (int y = 0; y < height; ++y)
                level.setBlockAndUpdate(base.offset(x, y, z), Blocks.SPRUCE_LOG.defaultBlockState());
            for (int y = height - 4; y <= height + 1; y++) {
                int r = (height + 1 - y) / 2;
                for (int a = -r; a <= r; ++a) for (int b = -r; b <= r; ++b)
                    if ((a != 0 || b != 0 || y >= height) && a * a + b * b <= r * r + 1)
                        level.setBlock(base.offset(x + a, y, z + b), Blocks.SPRUCE_LEAVES.defaultBlockState(), 2);
            }
        }
    }

    private static void move(ServerPlayer player, int x, int z) {
        player.connection.teleport(base.getX() + x + .5, base.getY() + .05, base.getZ() + z + .5, 0, -12);
    }

    // A connected player's final chant tick can occur in the connection pass after LevelTick.Post.
    // Sample after the complete server tick, including the tick of payment and activation.
    @SubscribeEvent public static void server(ServerTickEvent.Post event) {
        if (!ready || complete) return;
        var level = event.getServer().overworld();
        if (!level.tickRateManager().runsNormally()) return;
        var p = level.getServer().getPlayerList().getPlayer(observer);
        if (p == null) return;
        if (rain == null) {
            var found = level.getEntitiesOfClass(CumulonimbusEntity.class, new AABB(base).inflate(70, 384, 70),
                    e -> e.active() && e.plan().params().rainOnly());
            if (found.isEmpty()) return;
            rain = found.getFirst();
            SERVER.add("start=" + level.getGameTime() + " id=" + rain.getUUID() + " foot=" + rain.foot() + " base=" + base
                    + " age=" + rain.ageTicks() + " mana=" + p.getData(PlayerMana.MANA)
                    + " practice=" + PlayerSpells.current(p).practice(Spell.School.WATER));
            if (rain.ageTicks() != 0 || rain.foot().getX() != base.getX() || Math.abs(rain.foot().getZ() - base.getZ() - 20) > 1
                    || PlayerSpells.current(p).practice(Spell.School.WATER) != 1 || p.getData(PlayerMana.MANA) != 75)
                failure = "Wrong start, lock, payment or practice";
        }
        int age = rain.ageTicks();
        if (age == 100) move(p, 12, 0);
        if (age == 165) move(p, 0, -43);
        if (age == 245) move(p, 0, 0);
        if (age == STAGGER) {
            storm = CumulonimbusEntity.summon(p, Vec3.atBottomCenterOf(base.offset(-6, 0, 29)), 4514);
            SERVER.add("other=" + storm.getUUID() + " activated=" + level.getGameTime());
        }
        // Deliberately introduce real rain only after all dry-weather observations.
        if (age == 500) level.setWeatherParameters(0, 6000, true, false);
        var contact = CumulonimbusEntity.exposure(witness);
        if (contact == StormRain.Exposure.SQUALL) wet++;
        boolean vanilla = level.isRaining();
        double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED) / normal;
        SERVER.add(age + " " + level.getGameTime() + " witness=" + contact + " wet=" + wet
                + " caster=" + CumulonimbusEntity.exposure(p) + " speed=" + speed + " vanilla=" + vanilla
                + " rainBolts=" + rain.boltsSpawned() + " other=" + (storm == null ? -1 : storm.ageTicks())
                + " otherBolts=" + (storm == null ? 0 : storm.boltsSpawned()));
        if (failure == null && (wet != Math.min(720, age + 1) || (age < 720) != (contact == StormRain.Exposure.SQUALL)))
            failure = "Not exactly 720 consecutive wet ticks at " + age;
        if (age == 50 || age == 130 || age == 205 || age == 440 || age == 765 || age == 810) {
            boolean covered = age == 130 || age == 205;
            if (Math.abs(speed - (covered ? 1 : .5)) > 1e-5 || (CumulonimbusEntity.exposure(p) == StormRain.Exposure.DRY) != covered)
                failure = "Player exposure mismatch at " + age;
        }
        if (age < 500 && vanilla || age > 580 && !vanilla || level.isThundering())
            failure = "A spell changed vanilla weather at " + age;
        if (rain.boltsSpawned() != 0 || !rain.strikes().isEmpty() || rain.isRemoved() != (age >= 780)
                || witness.getHealth() != witness.getMaxHealth()) failure = "Squall strike, damage or lifetime at " + age;
        if (age >= 720 && (contact != StormRain.Exposure.THUNDERSTORM || storm.isRemoved()
                || storm.ageTicks() != age - STAGGER || storm.boltsSpawned() != (age >= STAGGER + 560 ? 1 : 0)))
            failure = "Cumulonimbus timeline changed at " + age;
        if (age >= 910) complete = true;
    }

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.SQUALL)
                    && v.data().bar().equals(List.of(Spell.SQUALL));
        if (event.payload instanceof SpellUiPackets.Cooldown cd)
            cooldown = cd.spell().toString().equals(Spell.SQUALL) && cd.duration() == 20;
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
            var settings = new LevelSettings("Squall", GameType.SURVIVAL, false, Difficulty.NORMAL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Squall", settings, new WorldOptions(235711L, false, false),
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
                observer = id;
                witness = EntityType.PIG.create(level);
                witness.setNoAi(true);
                witness.setPersistenceRequired();
                witness.setPos(Vec3.atBottomCenterOf(base.offset(-4, 0, 9)));
                level.addFreshEntity(witness);
                normal = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 4.6f);
                PlayerMana.setCap(player, 100);
                PlayerMana.fill(player);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s water_squall");
                ready = true;
            });
        }
        if (!ready || !selected || mc.screen != null || t == 0 && ClientMana.current().orElse(0) != 100) return;
        mc.setWindowActive(true);
        t++;
        var key = InputConstants.getKey("key.keyboard.r");
        mc.player.setYRot(0);
        mc.player.setXRot(t < 155 ? 4.6f : -25);
        if (t == 40 || t == 135) {
            KeyMapping.set(key, true);
            KeyMapping.click(key);
        }
        if (t == 79 || t == 390) KeyMapping.set(key, false);
        if (t == 127) interrupted = cancelled && ClientMana.current().orElse(0) == 100 && !cooldown;
        if (t == 229) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 270) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (active != null) {
            double age = active.age(mc.level.getGameTime(), 0);
            if (age >= 55) mc.player.setXRot(age < 165 ? -7 : age < 245 ? -14 : -13);
        }
        if (complete && failure != null) finish(mc, "FAIL " + failure);
        else if (complete) {
            boolean hit = HITS.size() == 1 && HITS.getFirst().cloud().equals(storm.getUUID())
                    && HITS.getFirst().age() == 560 && HITS.getFirst().strikes().size() == 1;
            finish(mc, hit && cooldown && interrupted && wet == 720 && ClientMana.current().orElse(-1) == 75
                    ? "PASS Squall 720 wet ticks, Cumulonimbus 560 strike, vanilla rain" : "FAIL final state");
        }
    }

    @SubscribeEvent public static void pre(RenderFrameEvent.Pre event) {
        ClientStorm.resetMetrics();
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done || !ready || mc.player == null || mc.level == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        double age = active == null ? -1 : active.age(mc.level.getGameTime(), partial);
        String name = null;
        if (t >= 21 && t < 38) name = "clear";
        if (t >= 97 && t < 120) name = "cancel";
        if (t >= 187 && t < 207) name = "gather";
        if (t >= 249 && t < 265) name = "third";
        if (t >= 342 && t < 368) name = "deck";
        if (age >= 2 && age < 9) name = "start";
        if (age >= 12 && age < 19) name = "cooldown";
        if (age >= 35 && age < 53) name = "open";
        if (age >= 73 && age < 96) name = "under";
        if (age >= 127 && age < 145) name = "roof";
        if (age >= 190 && age < 209) name = "outside";
        if (age >= 219 && age < 241) name = "drift";
        if (age >= 398 && age < 456) name = "overlap";
        if (age >= 709 && age < 720) name = "last";
        if (age >= 721 && age < 734) name = "stop";
        if (age >= 751 && age < 769) name = "fade";
        if (age >= 789 && age < 829) name = "remaining";
        if (age >= 840 && age < 858 && !HITS.isEmpty()) name = "strike";
        if (age >= 879 && age < 900) name = "after";
        if (name == null || !SHOTS.add(name)) return;
        try (var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            frame.writeToFile(REPORT.resolveSibling(name + ".png"));
        }
        LOG.add(name + " age=" + age + " chant=" + progress + " mana=" + ClientMana.current().orElse(-1)
                + " " + ClientStorm.metrics() + " position=" + mc.player.position());
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("server.txt"), List.copyOf(SERVER));
        Files.write(REPORT.resolveSibling("samples.txt"), LOG);
        Files.writeString(REPORT, status + " interrupted=" + interrupted + " cooldown=" + cooldown + " frames=" + SHOTS);
        mc.stop();
    }
}
