package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A disposable single-player range. Server samples and rendered frames share the same spell and shot IDs. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class WaterArrowCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.waterArrow.report"));
    private static final Set<String> CAPTURES = new HashSet<>();
    private static final Map<String, Double> BEST = new HashMap<>();
    private static final List<String> FRAMES = new ArrayList<>(), CONTACTS = new ArrayList<>();
    private static final List<Float> DAMAGE = new ArrayList<>();
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<>();
    private static boolean started, done, charging;
    private static int ticks, age;
    private static volatile int time;
    private static volatile String scene = "hand";
    private static volatile boolean ready, complete;
    private static BlockPos base;
    private static Vec3 origin;
    private static ServerPlayer observer, caster;
    private static Mob near, far;
    private static WaterImpact impact;
    private static final double SAMPLE = 5.5;

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (++ticks > 3000 || ERROR.get() != null || complete) {
            finish(mc);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("WaterArrow", GameType.CREATIVE, false, Difficulty.NORMAL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("WaterArrow", settings, new WorldOptions(235711L, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.screen != null || mc.getOverlay() != null) return;
        var server = mc.getSingleplayerServer();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            var id = mc.player.getUUID();
            server.execute(() -> setup(server.getPlayerList().getPlayer(id)));
        }
        if (!ready) return;
        mc.setWindowActive(true);
        if (time == 0) {
            mc.player.setXRot(0);
            mc.player.setYRot(0);
            if (++age == 35) {
                charging = true;
                key(true);
            }
        } else if (charging) {
            key(false);
            charging = false;
        }
        if (time >= 24 && time < 114) {
            mc.options.hideGui = true;
            mc.options.fov().set(35);
        } else if (time >= 114) {
            mc.options.fov().set(64);
            mc.options.hideGui = time < 175;
        }
        if (time >= 177) mc.options.keyUse.setDown(true);
    }

    private static void key(boolean down) {
        var r = InputConstants.getKey("key.keyboard.r");
        KeyMapping.set(r, down);
        if (down) KeyMapping.click(r);
    }

    private static void setup(ServerPlayer player) {
        observer = player;
        var level = player.serverLevel();
        origin = Vec3.atBottomCenterOf(base);
        level.setDayTime(11000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        move(0, 0, 0, 0);
        PlayerMana.setCap(player, 10);
        PlayerMana.fill(player);
        for (var id : List.of(Spell.WATER_ARROW, Spell.WATER)) {
            SpellCommands.grant(player, SpellData.catalog().find(id));
            PlayerSpells.editBar(player, ResourceLocation.parse(id), true);
        }
        for (int x = -6; x <= 6; x++) for (int y = 0; y <= 4; y++) {
            var wall = Math.abs(x) == 4 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS;
            var block = x == 0 && y == 1 ? Blocks.TARGET : y == 4 ? Blocks.DARK_OAK_SLAB : wall;
            level.setBlockAndUpdate(base.offset(x, y, 11), block.defaultBlockState());
            level.setBlockAndUpdate(base.offset(x, y, -4), wall.defaultBlockState());
        }
        for (int z = -3; z <= 10; z++) for (int y = 0; y < 5; y++)
            level.setBlockAndUpdate(base.offset(-6, y, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int x : new int[]{-4, 4}) {
            level.setBlockAndUpdate(base.offset(x, 0, 10), Blocks.STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(base.offset(x, 1, 10), Blocks.LANTERN.defaultBlockState());
        }
        caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Archer")) {
            @Override public boolean canHarmPlayer(Player target) { return true; }
        };
        caster.setPos(origin);
        caster.setXRot(0);
        caster.setYRot(0);
        caster.yBodyRot = 0;
        ready = true;
    }

    private static void move(double x, double z, float yaw, float pitch) {
        observer.connection.teleport(origin.x + x, origin.y, origin.z + z, yaw, pitch);
    }

    @SubscribeEvent public static void splash(WaterImpact.Hit e) {
        if (!ready) return;
        impact = e.impact;
        CONTACTS.add(scene + " " + impact.id() + " first=" + impact.point().subtract(origin)
                + " face=" + impact.face() + " events=" + DAMAGE);
    }

    @SubscribeEvent public static void damage(LivingDamageEvent.Post e) {
        if (ready && e.getSource().getDirectEntity() instanceof WaterArrowEntity) DAMAGE.add(e.getNewDamage());
    }

    private static Mob mob(ServerLevel level, double z) {
        var target = EntityType.PILLAGER.create(level);
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPos(origin.add(0, 0, z));
        require(level.addFreshEntity(target), "Missing pillager");
        return target;
    }

    private static void shoot(String label, String spell) {
        scene = label;
        impact = null;
        DAMAGE.clear();
        require(SpellEffects.cast(SpellData.catalog().find(spell), caster), "Cast failed");
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(scene + " " + message);
    }

    private static void checkHit(double z, List<Float> expected) {
        require(impact != null && Math.abs(impact.point().z - z) < 1e-6 && DAMAGE.equals(expected),
                "Expected contact Z=" + z + ", events=" + expected + ", got " + impact + " " + DAMAGE);
    }

    @SubscribeEvent public static void server(ServerTickEvent.Post e) {
        if (!ready || complete || ERROR.get() != null || (time == 0 && impact == null)) return;
        var level = observer.serverLevel();
        try {
            switch (++time) {
                case 1 -> {
                    checkHit(base.getZ() + 11, List.of());
                    require(observer.getData(PlayerMana.MANA) == 6, "Expected 10 -> 6");
                }
                case 24 -> {
                    observer.setGameMode(GameType.SPECTATOR);
                    move(2.35, SAMPLE, 90, 4);
                    e.getServer().tickRateManager().setTickRate(6);
                }
                case 33 -> shoot("arrow-side", Spell.WATER_ARROW);
                case 52 -> shoot("ball-side", Spell.WATER);
                case 70 -> move(-.07, SAMPLE + 2.42, 180, 4);
                case 77 -> shoot("arrow-front", Spell.WATER_ARROW);
                case 94 -> shoot("ball-front", Spell.WATER);
                case 114 -> {
                    e.getServer().tickRateManager().setTickRate(20);
                    move(4.3, 4.6, 90, 7);
                    near = mob(level, 4);
                    far = mob(level, 5);
                }
                case 126 -> shoot("pair", Spell.WATER_ARROW);
                case 139 -> {
                    checkHit(origin.z + 4 - near.getBbWidth() / 2, List.of(6f));
                    CONTACTS.add("pair HP " + near.getHealth() + "/" + far.getHealth());
                    require(near.getHealth() == near.getMaxHealth() - 6 && far.getHealth() == far.getMaxHealth(), "HP");
                    level.setBlockAndUpdate(base.offset(0, 1, 3), Blocks.GLASS_PANE.defaultBlockState());
                }
                case 150 -> shoot("pane", Spell.WATER_ARROW);
                case 165 -> {
                    checkHit(base.getZ() + 3 + 7.0 / 16, List.of());
                    require(near.getHealth() == near.getMaxHealth() - 6 && far.getHealth() == far.getMaxHealth()
                            && level.getBlockState(base.offset(0, 1, 3)).is(Blocks.GLASS_PANE), "Pane penetrated");
                    near.discard();
                    far.discard();
                    level.removeBlock(base.offset(0, 1, 3), false);
                }
                case 175 -> {
                    observer.setGameMode(GameType.SURVIVAL);
                    observer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
                    move(0, 5, 180, 0);
                }
                case 199 -> {
                    require(observer.isBlocking(), "Vanilla shield not raised");
                    shoot("shield", Spell.WATER_ARROW);
                }
                case 212 -> {
                    checkHit(observer.getBoundingBox().minZ, List.of(0f));
                    CONTACTS.add("shield HP " + observer.getHealth() + " wear " + observer.getMainHandItem().getDamageValue());
                    require(observer.getHealth() == 20 && observer.getMainHandItem().getDamageValue() == 7, "Block");
                    move(0, 5, 0, 0);
                }
                case 229 -> {
                    require(observer.isBlocking(), "Shield not held on reverse");
                    shoot("back", Spell.WATER_ARROW);
                }
                case 236 -> {
                    checkHit(origin.z + 5 - observer.getBbWidth() / 2, List.of(6f));
                    CONTACTS.add("back HP " + observer.getHealth() + " wear " + observer.getMainHandItem().getDamageValue());
                    require(observer.getHealth() == 14 && observer.getMainHandItem().getDamageValue() == 7, "Back hit");
                    complete = true;
                }
            }
        } catch (Throwable error) { ERROR.compareAndSet(null, error); }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        if (!ready || done) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.waterArrowProgress(mc.player, partial);
        int t = time;
        if (progress > .2 && progress < .40) save(mc, "gather");
        if (progress > .72 && progress < .81 && ClientMana.current().orElse(-1) == 10) save(mc, "formed");
        if (t >= 3 && t <= 9 && ClientMana.current().orElse(-1) == 6) save(mc, "splash");
        if (t >= 131 && t <= 136) save(mc, "two-mobs");
        if (t >= 155 && t <= 161) save(mc, "glass");
        if (t >= 202 && t <= 209) save(mc, "block");
        if (t >= 233 && t <= 235) save(mc, "reverse");
        if (t < 24 || t >= 114) return;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof Projectile shot) || !(shot instanceof WaterArrowEntity || shot instanceof WaterBallEntity)) continue;
            var label = scene;
            if (label.startsWith("arrow") != (shot instanceof WaterArrowEntity)) continue;
            Vec3 displayed = FirstPersonCastEffects.displayed(shot, partial).subtract(origin);
            double delta = Math.abs(displayed.z - SAMPLE);
            if (delta > .70) continue;
            var eye = mc.gameRenderer.getMainCamera().getPosition().subtract(origin);
            FRAMES.add(label + " " + shot.getUUID() + " " + shot.tickCount + " " + partial + " "
                    + displayed.z + " " + eye.x + " " + eye.y + " " + eye.z);
            if (delta < BEST.getOrDefault(label, .46)) {
                BEST.put(label, delta);
                CAPTURES.remove(label);
                save(mc, label);
            }
        }
    }

    private static void save(Minecraft mc, String name) {
        if (!CAPTURES.add(name)) return;
        var frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        WRITER.execute(() -> {
            try (frame) { frame.writeToFile(REPORT.resolveSibling(name + ".png")); }
            catch (Throwable error) { ERROR.compareAndSet(null, error); }
        });
    }

    private static void finish(Minecraft mc) throws Exception {
        done = true;
        key(false);
        mc.options.keyUse.setDown(false);
        WRITER.shutdown();
        if (!WRITER.awaitTermination(30, TimeUnit.SECONDS)) throw new AssertionError("Screenshot timeout");
        Files.write(REPORT.resolveSibling("contacts.txt"), CONTACTS);
        Files.write(REPORT.resolveSibling("frames.txt"), FRAMES);
        boolean pass = complete && ERROR.get() == null && CAPTURES.containsAll(Set.of("gather", "formed", "splash",
                "arrow-side", "arrow-front", "ball-side", "ball-front", "two-mobs", "glass", "block", "reverse"));
        Files.writeString(REPORT, (pass ? "PASS " : "FAIL ") + "Water Arrow t=" + time + " " + CAPTURES
                + " distance errors=" + BEST + " error=" + ERROR.get());
        mc.stop();
    }
}
