package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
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
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Actual R binding, client/server collision and two JVM lifetimes in a disposable world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ConfinementCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.confinement.report"));
    private static final boolean SHIELD = Boolean.getBoolean("mushoku.confinement.shield");
    private static final String SPELL = SHIELD ? Spell.PHYSICAL_SHIELD : Spell.CONFINEMENT;
    private static final boolean UNDERWATER = Boolean.getBoolean("mushoku.confinement.underwater");
    private static final boolean REOPEN = Boolean.getBoolean("mushoku.confinement.reopen");
    private static final boolean RECORD = Boolean.getBoolean("mushoku.confinement.record");
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();
    private static boolean started, done, pending, crossed, denied;
    private static volatile boolean ready, verified;
    private static int ticks, world, recorded;
    private static Vec3 center;
    private static final float AIM = (float) Math.toDegrees(Math.atan2(1.62, 10));
    private static float pitch = AIM;
    private static java.util.UUID sheepId;

    private static void pool(ServerPlayer p) {
        var level = p.serverLevel();
        var floor = BlockPos.containing(center);
        level.setDayTime(6000);
        // Look through six layers of water at the ground drawing.
        for (var pos : BlockPos.betweenClosed(floor.offset(-9, 0, -9), floor.offset(9, 5, 9))) {
            boolean rim = Math.max(Math.abs(pos.getX() - floor.getX()), Math.abs(pos.getZ() - floor.getZ())) == 9;
            level.setBlock(pos, (rim ? Blocks.STONE : Blocks.WATER).defaultBlockState(), 2);
        }
        level.setBlockAndUpdate(floor.offset(0, 9, -10), Blocks.STONE.defaultBlockState());
        // Block placement off the aim ray for one attempt, then restore the water.
        level.setBlockAndUpdate(floor.offset(2, 0, 0), Blocks.STONE.defaultBlockState());
        pitch = (float) Math.toDegrees(Math.atan2(10 + p.getEyeHeight(), 10));
    }

    private static void setup(ServerPlayer p) throws Exception {
        var level = p.serverLevel();
        var data = ConfinementData.get(level);
        PlayerMana.setCap(p, 100);
        PlayerMana.fill(p);
        if (REOPEN) {
            if (data.all().size() != 1) throw new AssertionError("Missing or duplicate saved seal");
            var seal = data.all().iterator().next();
            if (seal.physical() != SHIELD || !seal.toString().equals(Files.readString(REPORT.resolveSibling("sealed.txt"))))
                throw new AssertionError("Seal changed during restart");
            center = seal.origin();
            var catalog = SpellData.catalog();
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).grant(catalog.find(Spell.WATER), catalog)
                    .withMastery(Spell.School.WATER, SHIELD ? new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD) : ChantMastery.EMPTY)
                    .setSlot(Spell.WATER, true, catalog).select(Spell.WATER, catalog)
                    .withMastery(Spell.School.BARRIER, new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        } else {
            level.setDayTime(13100);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            center = Vec3.atBottomCenterOf(p.blockPosition().offset(0, 0, 10));
            if (UNDERWATER) {
                pool(p);
            } else {
                var sheep = EntityType.SHEEP.create(level);
                sheep.setPos(center);
                sheep.setNoAi(true);
                sheep.setPersistenceRequired();
                if (!level.addFreshEntity(sheep)) throw new AssertionError("Missing moving subject");
                sheepId = sheep.getUUID();
            }
            SpellCommands.grant(p, SpellData.catalog().find(SPELL));
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p)
                    .withMastery(Spell.School.BARRIER, SHIELD ? ChantMastery.EMPTY : new ChantMastery(THRESHOLD, THRESHOLD, 0)));
        }
        PlayerSpells.sync(p);
        p.connection.teleport(center.x, center.y + (UNDERWATER ? 10 : 0), center.z - 10, 0, pitch);
        ready = true;
    }

    @SubscribeEvent public static void message(ClientChatReceivedEvent.System event) {
        if (UNDERWATER && event.isOverlay() && event.getMessage().getContents() instanceof TranslatableContents text
                && text.getKey().equals("magic.mushoku_tensei_reborn.barrier_aim")) {
            String message = event.getMessage().getString();
            SAMPLES.add("blocked " + message);
            denied = message.contains("24") && !message.contains("水");
        }
        if (REOPEN && event.isOverlay() && event.getMessage().getContents() instanceof TranslatableContents text
                && text.getKey().equals("magic.mushoku_tensei_reborn.sealed")) denied = true;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (ERROR.get() != null || ++ticks > 2400) {
            finish(mc, "FAIL " + (ERROR.get() == null ? "timeout" : ERROR.get()));
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            if (REOPEN) mc.createWorldOpenFlows().openWorld("Confinement", () -> mc.setScreen(title));
            else {
                var settings = new LevelSettings("Confinement", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("Confinement", settings, new WorldOptions(235711L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), title);
            }
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (!pending && mc.player.onGround()) {
            pending = true;
            server.execute(() -> {
                try { setup(server.getPlayerList().getPlayer(id)); }
                catch (Throwable error) { ERROR.set(error); }
            });
        }
        if (!ready) return;
        mc.setWindowActive(true);
        world++;
        mc.player.setXRot(pitch);
        mc.player.setYRot(0);
        if (UNDERWATER) {
            if (world == 32 || world == 83) press(true);
            if (world == 39 || world == 340) press(false);
            var floor = BlockPos.containing(center);
            if (world == 55) {
                if (!denied) ERROR.set(new AssertionError("Wrong or missing placement message"));
                server.execute(() -> server.getPlayerList().getPlayer(id).serverLevel()
                        .setBlockAndUpdate(floor.offset(2, 0, 0), Blocks.WATER.defaultBlockState()));
            }
            if (world == 360) server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                var level = p.serverLevel();
                var seals = ConfinementData.get(level).all();
                verified = seals.size() == 1 && seals.iterator().next().origin().distanceTo(center) < .01
                        && p.getData(PlayerMana.MANA) == (SHIELD ? 88 : 0) && level.getFluidState(floor.above(5)).is(FluidTags.WATER);
                // The same camera must not see through a solid cover.
                for (var pos : BlockPos.betweenClosed(floor.offset(-8, 6, -8), floor.offset(8, 6, 8)))
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
            });
            if (world >= 405) {
                boolean ok = verified && CAPTURES.containsAll(Set.of("before", "drawing", "tracing", "closing", "sealed", "covered"));
                finish(mc, ok ? "PASS paid seal at pool floor, camera above water" : "FAIL pool samples, position or payment");
            }
        } else if (!REOPEN) {
            if (world == 25 || world == 94) press(true);
            if (world == 62 || world == 350) press(false);
            if (world == 125) server.execute(() -> {
                var sheep = server.getPlayerList().getPlayer(id).serverLevel().getEntity(sheepId);
                if (sheep == null) ERROR.set(new AssertionError("Lost subject before movement"));
                else sheep.teleportTo(center.x + 2, center.y, center.z);
            });
            if (world == 170) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (world == (SHIELD ? 229 : 245)) mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (world == 351) {
                mc.options.hideGui = true;
                pitch = -2;
            }
            if (world == 388) {
                pitch = 49;
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    var data = ConfinementData.get(p.serverLevel());
                    if (data.all().size() != 1 || p.getData(PlayerMana.MANA) != (SHIELD ? 88 : 0)) {
                        ERROR.set(new AssertionError("Failed cast or payment, count=" + data.all().size()));
                        return;
                    }
                    var view = data.all().iterator().next();
                    try { Files.writeString(REPORT.resolveSibling("sealed.txt"), view.toString()); }
                    catch (Exception e) { ERROR.set(e); }
                    p.serverLevel().setBlockAndUpdate(BlockPos.containing(center.add(0, 5, -6)), Blocks.STONE.defaultBlockState());
                    p.connection.teleport(center.x, center.y + 6, center.z - 6, 0, 49);
                    verified = view.physical() == SHIELD && view.origin().distanceTo(center) < .01 && view.owner().equals(id);
                });
            }
            if (world == 443) {
                pitch = 90;
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    var sheep = p.serverLevel().getEntity(sheepId);
                    if (sheep != null) sheep.discard(); // unobscured overhead reference
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.connection.teleport(center.x, center.y + 6, center.z, 0, 90);
                });
            }
            if (world == 499) {
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.connection.teleport(center.x, center.y, center.z - 10, 0, AIM);
                    p.setGameMode(GameType.SURVIVAL);
                });
                pitch = AIM;
            }
            if (world >= 515) {
                boolean ok = verified && CAPTURES.containsAll(Set.of("before", "cancel", "first", "third", "closing",
                        "sealed", "high", "overhead"));
                finish(mc, ok ? "PASS one paid seal" : "FAIL missing samples or wrong origin");
            }
        } else {
            if (world == 31) mc.options.keyUp.setDown(true);
            if (!crossed && world > 31 && mc.player.getZ() >= center.z - 4) {
                crossed = true;
                mc.options.keyUp.setDown(false);
                mc.options.keyDown.setDown(true);
            }
            if (world == 82) {
                mc.options.keyDown.setDown(false);
                double z = center.z - mc.player.getZ();
                if (!crossed || z > 4 || z < 3) ERROR.set(new AssertionError("Client entry or reversal " + z));
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    if (ConfinementData.inside(p) == null || ConfinementData.silenced(p) == SHIELD) ERROR.set(new AssertionError("Server escaped on reversal"));
                });
            }
            if (world == 90) mc.options.keyUp.setDown(true);
            if (world == 104) pitch = 55;
            if (world == 110) mc.options.keyUp.setDown(false);
            if (world == 150) pitch = AIM;
            if (world == 115) press(true);
            if (!SHIELD && world >= 115 && world <= 132 && ClientChant.duration(mc.player) != 0)
                ERROR.set(new AssertionError("Client began a forbidden chant"));
            if (world == 132) {
                press(false);
                if (denied == SHIELD) ERROR.set(new AssertionError("Wrong silence feedback"));
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    var progress = PlayerSpells.current(p);
                    if (!Spell.WATER.equals(progress.selected()) || ConfinementData.inside(p) == null
                            || ConfinementData.silenced(p) == SHIELD || PlayerChants.active(p)
                            || p.getData(PlayerMana.MANA) != (SHIELD ? 96 : 100))
                        ERROR.set(new AssertionError("Wrong spell, chant or payment during denial"));
                    p.setData(PlayerSpells.KNOWN, progress.select(SPELL, SpellData.catalog()));
                    PlayerSpells.sync(p);
                });
            }
            if (world == 152) mc.options.keyUp.setDown(true);
            if (world == 195) {
                mc.options.keyUp.setDown(false);
                double z = mc.player.getZ() - center.z;
                if (z < 2.5 || z > 4) ERROR.set(new AssertionError("Client escaped from inside " + z));
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    double distance = p.getZ() - center.z;
                    if (distance < 2.5 || distance > 4 || ConfinementData.inside(p) == null || ConfinementData.silenced(p) == SHIELD)
                        ERROR.set(new AssertionError("Server escaped from inside " + distance));
                });
            }
            if (world == 210) press(true);
            if (world == 235) press(false);
            if (world == 251) mc.options.keyUp.setDown(true);
            if (world == 275) {
                mc.options.keyUp.setDown(false);
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    verified = ConfinementData.get(p.serverLevel()).all().isEmpty()
                            && p.getData(PlayerMana.MANA) == (SHIELD ? 84 : 0) && p.getZ() > center.z + 5;
                });
            }
            if (world >= 283) finish(mc, verified && CAPTURES.containsAll(Set.of("reload", "inside", SHIELD ? "allowed" : "denied", "free"))
                    ? "PASS disk reload, walked in, blocked reversal and exit, water " + (SHIELD ? "cast" : "denied") + ", opened inside and walked out" : "FAIL open or walk");
        }
    }

    private static void press(boolean down) {
        var key = InputConstants.getKey("key.keyboard.r");
        KeyMapping.set(key, down);
        if (down) KeyMapping.click(key);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || done || world < 4 || mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.progress(mc.player, partial);
        String label = null;
        if (UNDERWATER) {
            if (world >= 72 && world < 82) label = "before";
            if (progress > .29 && progress < .32) label = "drawing";
            if (progress > .65 && progress < .72) label = "tracing";
            if (progress > .92 && progress < .98) label = "closing";
            if (world >= 345 && world < 358) label = "sealed";
            if (world >= 390 && world < 404) label = "covered";
            if (label != null && (mc.gameRenderer.getMainCamera().getPosition().y <= center.y + 6
                    || !mc.level.getFluidState(BlockPos.containing(center).above(5)).is(FluidTags.WATER)))
                ERROR.set(new AssertionError("Expected a dry camera and submerged seal"));
        } else if (REOPEN) {
            if (world >= 20 && world < 30) label = "reload";
            if (world >= 110 && world < 115) label = "inside";
            if ((SHIELD || denied) && world >= 122 && world < 132) label = SHIELD ? "allowed" : "denied";
            if (world >= 242 && world < 251) label = "free";
        } else {
            if (world >= 14 && world < 22) label = "before";
            if (world >= 74 && world < 92 && progress < 0) label = "cancel";
            if (world >= 151 && world < 164 && progress > .15) label = "first";
            if (world >= (SHIELD ? 192 : 215) && world < (SHIELD ? 224 : 240) && progress > .4) label = "third";
            if (progress > .86 && progress < .99) label = "closing";
            if (SHIELD && world >= 258 && world < 262) label = "cooldown";
            if (world >= 368 && world < 383) label = "sealed";
            if (world >= 411 && world < 440) label = "high";
            if (world >= 470 && world < 490) label = "overhead";
        }
        boolean still = label != null && CAPTURES.add(label);
        boolean record = !REOPEN && RECORD && world > recorded && world >= 94 && world < 496;
        if (record || still) {
            var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            int at = world;
            String name = label;
            if (record) recorded = at;
            WRITER.execute(() -> {
                try (frame) {
                    if (still) frame.writeToFile(REPORT.resolveSibling(name + ".png"));
                    if (record) frame.writeToFile(REPORT.resolveSibling("tick-" + at + ".png"));
                } catch (Throwable e) { ERROR.set(e); }
            });
        }
        SAMPLES.add(world + " " + progress + " " + mc.player.position().subtract(center) + " " + mc.options.getCameraType());
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null) status = "FAIL " + ERROR.get();
        Files.write(REPORT.resolveSibling(REOPEN ? "reopened.tsv" : "samples.tsv"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + SAMPLES.size() + " views=" + CAPTURES);
        mc.stop();
    }
}
