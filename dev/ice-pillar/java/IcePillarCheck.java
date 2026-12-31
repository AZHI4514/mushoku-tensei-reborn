package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.IcePillar;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.registry.ModBlocks;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Arrow;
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
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real client, local survival player and a fresh flat save. No probe code in release builds. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IcePillarCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.icepillar.report"));
    private static final boolean SETTLED = Boolean.getBoolean("mushoku.icepillar.settled");
    private static int clearTicks;
    private static final boolean REOPEN = Boolean.getBoolean("mushoku.icepillar.reopen");
    private static final List<String> LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final Set<String> VIEWS = new HashSet<>();
    private static final long[] born = {-1, -1, -1};
    private static final int[] previous = {-1, -1, -1};
    private static final int[] expected = {4, 2, 4};
    private static boolean started, done, selected;
    private static volatile boolean ready, saved, restored, cleared;
    private static volatile String failure;
    private static int ticks, t, cooldowns, blooms;
    private static BlockPos base;
    private static ServerPlayer player;
    private static Villager target;
    private static Arrow arrow;

    // All positions are the northwest bottom cell, including the one directly under the player.
    private static BlockPos site(int i) { return base.offset(i == 0 ? 0 : i == 1 ? 5 : -5, 0, 0); }
    private static BlockPos neighbor() { return site(2).west(); }
    private static BlockPos replaced() { return base.east().above(2); }
    private static BlockPos mined() { return base.above(); }

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.ICE_PILLAR)
                    && v.data().bar().equals(List.of(Spell.ICE_PILLAR));
        if (event.payload instanceof SpellUiPackets.Cooldown cd && cd.spell().toString().equals(Spell.ICE_PILLAR)) {
            if (cd.duration() != (cooldowns == 2 ? 20 : 10)) failure = "cooldown " + cd.duration();
            cooldowns++;
        }
    }

    @SubscribeEvent public static void bloom(FieldBloom.Received event) { blooms++; }

    private static void require(boolean valid, String msg) {
        if (!valid && failure == null) failure = msg;
    }

    private static void aim(ServerPlayer p, int i) {
        var pos = site(i).south().east();
        int distance = i == 2 ? 0 : 7;
        float pitch = distance == 0 ? 90 : (float) Math.toDegrees(Math.atan2(p.getEyeHeight(), distance));
        p.connection.teleport(pos.getX() + .5, pos.getY(), pos.getZ() + .5 - distance, 0, pitch);
        if (i > 0) {
            long threshold = ChantMastery.THRESHOLD;
            var mastery = new ChantMastery(threshold, threshold, i == 2 ? threshold : 0);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER, mastery));
            PlayerSpells.sync(p);
        }
    }

    private static void setup(ServerPlayer p) {
        player = p;
        var level = p.serverLevel();
        var server = level.getServer();
        if (REOPEN) {
            for (int i = 0; i < 3; i++) checkSave(level, i, SETTLED);
            restored = !SETTLED && failure == null;
            ready = true;
            return;
        }
        level.setDayTime(2800);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
        for (int x = -1; x <= 2; x++) for (int z = 0; z < 2; z++)
            level.setBlockAndUpdate(site(1).offset(x, 2, z), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(neighbor(), Blocks.ICE.defaultBlockState());
        target = EntityType.VILLAGER.create(level);
        target.setNoAi(true);
        target.setPersistenceRequired();
        target.setPos(base.getX() + 1.5, base.getY(), base.getZ() + 3.5);
        level.addFreshEntity(target);
        aim(p, 0);
        PlayerMana.setCap(p, 100);
        PlayerMana.fill(p);
        server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),
                "mushoku spell learn @s water_ice_pillar");
        ready = true;
    }

    private static void checkSave(ServerLevel level, int i, boolean expired) {
        var data = IcePillarData.get(level);
        for (int y = 0; y < expected[i]; y++) for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
            var pos = site(i).offset(dx, y, dz);
            var state = level.getBlockState(pos);
            boolean live = !expired && !pos.equals(mined()) && !pos.equals(replaced());
            require(data.owns(pos) == live && (pos.equals(replaced()) ? state.is(Blocks.GOLD_BLOCK)
                    : live ? state.is(ModBlocks.PILLAR_ICE.get()) : state.isAir()), "ownership or state " + pos + " " + state);
        }
        require(level.getBlockState(neighbor()).is(Blocks.ICE) && level.getBlockState(site(1).above(2)).is(Blocks.OAK_PLANKS)
                && level.getBlockState(base.below()).is(Blocks.GRASS_BLOCK), "vanilla ice, roof or ground lost");
    }

    // Remote player input can run after the world post event. Sample after the connection tick too.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void observe(ServerTickEvent.Post event) {
        if (!ready || done || failure != null || event.getServer() != player.getServer()) return;
        var level = player.serverLevel();
        long now = level.getGameTime();
        if (REOPEN) {
            for (int i = 0; i < 3; i++) {
                long age = now - born[i];
                boolean expired = age >= IcePillar.DURATION;
                if (age == 479 || age == 480 || age == 481) {
                    checkSave(level, i, expired);
                    LOG.add("site=" + i + " age=" + age + " expired=" + expired);
                }
            }
            if (!cleared && now - born[2] >= 481) {
                for (int i = 0; i < 3; i++) checkSave(level, i, true);
                cleared = true;
            }
            return;
        }
        if (saved) return;
        for (int i = 0; i < 3; i++) {
            int height = 0;
            while (height <= 4 && level.getBlockState(site(i).above(height)).is(ModBlocks.PILLAR_ICE.get())) height++;
            if (height == previous[i]) continue;
            if (height == 1) born[i] = now;
            require(height == previous[i] + 1 && height <= expected[i], "skipped layer " + i + " " + height);
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                var top = site(i).offset(x, height, z);
                require(!level.getBlockState(top).is(ModBlocks.PILLAR_ICE.get()), "unraised cell solid");
                if (height > 0) require(level.getBlockState(top.below()).is(ModBlocks.PILLAR_ICE.get())
                        && !level.getBlockState(top.below()).getCollisionShape(level, top.below()).isEmpty(), "incomplete collision");
            }
            if (i == 2 && height > 0) require(Math.abs(player.getY() - (base.getY() + height)) < .001,
                    "server feet " + player.getY() + " at height " + height);
            LOG.add("tick=" + now + " site=" + i + " height=" + height + " feet=" + player.getY());
            previous[i] = height;
        }
    }

    private static void key(boolean down) {
        var key = InputConstants.getKey("key.keyboard.r");
        KeyMapping.set(key, down);
        if (down) KeyMapping.click(key);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2500 || failure != null) {
            finish(mc, "FAIL " + failure + " tick=" + t);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            if (REOPEN) {
                var lines = Files.readAllLines(REPORT.resolveSibling("center.txt"));
                base = BlockPos.of(Long.parseLong(lines.getFirst()));
                for (int i = 0; i < 3; i++) born[i] = Long.parseLong(lines.get(i + 1));
                mc.createWorldOpenFlows().openWorld("IcePillar", () -> mc.setScreen(title));
            } else {
                var settings = new LevelSettings("IcePillar", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("IcePillar", settings, new WorldOptions(235711L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), title);
            }
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null || mc.screen != null) return;
        mc.setWindowActive(true);
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (t == 0 && (mc.player.onGround() || REOPEN)) {
            if (!REOPEN) base = mc.player.blockPosition().south(6).west();
            t = 1;
            server.execute(() -> setup(server.getPlayerList().getPlayer(id)));
        }
        if (!ready || (!REOPEN && !selected)) return;
        t++;
        if (REOPEN) {
            // Receiving the block change precedes the section mesh rebuild. Give the renderer time.
            if (cleared && !ice(mc, site(2))) clearTicks++;
            if (SETTLED && VIEWS.contains("settled")) finish(mc, "PASS persisted final frame");
            else if (cleared && VIEWS.containsAll(List.of("restored", "cleared")))
                finish(mc, "PASS saved leases, staggered 480-tick expiry and preserved replacements");
            return;
        }
        if (t == 20 || t == 70 || t == 300 || t == 412) key(true);
        if (t == 40 || t == 240 || t == 368 || t == 424) key(false);
        if (t == 56) require(ClientMana.current().orElse(-1) == 100 && !ice(mc, base), "cancel");
        if (t == 94) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 153) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (t == 250) server.execute(() -> {
            require(previous[0] == 4 && player.getData(PlayerMana.MANA) == 88, "flat cast");
            var level = player.serverLevel();
            arrow = EntityType.ARROW.create(level);
            arrow.setPos(base.getX() + 1.5, base.getY() + 1.25, base.getZ() - 3.5);
            arrow.setDeltaMovement(0, 0, 1);
            arrow.setNoGravity(true);
            level.addFreshEntity(arrow);
        });
        if (t == 282) server.execute(() -> {
            require(arrow.tickCount > 5 && Math.abs(arrow.getZ() - base.getZ()) < .1
                    && target.getHealth() == target.getMaxHealth(), "arrow crossed cover or missed the face");
            LOG.add("arrow=" + arrow.position() + " wallZ=" + base.getZ() + " target hp=" + target.getHealth());
            aim(player, 1);
        });
        if (t == 388) server.execute(() -> {
            require(previous[1] == 2 && player.getData(PlayerMana.MANA) == 76, "roof cast");
            aim(player, 2);
        });
        if (t == 440) {
            require(mc.player.onGround() && Math.abs(mc.player.getY() - base.getY() - 4) < .001
                    && mc.player.getHealth() == 20 && mc.player.getTicksFrozen() == 0, "client could not stand " + mc.player.position());
            server.execute(() -> {
                require(previous[2] == 4 && player.getData(PlayerMana.MANA) == 64 && player.onGround()
                        && player.getHealth() == 20, "standing or mana");
                player.connection.teleport(base.getX() + .5, base.getY(), base.getZ() - 2.5, 0, 0);
            });
        }
        if (t == 456) server.execute(() -> {
            var level = player.serverLevel();
            require(player.gameMode.destroyBlock(mined()), "survival mining");
            require(level.setBlockAndUpdate(replaced(), Blocks.GOLD_BLOCK.defaultBlockState()), "replacement");
            for (int i = 0; i < 3; i++) checkSave(level, i, false);
            player.connection.teleport(base.getX() + 1, base.getY(), base.getZ() - 9, 0, -2);
            saved = true;
        });
        if (t >= 482 && saved && failure == null) {
            Files.write(REPORT.resolveSibling("center.txt"), List.of(Long.toString(base.asLong()),
                    Long.toString(born[0]), Long.toString(born[1]), Long.toString(born[2])));
            boolean pass = cooldowns == 3 && blooms == 10 && ClientMana.current().orElse(-1) == 64
                    && VIEWS.containsAll(List.of("hand", "third", "flat", "arrow", "roof", "stand", "edited"));
            finish(mc, (pass ? "PASS " : "FAIL ") + "three casts cooldowns=" + cooldowns + " blooms=" + blooms);
        }
    }

    private static boolean ice(Minecraft mc, BlockPos pos) {
        return mc.level.getBlockState(pos).is(ModBlocks.PILLAR_ICE.get());
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (t < 5 || done || mc.level == null || mc.player == null || !ready) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.icePillarProgress(mc.player, partial);
        String view = null;
        if (REOPEN) {
            if (restored && ice(mc, base)) view = "restored";
            if (clearTicks >= 30) view = SETTLED ? "settled" : "cleared";
        } else {
            if (t > 51 && t < 65 && !ice(mc, base)) view = "cancel";
            if (progress > .28 && t < 150) view = "third";
            if (progress > .83 && t < 227) view = "hand";
            if (t < 248 && ice(mc, base)) {
                int h = 1;
                while (h < 4 && ice(mc, base.above(h))) h++;
                view = h == 4 ? "flat" : "rise-" + h;
            }
            if (t >= 266 && t < 280) view = "arrow";
            if (t >= 374 && t < 385 && ice(mc, site(1).above())) view = "roof";
            if (t >= 431 && t < 439 && ice(mc, site(2).above(3))) view = "stand";
            if (t >= 474 && saved) view = "edited";
        }
        if (view == null || !VIEWS.add(view)) return;
        LOG.add("capture " + t + " " + view + " " + progress + " " + ClientMana.current());
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(view + ".png"));
        }
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling(SETTLED ? "settled-frames.txt" : REOPEN ? "reopened-frames.txt" : "frames.txt"), LOG);
        Files.writeString(REPORT, result + " " + VIEWS);
        mc.stop();
    }
}
