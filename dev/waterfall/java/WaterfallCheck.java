package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Five casts via the normal input and network path. Reopen with a new client process. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class WaterfallCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.waterfall.report"));
    private static final boolean BANK = Boolean.getBoolean("mushoku.waterfall.bank");
    private static final boolean REOPEN = Boolean.getBoolean("mushoku.waterfall.reopen");
    private static final InputConstants.Key KEY = InputConstants.getKey("key.keyboard.r");
    private static final String[] NAMES = {"ledge", "stairs", "pool", "left", "pair"};
    private static final int[] X = {-18, 0, 18, -20, -16};
    private static final long[] START = {-1, -1, -1, -1, -1};
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final List<String> LOG = new ArrayList<>();
    private static final List<String> SERVER = new ArrayList<>();
    private static boolean started, selected, launching;
    private static volatile boolean done;
    private static volatile boolean ready, restored, dry;
    private static volatile String failure;
    private static volatile int count;
    private static volatile long now;
    private static int ticks, t, cooldowns, sent, waiting;
    private static BlockPos base;
    private static ServerPlayer player;

    private static BlockPos foot(int i) { return base.east(X[i]); }
    private static BlockPos mouth(int i) { return foot(i).above(6); }

    @SubscribeEvent public static void receive(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View view)
            selected = view.data().selected().orElse("").equals(Spell.WATERFALL)
                    && view.data().bar().equals(List.of(Spell.WATERFALL));
        if (event.payload instanceof SpellUiPackets.Cooldown cd
                && cd.spell().toString().equals(Spell.WATERFALL) && cd.duration() == 10) cooldowns++;
    }

    private static void look(int i, boolean aim) {
        var at = foot(aim || i < 3 ? i : 0).north(12).above(3);
        float pitch = aim ? (float) Math.toDegrees(Math.atan2(player.getEyeHeight() - 3.5, 12.5)) : 6;
        player.connection.teleport(at.getX() + .5, at.getY(), at.getZ() + .5, 0, pitch);
        if (aim && !mouth(i).equals(Waterfalls.aim(player)))
            failure = "incorrect fixture " + i + " " + Waterfalls.aim(player) + " expected " + mouth(i);
    }

    private static void prepare(ServerLevel level) {
        level.setDayTime(2800);
        for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_DOFIRETICK,
                GameRules.RULE_WEATHER_CYCLE)) level.getGameRules().getRule(rule).set(false, level.getServer());
        for (int i = 0; i < 3; i++) {
            var p = foot(i);
            for (int x = -6; x <= 6; x++) {
                level.setBlockAndUpdate(p.offset(x, 2, -12), Blocks.STONE_BRICKS.defaultBlockState());
                for (int y = 0; y <= 6; y++) for (int z = 1; z <= 3; z++)
                    level.setBlockAndUpdate(p.offset(x, y, z), (y == 6 ? Blocks.GRASS_BLOCK
                            : (x + y) % 4 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState());
                if (i == 1) for (int z = 0; z < 5; z++) for (int y = 0; y < 5 - z; y++)
                    level.setBlockAndUpdate(p.offset(x, y, -z), Blocks.SMOOTH_STONE.defaultBlockState());
            }
        }
        for (int x = -3; x <= 3; x++) for (int z = -4; z <= -1; z++)
            level.setBlockAndUpdate(foot(2).offset(x, -1, z), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(foot(0).east(3), Blocks.FIRE.defaultBlockState());
        PlayerMana.setCap(player, 100);
        PlayerMana.fill(player);
        level.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                "mushoku spell learn @s water_waterfall");
        look(BANK ? 2 : 0, true);
        if (BANK) {
            // A high outlet off to one side exercises culling from below. Its water
            // falls onto an isolated lava source, never into the original pool.
            var lava = foot(2).west(5).below();
            level.setBlockAndUpdate(lava, Blocks.LAVA.defaultBlockState());
            var high = lava.above(111);
            level.setBlockAndUpdate(high.south(), Blocks.STONE.defaultBlockState());
            var place = player.position();
            player.setPos(high.getX() + .5, high.getY() - 1, high.getZ() - 4.5);
            player.setXRot(0);
            if (!Waterfalls.activate(player)) failure = "high shaft not created";
            player.setPos(place);
            look(2, true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void clock(LevelTickEvent.Post event) {
        if (!ready || event.getLevel() != player.level() || failure != null || done) return;
        var level = player.serverLevel();
        if (!level.tickRateManager().runsNormally()) return;
        var data = Waterfalls.get(level);
        long tick = level.getGameTime();
        if (BANK) {
            if (count == 0 && data.supplying(mouth(2), tick)) {
                START[2] = data.startedAt(mouth(2));
                count = 1;
            }
            if (count == 1) {
                long age = tick - START[2];
                if (age == 20) look(2, false);
                var lava = foot(2).west(5).below();
                if (age == 60 && (!data.wet(foot(2).north(), tick) || !data.wet(lava.above(), tick)
                        || !level.getBlockState(lava).is(Blocks.LAVA) || !level.getFluidState(lava).isSource()
                        || !level.getFluidState(foot(2).north().below()).isSource()))
                    failure = "pool or lava contact failed";
                if (age == 95) {
                    var target = foot(2);
                    player.connection.teleport(target.getX() + .5, target.getY(), target.getZ() + .28, 0, 0);
                    player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    player.igniteForSeconds(5);
                }
                if (age == 96) {
                    SERVER.add("caster burning=" + player.isOnFire() + " motion=" + player.getDeltaMovement());
                    if (player.isOnFire() || player.getDeltaMovement().z >= 0) failure = "caster escaped current";
                }
            }
            now = tick;
            return;
        }
        if (count < 5 && data.supplying(mouth(count), tick)) {
            // Player ticks can open an outlet after LevelTick.Post. Never restart its clock here.
            START[count] = data.startedAt(mouth(count));
            SERVER.add(NAMES[count] + " start=" + START[count] + " observed=" + tick
                    + " " + mouth(count) + " mana=" + player.getData(PlayerMana.MANA));
            count++;
        }
        for (int i = 0; i < count; i++) {
            long age = tick - START[i];
            boolean supply = data.supplying(mouth(i), tick);
            if (supply && data.startedAt(mouth(i)) != START[i]) failure = "outlet clock changed " + NAMES[i];
            if (supply != (age < 480)) failure = NAMES[i] + " supply at age " + age + " = " + supply;
            if (age == 479 || age == 480) {
                boolean wet = data.wet(mouth(i), tick);
                boolean tail = data.wet(mouth(i).below(), tick);
                SERVER.add(NAMES[i] + " tick=" + tick + " age=" + age + " supply=" + supply + " wet=" + wet + " tail=" + tail);
                if (wet != supply || !tail) failure = NAMES[i] + " wrong shutoff or lost runoff age " + age;
            }
            if (age == 60) {
                var target = i == 1 ? foot(i).north(6) : i == 2 ? foot(i).north() : foot(i).north(4);
                if (!data.wet(target, tick)) failure = "no runoff " + NAMES[i] + " at " + target;
                if (i == 0 && !level.isEmptyBlock(foot(0).east(3))) failure = "fire survived";
                if (i == 4 && (!data.wet(foot(0), tick) || !data.supplying(mouth(3), tick)))
                    failure = "staggered flows did not overlap";
            }
            if (!level.isEmptyBlock(mouth(i))) failure = "permanent source at " + mouth(i);
        }
        for (int x = -3; x <= 3; x++) for (int z = -4; z <= -1; z++) {
            var p = foot(2).offset(x, -1, z);
            if (!level.getBlockState(p).is(Blocks.WATER) || !level.getFluidState(p).isSource()) failure = "pool lost " + p;
        }
        if (REOPEN && !restored) {
            restored = data.supplying(mouth(3), tick) && data.supplying(mouth(4), tick) && data.wet(foot(0), tick);
            if (!restored) failure = "pair missing on disk";
            SERVER.add("reopened tick=" + tick + " ages=" + (tick - START[3]) + "," + (tick - START[4]));
        }
        if (REOPEN && tick - START[4] >= 535 && !dry) {
            dry = data.empty();
            if (!dry) failure = "orphan outlet after drainage";
            SERVER.add("dry tick=" + tick + " natural sources=28");
        }
        now = tick;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (failure != null || ++ticks > 4200) {
            finish(mc, "FAIL " + failure + " timeout=" + ticks + " count=" + count + " t=" + t + " sent=" + sent);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            if (REOPEN) {
                var lines = Files.readAllLines(REPORT.resolveSibling("outlets.txt"));
                base = BlockPos.of(Long.parseLong(lines.getFirst()));
                for (int i = 0; i < 5; i++) START[i] = Long.parseLong(lines.get(i + 1));
                count = 5;
                mc.createWorldOpenFlows().openWorld("Waterfall", () -> mc.setScreen(title));
            } else {
                var settings = new LevelSettings("Waterfall", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("Waterfall", settings, new WorldOptions(235711L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), title);
            }
            return;
        }
        if (mc.level == null || mc.player == null || mc.getOverlay() != null || mc.screen != null) return;
        mc.setWindowActive(true);
        var server = mc.getSingleplayerServer();
        if (!launching && mc.player.onGround()) {
            launching = true;
            if (!REOPEN) base = mc.player.blockPosition().south(12);
            var id = mc.player.getUUID();
            server.execute(() -> {
                player = server.getPlayerList().getPlayer(id);
                if (!REOPEN) prepare(player.serverLevel());
                else look(4, false);
                ready = true;
            });
        }
        if (!ready || !selected) return;
        t++;
        if (REOPEN) {
            if (dry && CAPTURES.contains("dry"))
                finish(mc, restored && CAPTURES.containsAll(List.of("restored", "single", "dry")) ? "PASS reopened" : "FAIL reopen frames");
            return;
        }
        if (BANK) {
            if (t == 60) press();
            if (count != 0) {
                KeyMapping.set(KEY, false);
                if (now - START[2] > 112) finish(mc, CAPTURES.contains("bank") ? "PASS bank" : "FAIL no bank");
            }
            if (t > 430) failure = "bank cast missing";
            return;
        }
        if (t == 24) press();
        if (t == 48) KeyMapping.set(KEY, false);
        if (t == 75) { press(); sent++; }
        if (sent == 0 || count < sent) {
            if ((t > 375 && count == 0) || (count > 0 && now - START[count - 1] > 400))
                failure = "cast never started";
            return;
        }
        KeyMapping.set(KEY, false);
        long age = now - START[sent - 1];
        int index = sent - 1;
        if (age >= 15 && waiting == 0) {
            waiting = 1;
            server.execute(() -> look(index, false));
        }
        if (age > 150 && waiting == 1) failure = "no screenshot " + NAMES[index];
        if (age >= 86 && waiting == 1 && CAPTURES.contains(NAMES[index])) {
            waiting = 2;
            if (sent == 5) {
                var lines = new ArrayList<String>();
                lines.add(Long.toString(base.asLong()));
                for (long start : START) lines.add(Long.toString(start));
                Files.write(REPORT.resolveSibling("outlets.txt"), lines);
                boolean ok = cooldowns == 5 && ClientMana.current().orElse(0) == 40
                        && CAPTURES.containsAll(List.of("cancel", "hand", "cooldown", "ledge2"));
                finish(mc, (ok ? "PASS" : "FAIL") + " five R casts, mana=" + ClientMana.current() + " cooldowns=" + cooldowns);
            } else server.execute(() -> look(index + 1, true));
        }
        if (age >= 111 && waiting == 2 && sent < 5) {
            press();
            sent++;
            waiting = 0;
        }
    }

    private static void press() {
        KeyMapping.set(KEY, true);
        KeyMapping.click(KEY);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || done || mc.level == null || mc.player == null) return;
        double charge = ClientChant.waterfallProgress(mc.player, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        String name = null;
        if (BANK) {
            if (count > 0 && now - START[2] >= 60 && now - START[2] < 90) name = "bank";
        } else if (REOPEN) {
            if (dry) name = "dry";
            else if (t > 35 && restored && now - START[3] < 470) name = "restored";
            else if (now - START[3] > 525 && now - START[4] < 460) name = "single";
        } else if (count == 0) {
            if (t > 60 && t < 74 && charge < 0 && ClientMana.current().orElse(0) == 100) name = "cancel";
            if (charge > .88) name = "hand";
        } else {
            long age = now - START[count - 1];
            if (count == 1 && age < 9 && cooldowns == 1) name = "cooldown";
            if (age >= 46 && age < 70) name = NAMES[count - 1];
            if (count == 1 && age >= 74 && age <= 85) name = "ledge2";
        }
        if (name == null || !CAPTURES.add(name)) return;
        LOG.add(name + " tick=" + now + " charge=" + charge + " mana=" + ClientMana.current());
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(name + ".png"));
        }
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        KeyMapping.set(KEY, false);
        Files.write(REPORT.resolveSibling(REOPEN ? "reopen-frames.txt" : "frames.txt"), LOG);
        Files.write(REPORT.resolveSibling(REOPEN ? "reopen-server.txt" : "server.txt"), SERVER);
        Files.writeString(REPORT, result + " " + CAPTURES);
        mc.stop();
    }
}
