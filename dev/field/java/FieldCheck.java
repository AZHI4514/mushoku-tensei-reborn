package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.ClientMana;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntityType;
import com.azhi.mushoku.registry.ModBlocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Fresh flat world. Exercise real R, the owner HUD and a second cast trapping the local player. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class FieldCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.field.report"));
    private static final Set<String> VIEWS = new HashSet<>();
    private static final List<String> LOG = new ArrayList<>();
    private static boolean started, done, selected, cooldown;
    private static volatile boolean ready, serverPinned, rescued, saved;
    private static final boolean REOPEN = Boolean.getBoolean("mushoku.field.reopen");
    private static final boolean FROST = Boolean.getBoolean("mushoku.field.frost");
    private static ServerPlayer victim;
    private static long firstPost = -1;
    private static volatile int frostAge = -1;
    private static int blooms;
    private static Vec3 anchor;
    private static volatile String failure;
    private static volatile boolean restored, thawed;
    private static BlockPos center;

    @SubscribeEvent public static void bloom(FieldBloom.Received event) { blooms++; }
    private static int ticks, t;
    private static BlockPos base;

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.ICICLE_FIELD)
                    && v.data().bar().equals(List.of(Spell.ICICLE_FIELD));
        if (event.payload instanceof SpellUiPackets.Cooldown cd)
            cooldown = cd.spell().toString().equals(Spell.ICICLE_FIELD) && cd.duration() == 10;
    }

    // Observe an actual survival player on the server clock, independent of render FPS.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void frost(LevelTickEvent.Post event) {
        if (!FROST || victim == null || event.getLevel() != victim.level() || failure != null) return;
        var level = victim.serverLevel();
        if (!level.tickRateManager().runsNormally()) return;
        if (firstPost < 0) firstPost = level.getGameTime();
        int age = (int) (level.getGameTime() - firstPost);
        int expected = age < 20 ? 19 : age < 40 ? 18 : age < 292 ? 17 : age < 312 ? 16 : 15;
        boolean pinned = age <= 52 || age > 62 && age <= 328;
        // Vanilla forgets the last damage source after 40 ticks, including while warm.
        boolean hit = age == 0 || age == 20 || age == 40 || age == 292 || age == 312;
        if (victim.getHealth() != expected || FieldFreeze.trapped(victim) != pinned
                || hit && (victim.getLastDamageSource() == null || !victim.getLastDamageSource().is(DamageTypes.FREEZE))) {
            failure = "age=" + age + " health=" + victim.getHealth() + " expected=" + expected
                    + " source=" + victim.getLastDamageSource()
                    + " trapped=" + FieldFreeze.trapped(victim) + " expected=" + pinned;
            return;
        }
        if (age == 52 && (!HeatHandCast.activate(victim) || FieldFreeze.trapped(victim)))
            failure = "Heat Hand did not free the player";
        if (age == 62) encase(victim, 3); // Re-enter ten ticks into the 240-tick warmth.
        if (age == 328) {
            for (int y = 0; y <= 1; y++) level.destroyBlock(base.above(y), false);
            if (FieldFreeze.trapped(victim)) failure = "still trapped after mining";
        }
        frostAge = age;
    }

    private static void encase(ServerPlayer player, int distance) {
        var caster = new FakePlayer(player.serverLevel(), new GameProfile(UUID.randomUUID(), "FrostCaster"));
        caster.setPos(Vec3.atBottomCenterOf(base.north(distance)));
        caster.setYRot(0);
        caster.setXRot(0);
        if (!IcicleFieldCast.activate(caster) || !FieldFreeze.trapped(player)) failure = "failed to encase";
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
            if (REOPEN) {
                center = BlockPos.of(Long.parseLong(Files.readString(REPORT.resolveSibling("center.txt"))));
                mc.createWorldOpenFlows().openWorld("Field", () -> mc.setScreen(title));
            } else {
                var settings = new LevelSettings("Field", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("Field", settings, new WorldOptions(235711L, false, false),
                        a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                                .value().createWorldDimensions(), title);
            }
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null || mc.screen != null) return;
        var server = mc.getSingleplayerServer();
        if (failure != null) {
            finish(mc, "FAIL " + failure);
            return;
        }
        var id = mc.player.getUUID();
        if (FROST) {
            mc.setWindowActive(true);
            if (!mc.player.onGround() && base == null) return;
            if (base == null) {
                base = mc.player.blockPosition();
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                    ready = true;
                });
            }
            if (!ready) return;
            t++;
            if (t == 65) server.execute(() -> {
                victim = server.getPlayerList().getPlayer(id);
                victim.serverLevel().getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
                encase(victim, 10);
            });
            if (frostAge >= 370) finish(mc, VIEWS.containsAll(List.of("before", "inside", "warm", "expired", "mined"))
                    ? "PASS freeze health 20/19/18/17, warmth 52..291, hits 292/312, mined 328, stable HP 15"
                    : "FAIL missing frost or health samples");
            return;
        }
        if (REOPEN) {
            if (++t == 15) server.execute(() -> {
                var level = server.overworld();
                restored = FieldIceData.get(level).owns(center) && level.getBlockState(center).is(ModBlocks.FIELD_ICE.get());
                if (!restored) failure = "lost lease or ice at " + center;
            });
            if (t > 25 && restored && !ice(mc, center) && !thawed) server.execute(() -> {
                var level = server.overworld();
                thawed = !FieldIceData.get(level).owns(center) && level.getBlockState(center).isAir();
            });
            if (thawed && VIEWS.contains("thawed")) finish(mc, "PASS restored + thawed at " + t);
            return;
        }
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            center = base.south(13);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                var level = p.serverLevel();
                level.setDayTime(2400);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 0, 0);
                for (int dx : new int[]{0, -3, 3}) {
                    var target = EntityType.VILLAGER.create(level);
                    target.setPos(Vec3.atBottomCenterOf(center.east(dx)));
                    target.setNoAi(true);
                    target.setPersistenceRequired();
                    level.addFreshEntity(target);
                }
                PlayerMana.setCap(p, 100);
                PlayerMana.fill(p);
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),
                        "mushoku spell learn @s water_icicle_field");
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
        if (t == 46 || t == 239) KeyMapping.set(key, false);
        if (t == 112) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (t == 172) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (t == 266) {
            mc.options.hideGui = true;
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                var view = base.offset(8, 8, 0);
                p.serverLevel().setBlockAndUpdate(view.below(), Blocks.STONE.defaultBlockState());
                p.connection.teleport(view.getX() + .5, view.getY(), view.getZ() + .5, 32, 25);
            });
        }
        if (t == 303) {
            mc.options.hideGui = false;
            server.execute(() -> server.getPlayerList().getPlayer(id).connection.teleport(
                    base.getX() + .5, base.getY(), base.getZ() - 14.5, 0, 0));
        }
        if (t == 318) server.execute(() -> {
            var other = new FakePlayer(server.overworld(), new GameProfile(UUID.randomUUID(), "FieldProbe"));
            other.setPos(Vec3.atBottomCenterOf(base.north(24)));
            other.setYRot(0);
            other.setXRot(0);
            if (!IcicleFieldCast.activate(other)) failure = "could not freeze player";
        });
        if (t == 344) {
            if (!FieldFreeze.trapped(mc.player)) failure = "no local restraint";
            anchor = mc.player.position();
            mc.options.keyUp.setDown(true);
            mc.options.keyJump.setDown(true);
        }
        if (t > 344 && t <= 376 && anchor.distanceTo(mc.player.position()) > .01)
            failure = "client moved while frozen " + anchor + " -> " + mc.player.position();
        if (t == 376) {
            mc.options.keyJump.setDown(false);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                serverPinned = FieldFreeze.trapped(p) && p.position().distanceTo(anchor) < .01;
                rescued = HeatHandCast.melt(p).isPresent() && !FieldFreeze.trapped(p) && !p.isInWater();
            });
        }
        if (t == 401) {
            mc.options.keyUp.setDown(false);
            if (FieldFreeze.trapped(mc.player) || anchor.distanceTo(mc.player.position()) < .5)
                failure = "rescue did not restore motion";
            server.execute(() -> saved = FieldIceData.get(server.overworld()).owns(center));
        }
        if (t == 417) {
            boolean pass = selected && cooldown && ClientMana.current().orElse(0) == 88
                    && serverPinned && rescued && saved && blooms > 6
                    && VIEWS.containsAll(List.of("cancel", "hand", "third", "spread", "full", "above", "frozen", "free"));
            Files.writeString(REPORT.resolveSibling("center.txt"), Long.toString(center.asLong()));
            finish(mc, (pass ? "PASS" : "FAIL") + " pinned=" + serverPinned + " rescued=" + rescued
                    + " saved=" + saved + " blooms=" + blooms + " cooldown=" + cooldown + " mana=" + ClientMana.current());
        }
    }

    private static boolean ice(Minecraft mc, BlockPos pos) {
        return mc.level.getBlockState(pos).is(ModBlocks.FIELD_ICE.get());
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (t < 5 || done || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.fieldProgress(mc.player, partial);
        String view = null;
        if (FROST) {
            boolean pinned = FieldFreeze.trapped(mc.player);
            float hp = mc.player.getHealth();
            if (!pinned && t > 50 && t < 65 && hp == 20) view = "before";
            if (pinned && frostAge >= 32 && frostAge < 40 && hp == 18) view = "inside";
            if (pinned && frostAge >= 100 && frostAge < 292 && hp == 17) view = "warm";
            if (pinned && frostAge >= 323 && frostAge < 328 && hp == 15) view = "expired";
            if (!pinned && frostAge >= 350 && hp == 15) view = "mined";
        } else if (REOPEN) {
            if (restored && ice(mc, center)) view = "restored";
            if (thawed) view = "thawed";
        } else {
            if (t > 55 && t < 70 && progress < 0 && !ice(mc, center) && ClientMana.current().orElse(0) == 100)
                view = "cancel";
            if (progress > .45 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) view = "third";
            if (progress > .88 && mc.options.getCameraType() == CameraType.FIRST_PERSON) view = "hand";
            if (t < 266 && ice(mc, center)) {
                if (!ice(mc, center.east(6))) view = ice(mc, center.east(2)) ? "spread" : "start";
                else view = t >= 261 ? "full" : "crest";
            }
            if (t > 283 && t < 300 && ice(mc, center.east(6))) view = "above";
            if (t > 350 && t < 370 && FieldFreeze.trapped(mc.player)) view = "frozen";
            if (t > 395 && rescued && !FieldFreeze.trapped(mc.player)) view = "free";
        }
        if (view == null || !VIEWS.add(view)) return;
        LOG.add("capture " + t + " " + view + " " + progress + " " + ClientMana.current()
                + (FROST ? " serverAge=" + frostAge + " hp=" + mc.player.getHealth() : ""));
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
