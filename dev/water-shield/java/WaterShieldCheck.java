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
import net.minecraft.server.level.ServerEntity;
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
import net.neoforged.neoforge.common.util.FakePlayer;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

/** Script the real key binding and fire interception in a fresh, disposable flat world. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class WaterShieldCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.waterShield.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static boolean started, done;
    private static volatile boolean ready;
    private static int ticks, world, frames;
    private static volatile boolean clear;
    private static BlockPos base;
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newFixedThreadPool(2);
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();

    private static boolean selected, cooling;
    private static ServerEntity pairing;
    private static WaterShieldEntity original;
    private static long born;

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View view) {
            selected = view.data().selected().orElse("").equals(Spell.WATER_SHIELD)
                    && view.data().bar().equals(List.of(Spell.WATER_SHIELD));
        }
        if (event.payload instanceof SpellUiPackets.Cooldown cd)
            cooling = cd.spell().toString().equals(Spell.WATER_SHIELD) && cd.duration() == 10;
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
            var settings = new LevelSettings("WaterShield", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("WaterShield", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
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
                PlayerMana.setCap(player, 12);
                PlayerMana.fill(player);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s water_water_shield");
                for (int z : new int[]{-9, 15}) {
                    for (int x = -11; x <= 11; x++) for (int y = 0; y <= 5; y++) {
                        var block = y == 0 ? Blocks.STONE_BRICKS : y == 5 || x % 4 == 0
                                ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_PLANKS;
                        level.setBlockAndUpdate(base.offset(x, y, z), block.defaultBlockState());
                    }
                    for (int x : new int[]{-6, -2, 2, 6}) {
                        BlockPos pos = base.offset(x, 0, z - Integer.signum(z));
                        level.setBlockAndUpdate(pos, Blocks.STONE_BRICKS.defaultBlockState());
                        level.setBlockAndUpdate(pos.above(), Blocks.LANTERN.defaultBlockState());
                    }
                }
                ready = true;
            });
        }
        if (!ready || !selected || world == 0 && ClientMana.current().orElse(0) != 12) return;
        mc.setWindowActive(true);
        int t = ++world;
        var id = mc.player.getUUID();
        mc.player.setXRot(0);
        boolean side = t >= 383 && t < 407;
        mc.player.setYRot(side ? 90 : t >= 232 && t < 458 ? 180 : 0);
        if (t == 24 || t == 82 || t == 486) key(true);
        if (t == 62 || t == 207 || t == 510) key(false);
        if (t == 28) mc.options.keyRight.setDown(true);
        if (t == 37) mc.options.keyRight.setDown(false);
        if (t == 68 || t == 232 || t == 383 || t == 407 || t == 458) server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            boolean outside = t == 232 || t == 407;
            player.connection.teleport(base.getX() + (side ? 9.5 : .5), base.getY(),
                    base.getZ() + (outside ? 10.5 : .5), side ? 90 : outside ? 180 : 0, 0);
            if (t == 458) {
                player.setData(PlayerSpells.KNOWN, PlayerSpells.current(player).withMastery(Spell.School.WATER,
                        new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
                PlayerSpells.sync(player);
            }
        });
        if (t == 110) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 144) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (t == 270) server.execute(() -> {
            var attacker = new FakePlayer(server.overworld(), new GameProfile(UUID.randomUUID(), "Incoming"));
            attacker.setPos(Vec3.atBottomCenterOf(base.south(8)));
            attacker.setYRot(180);
            attacker.setXRot(0);
            ExFlameEntity.launch(attacker);
        });
        if (t == 309 || t == 328) server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            var level = player.serverLevel();
            if (t == 309 && original != null) {
                var shield = level.getEntity(original.getId());
                if (shield == null) return;
                pairing = new ServerEntity(level, shield, 1, true, packet -> {});
                pairing.removePairing(player);
            } else if (pairing != null) pairing.addPairing(player);
        });
        if (t == 351 || t == 380) server.execute(() -> {
            for (var pos : BlockPos.betweenClosed(base.offset(-4, 0, 5), base.offset(4, 5, 5)))
                server.overworld().setBlockAndUpdate(pos, (t == 351 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        });
        if (t == 446) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            var level = p.serverLevel();
            clear = p.getData(PlayerMana.MANA) == 8 && p.getHealth() == 20 && !p.isOnFire()
                    && level.getBlockState(base.south(2)).isAir()
                    && level.getEntitiesOfClass(WaterShieldEntity.class, p.getBoundingBox().inflate(28)).isEmpty();
        });
        if (t == 530) {
            boolean pass = clear && selected && cooling && ClientMana.current().orElse(0) == 4
                    && CAPTURES.containsAll(Set.of("before","gather","cancel","hand","third","rise","inside",
                    "front","flow","side","impact","steam","left","rejoin","covered","fade","gone","silent","ready"));
            finish(mc, (pass ? "PASS" : "FAIL") + " selection=" + selected + " cooldown=" + cooling
                    + " 12->8->4, rejoin, cover, interception, expiry");
        }
    }

    private static void key(boolean down) {
        var r = InputConstants.getKey("key.keyboard.r");
        KeyMapping.set(r, down);
        if (down) KeyMapping.click(r);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done || world < 5) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.waterShieldProgress(mc.player, partial);
        var walls = mc.level.getEntitiesOfClass(WaterShieldEntity.class, mc.player.getBoundingBox().inflate(28));
        var wall = walls.isEmpty() ? null : walls.getFirst();
        int mana = ClientMana.current().orElse(-1);
        int t = world;
        double age = wall == null ? -1 : mc.level.getGameTime() - wall.born() + partial;
        double hit = wall == null || wall.lastHit() < 0 ? -1 : mc.level.getGameTime() - wall.lastHit() + partial;
        String picture = null;
        if (t > 12 && t < 22 && mana == 12) picture = "before";
        if (t > 47 && t < 62 && progress > .19) picture = "gather";
        if (t > 74 && t < 82 && progress < 0 && wall == null && mana == 12) picture = "cancel";
        if (t > 132 && t < 144 && progress > .35) picture = "third";
        if (t > 164 && t < 183 && progress > .75) picture = "hand";
        if (wall != null && t < 232 && mana == 8) {
            original = wall;
            born = wall.born();
            if (age >= 2 && age < 7) picture = "rise";
            if (age >= 23 && age < 42) picture = "inside";
        }
        if (wall != null && wall.born() == born) {
            if (t > 245 && t < 254) picture = "front";
            if (t > 260 && t < 270) picture = "flow";
            if (hit >= 1 && hit < 6) picture = "impact";
            if (hit >= 8 && hit < 17) picture = "steam";
            if (t > 335 && t < 350 && wall != original) picture = "rejoin";
            if (t > 362 && t < 379) picture = "covered";
            if (t >= 395 && t < 407) picture = "side";
            if (t > 407 && age >= 235.5 && age < 239.5) picture = "fade";
        }
        if (t > 316 && t < 328 && wall == null) picture = "left";
        if (t > 435 && t < 456 && wall == null && mana == 8) picture = "gone";
        if (t > 486 && wall != null && mana == 4 && cooling) {
            if (age >= 2 && age < 8) picture = "silent";
            if (age > 18) picture = "ready";
        }
        if (picture != null && CAPTURES.add(picture)) {
            var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            String label = picture;
            WRITER.execute(() -> {
                try (frame) {
                    frame.writeToFile(REPORT.resolveSibling(label + ".png"));
                } catch (Throwable error) {
                    ERROR.compareAndSet(null, error);
                }
            });
        }
        SAMPLES.add((frames++) + " t=" + world + " progress=" + progress + " " + mc.options.getCameraType()
                + " mana=" + mana + " age=" + age + " impact=" + hit + " " + picture);
    }

    private static void finish(Minecraft mc, String status) throws Exception {
        done = true;
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS) || ERROR.get() != null)
            status = "FAIL image writer " + ERROR.get();
        Files.write(REPORT.resolveSibling("samples.txt"), SAMPLES);
        Files.writeString(REPORT, status + " frames=" + frames + (" clean=" + clear) + " views=" + CAPTURES);
        mc.stop();
    }
}
