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
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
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

/** One real R cast, then an incoming freeze, a mixed field and a two-seal encounter. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class AbsoluteZeroCheck {
    private static final Path REPORT = Path.of(System.getProperty("mushoku.zero.report"));
    private static final List<String> SERVER = new ArrayList<>(), FRAMES = new ArrayList<>();
    private static final Set<String> VIEWS = new HashSet<>();
    private static boolean started, done, selected, cooldown;
    private static int ticks, t, bursts;
    private static long flash = -1;
    private static volatile String failure;
    private static volatile boolean ready;
    private static volatile int age = -1;
    private static ServerPlayer owner;
    private static BlockPos base;
    private static long born = -1;
    private static Villager near, far, hidden, late, rescued, retained;
    private static Vec3 a, b, anchor;
    private static int nearId, farId, hiddenId, lateId;

    @SubscribeEvent public static void packet(SpellUiPackets.Received event) {
        if (event.payload instanceof SpellUiPackets.View v)
            selected = v.data().selected().orElse("").equals(Spell.ABSOLUTE_ZERO)
                    && v.data().bar().equals(List.of(Spell.ABSOLUTE_ZERO));
        if (event.payload instanceof SpellUiPackets.Cooldown cd && cd.spell().toString().equals(Spell.ABSOLUTE_ZERO))
            cooldown = cd.duration() == 160;
    }

    @SubscribeEvent public static void burst(AbsoluteZeroBurst.Received event) {
        var shot = event.burst;
        if (++bursts == 1) {
            flash = shot.born();
            if (!shot.targets().containsAll(List.of(nearId, farId, hiddenId)) || shot.targets().contains(lateId)
                    || shot.targets().contains(Minecraft.getInstance().player.getId()))
                failure = "incorrect hit packet " + shot.targets();
        }
    }

    private static Villager mob(Vec3 pos) {
        var level = owner.serverLevel();
        var mob = EntityType.VILLAGER.create(level);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.setPos(pos);
        if (!level.addFreshEntity(mob)) failure = "failed to add test villager";
        return mob;
    }

    private static ServerPlayer other(BlockPos pos) {
        var p = new FakePlayer(owner.serverLevel(), new GameProfile(UUID.randomUUID(), "ZeroCaster"));
        p.setPos(Vec3.atBottomCenterOf(pos));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static void setup(ServerPlayer p) {
        owner = p;
        var level = p.serverLevel();
        level.setDayTime(2400);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        var origin = Vec3.atBottomCenterOf(base);
        p.connection.teleport(origin.x, origin.y, origin.z, 0, 0);
        near = mob(a = origin.add(1.4, 0, 4));
        far = mob(b = origin.add(-3.5, 0, 14));
        hidden = mob(origin.add(8, 0, 10));
        late = mob(origin.add(-2, 0, 18));
        nearId = near.getId();
        farId = far.getId();
        hiddenId = hidden.getId();
        lateId = late.getId();
        for (int x = 3; x <= 5; x++) for (int y = 0; y < 3; y++)
            level.setBlockAndUpdate(base.offset(x, y, 5), Blocks.OBSIDIAN.defaultBlockState());
        PlayerMana.setCap(p, 300);
        PlayerMana.fill(p);
        level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),
                "mushoku spell learn @s water_absolute_zero");
        ready = true;
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    // Player chants finish during the network player tick, after the level's Post event.
    // Observe activation on that tick so the first level sample doesn't lag it by one.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void cast(PlayerTickEvent.Post event) {
        if (!ready || event.getEntity() != owner || born >= 0 || failure != null) return;
        if (!FieldFreeze.trapped(near) && !FieldFreeze.trapped(far)) return;
        if (!FieldFreeze.trapped(near) || !FieldFreeze.trapped(far) || !FieldFreeze.trapped(hidden)
                || FieldFreeze.trapped(owner) || owner.getData(PlayerMana.MANA) != 150) {
            failure = "near/far time, immunity, wall or debit";
            return;
        }
        born = owner.level().getGameTime();
        SERVER.add("tick " + born + " frozen together near=" + nearId + " far=" + farId + " behindWall=" + hiddenId);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void server(LevelTickEvent.Post event) {
        if (!ready || failure != null || age >= 510 || event.getLevel() != owner.level()) return;
        try {
            var level = owner.serverLevel();
            long now = level.getGameTime();
            if (born < 0) return;
            int s = (int) (now - born);
            if (s <= 120) {
                check(!FieldFreeze.trapped(late) && FieldIceData.get(level).empty(), "late entry or physical ice");
                if (s == 24) late.setPos(owner.position().add(-2, 0, 6));
                check(near.getHealth() == 20 && far.getHealth() == 20 && hidden.getHealth() == 20, "damage");
                if (s < 120) check(FieldFreeze.trapped(near) && FieldFreeze.trapped(far)
                        && near.position().equals(a) && far.position().equals(b), "lost pin at " + s);
                if (s == 119) {
                    SERVER.add("tick " + now + " still pinned, applied movement to both");
                    for (var mob : List.of(near, far)) {
                        mob.setNoAi(false);
                        mob.setDeltaMovement(.25, .1, 0);
                    }
                }
                if (s == 120) {
                    check(!FieldFreeze.trapped(near) && !FieldFreeze.trapped(far)
                            && near.getX() > a.x && far.getX() > b.x, "failed to move on tick 120 " + near.position() + far.position());
                    SERVER.add("tick " + now + " released and moving dx=" + (near.getX() - a.x) + "/" + (far.getX() - b.x)
                            + " late entry free from +24, no ice, HP 20");
                }
            }
            if (s == 150 || s == 210) {
                if (s == 150) anchor = owner.position();
                check(AbsoluteZeroCast.activate(other(base.north(8))), "incoming cast");
                SERVER.add("tick " + now + " incoming, expiry " + (now + 120));
            }
            if (s == 160) check(HeatHandCast.activate(owner), "warmth setup");
            if (s >= 150 && s < 330)
                check(FieldFreeze.trapped(owner) && owner.position().distanceTo(anchor) < .01
                        && (s < 160 || HeatHandCast.isWarm(owner)), "warm overlap moved at " + s);
            if (s == 330) check(!FieldFreeze.trapped(owner) && HeatHandCast.isWarm(owner), "overlap deadline");
            if (s == 355) {
                check(owner.position().distanceTo(anchor) > .5 && owner.getHealth() == 20, "player did not walk after freeze");
                SERVER.add("tick " + now + " thawed at +330, walked " + owner.position().distanceTo(anchor) + " HP 20");
            }
            if (s == 370) {
                var origin = base.east(24);
                var p = other(origin.north(10));
                p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 10)));
                rescued = mob(Vec3.atBottomCenterOf(origin));
                retained = mob(Vec3.atBottomCenterOf(origin.east(3)));
                check(AbsoluteZeroCast.activate(p) && IcicleFieldCast.activate(p), "mixed cast");
            }
            if (s == 395) {
                check(rescued.getHealth() == 18 && retained.getHealth() == 19, "wrong field pulses");
                for (int y = 0; y < 3; y++) level.destroyBlock(base.east(24).above(y), false);
            }
            if (s == 489) check(FieldFreeze.trapped(rescued) && rescued.getHealth() == 18 && retained.getHealth() == 14,
                    "field damage continued after mining or wrong pulse count");
            if (s == 490) {
                check(!FieldFreeze.trapped(rescued) && FieldFreeze.trapped(retained), "independent field deadline");
                SERVER.add("tick " + now + " mixed field: mined free HP 18, unmined still pinned HP 14");
            }
            if (s == 500) barrier();
            age = s;
        } catch (Throwable error) {
            failure = "server + " + age + " " + error;
        }
    }

    private static void barrier() {
        var p = other(base.north(28));
        var level = p.serverLevel();
        var origin = p.getBoundingBox().getCenter();
        var seals = new ArrayList<ConfinementView>();
        for (int z : new int[]{-9, 15}) {
            var seal = new ConfinementView(level.dimension().location(), UUID.randomUUID(), owner.getUUID(),
                    origin.add(0, 0, z), level.getGameTime(), ConfinementView.Stage.SEALED, -1, 0);
            seals.add(seal);
            ConfinementData.publish(level, seal);
        }
        level.setBlockAndUpdate(p.blockPosition().north(4).above(), Blocks.OBSIDIAN.defaultBlockState());
        PlayerMana.setCap(p, 150);
        PlayerMana.fill(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.ABSOLUTE_ZERO));
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                new com.azhi.mushoku.magic.core.ChantMastery(365, 365, 365)));
        PlayerChants.start(p);
        var data = ConfinementData.get(level);
        for (int i = 0; i < 19; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        check(data.find(seals.getFirst().id()) != null, "premature seal break");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        check(data.find(seals.getFirst().id()) == null && data.find(seals.getLast().id()) != null
                && p.getData(PlayerMana.MANA) == 0, "King seal selection");
        ConfinementData.publish(level, seals.getLast().stage(ConfinementView.Stage.REMOVE));
        SERVER.add("tick " + level.getGameTime() + " King seals: nearest through wall removed at completion, other intact");
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done) return;
        if (failure != null || ++ticks > 4200) {
            finish(mc, "FAIL " + (failure == null ? "timeout" : failure) + " t=" + t + " age=" + age);
            return;
        }
        if (!started && mc.screen instanceof TitleScreen title && mc.getOverlay() == null) {
            started = true;
            var settings = new LevelSettings("Zero", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                    false, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Zero", settings, new WorldOptions(235711L, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), title);
            return;
        }
        if (!started || mc.level == null || mc.player == null || mc.getOverlay() != null || mc.screen != null) return;
        var server = mc.getSingleplayerServer();
        if (base == null && mc.player.onGround()) {
            base = mc.player.blockPosition();
            var id = mc.player.getUUID();
            server.execute(() -> setup(server.getPlayerList().getPlayer(id)));
        }
        if (!ready || !selected || t == 0 && ClientMana.current().orElse(0) != 300) return;
        mc.setWindowActive(true);
        t++;
        var key = InputConstants.getKey("key.keyboard.r");
        if (t == 40 || t == 110) {
            KeyMapping.set(key, true);
            KeyMapping.click(key);
        }
        if (t == 67 || flash >= 0) KeyMapping.set(key, false);
        if (t == 100 && (flash >= 0 || ClientMana.current().orElse(0) != 300)) failure = "cancel fired";
        int s = age;
        if (s >= 170 && s < 348) mc.options.keyUp.setDown(true);
        if (s >= 348) mc.options.keyUp.setDown(false);
        if (s >= 180 && s < 315 && (!FieldFreeze.trapped(mc.player)
                || mc.player.position().distanceTo(anchor) > .05)) failure = "local player not pinned at " + s;
        if (s >= 510) {
            boolean pass = flash == born && selected && cooldown && ClientMana.current().orElse(0) == 150
                    && VIEWS.containsAll(List.of("cancel", "hand", "flash", "still", "free", "frozen", "walk"));
            finish(mc, (pass ? "PASS" : "FAIL") + " mana=" + ClientMana.current() + " cooldown=" + cooldown
                    + " first=" + flash + " bursts=" + bursts);
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done || !ready || mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double progress = ClientChant.absoluteZeroProgress(mc.player, partial);
        long since = flash < 0 ? -1 : mc.level.getGameTime() - flash;
        String view = null;
        if (t >= 89 && t <= 103 && progress < 0) view = "cancel";
        if (progress > .81 && progress < .93 && ClientChant.duration(mc.player) == 900) view = "hand";
        if (since >= 1 && since <= 9 && ClientMana.current().orElse(0) == 150) view = "flash";
        if (since >= 38 && since < 80) view = "still";
        if (since >= 127 && since < 145) view = "free";
        if (age >= 235 && age < 265 && FieldFreeze.trapped(mc.player)) view = "frozen";
        if (age >= 354 && age < 366 && !FieldFreeze.trapped(mc.player)) view = "walk";
        if (view == null || !VIEWS.add(view)) return;
        if (view.equals("flash") || view.equals("still")) {
            for (int id : List.of(nearId, farId)) {
                var target = mc.level.getEntity(id);
                if (target == null || !FieldFreeze.trapped(target)) failure = "missing client lock " + id;
            }
        }
        FRAMES.add(view + " clientAge=" + since + " serverAge=" + age + " progress=" + progress
                + " mana=" + ClientMana.current() + " hp=" + mc.player.getHealth());
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(REPORT.resolveSibling(view + ".png"));
        }
    }

    private static void finish(Minecraft mc, String result) throws Exception {
        done = true;
        KeyMapping.set(InputConstants.getKey("key.keyboard.r"), false);
        mc.options.keyUp.setDown(false);
        Files.write(REPORT.resolveSibling("server.txt"), SERVER);
        Files.write(REPORT.resolveSibling("frames.txt"), FRAMES);
        Files.writeString(REPORT, result + " " + VIEWS);
        mc.stop();
    }
}
