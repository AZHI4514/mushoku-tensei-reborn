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
import java.util.UUID;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import com.azhi.mushoku.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Block;

/** Two R casts in a new, disposable flat world. Only the server decides hits and expiry. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class IceFortressCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.iceFortress.report"));
    private static final Set<String> VIEWS = new HashSet<>();
    private static final List<String> LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final int[] LANES = {0, -3, 2};
    private static final String[] NAMES = {"center", "edge", "gap"};
    private static boolean started, done, selected;
    private static int cooldowns, ticks, t, secondPress, packetHits, settled, lastImpact;
    private static volatile boolean ready, turn, finished;
    private static volatile String failure;
    private static BlockPos center;
    private static UUID player;
    private static Villager occupant;
    private static long born = -1, later = -1;
    private static volatile int age = -1;
    private static Arrow arrow;
    private static UUID water;
    private static int arrowHits, waterHits;
    private static volatile int embedded = -1;
    private static final List<IceFortressBloom> BLOOMS = new ArrayList<>();

    @SubscribeEvent public static void bloom(IceFortressBloom.Received event) {
        BLOOMS.add(event.bloom);
    }

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.ICE_FORTRESS)
                    && v.data().bar().equals(List.of(Spell.ICE_FORTRESS));
        if (event.payload instanceof SpellUiPackets.Cooldown cd
                && cd.spell().toString().equals(Spell.ICE_FORTRESS) && cd.duration() == 10) cooldowns++;
    }

    private static void check(boolean ok, String message) {
        if (!ok && failure == null) failure = message;
    }

    private static BlockPos stop(int index) {
        return center.east(LANES[index]).above().south(index == 2 ? 4 : 0);
    }

    @SubscribeEvent public static void impact(WaterImpact.Hit event) {
        if (!event.impact.id().equals(water)) return;
        var hit = event.impact;
        check(waterHits < 3 && stop(waterHits).equals(hit.block())
                && Math.abs(hit.point().z - stop(waterHits).getZ()) < .001, "wrong impact " + hit);
        LOG.add("water " + NAMES[waterHits++] + " " + hit.block() + " " + hit.point());
    }

    @SubscribeEvent public static void impactPacket(WaterImpact.Received event) {
        if (center == null) return;
        check(packetHits < 3 && stop(packetHits).equals(event.impact.block()), "client/server impact mismatch");
        packetHits++;
        lastImpact = t;
    }

    private static void place(ServerPlayer p, BlockPos pos, float pitch) {
        p.connection.teleport(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, pitch);
    }

    private static void setup(ServerPlayer p) {
        var level = p.serverLevel();
        level.setDayTime(2400);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        place(p, center.north(10), (float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 10)));
        level.setBlockAndUpdate(center.west(2), Blocks.BRICKS.defaultBlockState());
        level.setBlockAndUpdate(center.east(3), Blocks.ICE.defaultBlockState());
        level.setBlockAndUpdate(center.east(4), Blocks.ICE.defaultBlockState());
        level.setBlockAndUpdate(stop(2), Blocks.RED_CONCRETE.defaultBlockState());
        occupant = EntityType.VILLAGER.create(level);
        occupant.setPos(Vec3.atBottomCenterOf(center.east(2)));
        occupant.setNoAi(true);
        occupant.setPersistenceRequired();
        check(level.addFreshEntity(occupant), "no gap occupant");
        PlayerMana.setCap(p, 100);
        PlayerMana.fill(p);
        level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),
                "mushoku spell learn @s water_ice_fortress");
        ready = true;
    }

    // The player can finish casting before the level advances its clock. Timestamp the
    // actual transaction, then cross-check the independently received bloom packet.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityMultiPlaceEvent event) {
        if (!ready || event.getEntity() == null || !event.getEntity().getUUID().equals(player)
                || !(event.getLevel() instanceof ServerLevel level)) return;
        if (born < 0) {
            born = level.getGameTime();
            LOG.add("first " + born + " " + center);
        } else {
            later = level.getGameTime();
            LOG.add("second " + later + " " + center.east(9));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void server(LevelTickEvent.Post event) {
        if (!ready || finished || failure != null || !(event.getLevel() instanceof ServerLevel level)
                || level != level.getServer().overworld()) return;
        var p = level.getServer().getPlayerList().getPlayer(player);
        var data = IceFortressData.get(level);
        long now = level.getGameTime();
        if (born < 0) return;
        if (age < 0) {
            LOG.add("first observed at level post " + now);
            check(data.owns(center), "missing wall after transaction");
            check(!data.owns(center.east(3)) && !data.owns(center.west(2)), "claimed existing wall cells");
            check(level.isEmptyBlock(center.east(2)) && level.isEmptyBlock(center.east(2).above())
                    && data.owns(center.east(2).above(2)), "incorrect real opening");
        }
        age = (int) (now - born);
        if (age == 30) {
            check(occupant.getHealth() == occupant.getMaxHealth() && !FieldFreeze.trapped(occupant)
                    && occupant.getTicksFrozen() == 0, "occupant frozen or hurt");
            occupant.discard();
            place(p, center.north(10), 0);
        }
        for (int i = 0; i < 3; i++) {
            var origin = Vec3.atCenterOf(center.east(LANES[i]).above().north(8));
            if (age == 55 + i * 24) {
                arrow = EntityType.ARROW.create(level);
                arrow.setPos(origin);
                arrow.setNoGravity(true);
                arrow.setDeltaMovement(0, 0, 1.2);
                check(level.addFreshEntity(arrow), "arrow spawn");
            }
            if (age == 75 + i * 24) {
                check(arrowHits == i + 1, "missing arrow " + i);
                embedded = -1;
                arrow.discard();
                arrow = null;
            }
            if (age == 131 + i * 24) {
                var shot = ModEntities.WATER_BALL.get().create(level);
                shot.setPos(origin);
                shot.setDeltaMovement(0, 0, .9);
                water = shot.getUUID();
                check(level.addFreshEntity(shot), "water spawn");
            }
        }
        if (arrow != null && arrow.shakeTime > 0 && embedded < 0) {
            var end = stop(arrowHits);
            check(Math.abs(arrow.getZ() - end.getZ()) < .1 && arrow.blockPosition().south().equals(end),
                    "wrong arrow " + arrow.position() + " expected " + end);
            LOG.add("arrow " + NAMES[arrowHits] + " " + end + " " + arrow.position());
            embedded = arrowHits++;
        }
        var second = center.east(9);
        if (age == 210) {
            check(arrowHits == 3 && waterHits == 3, "missing projectile results");
            level.setBlockAndUpdate(center.west(1).above(), Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlock(center.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(center.above(2), Blocks.ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
            place(p, second.north(10), (float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 10)));
            turn = true;
        }
        if (now == later + 30 && later >= 0) place(p, center.east(4).north(14), 0);
        if (age == 479) check(later > born && data.owns(center) && data.owns(second),
                "both walls needed at 479, born " + born + "/" + later + " now " + now);
        if (age == 480) {
            check(level.isEmptyBlock(center) && data.owns(second) && level.getBlockState(second).is(Blocks.ICE),
                    "independent expiry at 480");
            LOG.add("first gone " + now + " second intact");
        }
        if (later >= 0 && now - later == 479) check(data.owns(second), "early second expiry");
        if (later >= 0 && now - later == 480) {
            check(level.isEmptyBlock(second) && !data.owns(second), "second expiry");
            check(level.getBlockState(center.west(2)).is(Blocks.BRICKS)
                    && level.getBlockState(center.east(3)).is(Blocks.ICE)
                    && level.getBlockState(center.east(4)).is(Blocks.ICE)
                    && level.getBlockState(center.west(1).above()).is(Blocks.OAK_PLANKS)
                    && level.getBlockState(center.above(2)).is(Blocks.ICE), "lost protected blocks");
            LOG.add("second gone " + now + " bricks, natural ice, planks and replacement ice intact");
            finished = true;
        }
    }

    private static void press(boolean down) {
        var key = InputConstants.getKey("key.keyboard.r");
        KeyMapping.set(key, down);
        if (down) KeyMapping.click(key);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 2500 || failure != null) {
            finish(mc, "FAIL " + failure + " ticks " + ticks + " age " + age);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("IceFortress", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("IceFortress", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null || mc.screen != null) return;
        if (center == null && mc.player.onGround()) {
            player = mc.player.getUUID();
            center = mc.player.blockPosition().south(10);
            var server = mc.getSingleplayerServer();
            server.execute(() -> setup(server.getPlayerList().getPlayer(player)));
        }
        if (!ready || !selected || t == 0 && ClientMana.current().orElse(0) != 100) return;
        mc.setWindowActive(true);
        t++;
        if (t == 32 || t == 78) press(true);
        if (t == 51 || t == 248) press(false);
        if (turn && secondPress == 0) secondPress = t + 12;
        if (secondPress != 0) {
            if (t == secondPress) press(true);
            if (t == secondPress + 170) press(false);
        }
        if (finished) settled++;
        if (finished && VIEWS.contains("expired")) {
            check(cooldowns == 2 && packetHits == 3 && BLOOMS.size() == 2
                    && BLOOMS.getFirst().center().equals(center) && BLOOMS.getLast().center().equals(center.east(9))
                    && ClientMana.current().orElse(0) == 76, "cooldowns, hits, blooms or mana");
            check(BLOOMS.getFirst().born() == born && BLOOMS.getLast().born() == later, "wall clock mismatch");
            finish(mc, failure != null ? "FAIL " + failure : "PASS 2 casts, 2 cooldowns, 6 impacts, 480 ticks each");
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done || !ready || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.iceFortressProgress(mc.player, partial);
        int mana = ClientMana.current().orElse(-1);
        int elapsed = age;
        String view = null;
        if (t > 62 && t < 76 && progress < 0 && mana == 100 && mc.level.isEmptyBlock(center)) view = "cancel";
        if (progress > .85 && progress < .97 && mana == 100) view = "hand";
        if (!BLOOMS.isEmpty() && mc.level.getBlockState(center).is(Blocks.ICE)) {
            double clock = mc.level.getGameTime() + partial - BLOOMS.getFirst().born();
            if (clock >= 2 && clock < 6) view = "rise";
            if (clock >= 11 && clock < 16) view = "crest";
            if (elapsed >= 41 && elapsed < 53) view = "gap";
            if (elapsed >= 55 && elapsed < 125) {
                int lane = embedded;
                if (lane >= 0 && (elapsed - 55) % 24 >= 14) view = "arrow-" + NAMES[lane];
            }
            if (elapsed >= 131 && elapsed < 205) {
                for (var entity : mc.level.entitiesForRendering()) {
                    if (!(entity instanceof WaterBallEntity ball)) continue;
                    double z = ball.zOld + partial * (ball.getZ() - ball.zOld) - center.getZ();
                    if (z < -4.5 || z > -1) continue;
                    for (int i = 0; i < 3; i++) if (Math.abs(ball.getX() - stop(i).getX() - .5) < .02)
                        view = "water-" + NAMES[i];
                }
                if (view == null && packetHits > 0 && t >= lastImpact + 2 && t <= lastImpact + 5)
                    view = "hit-" + NAMES[packetHits - 1];
            }
            if (elapsed >= 450 && elapsed < 475 && mc.level.getBlockState(center.east(9)).is(Blocks.ICE))
                view = "both";
        }
        if (elapsed > 492 && elapsed < 530 && mc.level.isEmptyBlock(center)
                && mc.level.getBlockState(center.east(9)).is(Blocks.ICE)) view = "later";
        // The block packet arrives before the section mesh has been rebuilt.
        if (settled >= 20 && mc.level.isEmptyBlock(center.east(9))) view = "expired";
        if (view == null || !VIEWS.add(view)) return;
        LOG.add("capture " + view + " " + t + " age " + elapsed + " mana " + mana + " progress " + progress);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(view + ".png"));
        }
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        Files.write(REPORT.resolveSibling("frames.txt"), LOG);
        Files.writeString(REPORT, result + " " + VIEWS);
        mc.stop();
    }
}
