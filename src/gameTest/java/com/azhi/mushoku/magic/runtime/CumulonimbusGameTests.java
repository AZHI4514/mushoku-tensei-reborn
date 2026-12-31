package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class CumulonimbusGameTests {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.parse("mushoku_tensei_reborn:water"));
    private static final int RADIUS = (int) StormParams.DEFAULT.finaleRadius() + 2;

    private static Vec3 site(GameTestHelper h, int slot) {
        return h.absoluteVec(new Vec3(1.5, 1, 1.5)).add(3000 + 400 * slot, 0, 0);
    }

    private static AABB cloudColumn(ServerPlayer caster) {
        var level = caster.serverLevel();
        var pos = caster.blockPosition();
        double reach = StormParams.DEFAULT.range() + 16;
        return new AABB(pos.getX() - reach, level.getMinBuildHeight(), pos.getZ() - reach,
                pos.getX() + reach + 1, level.getMaxBuildHeight(), pos.getZ() + reach + 1);
    }

    /** Keeps the storm's chunks entity-ticking for the whole test and releases them at the end. */
    private static Runnable forceLoad(ServerLevel level, Vec3 center) {
        var chunks = new ArrayList<long[]>();
        int cx = ((int) Math.floor(center.x)) >> 4, cz = ((int) Math.floor(center.z)) >> 4;
        int r = (RADIUS >> 4) + 1;
        for (int x = cx - r; x <= cx + r; x++)
            for (int z = cz - r; z <= cz + r; z++)
                if (level.setChunkForced(x, z, true)) chunks.add(new long[] {x, z});
        return () -> chunks.forEach(c -> level.setChunkForced((int) c[0], (int) c[1], false));
    }

    private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, Vec3 at) {
        T mob = type.create(level);
        mob.moveTo(at.x, at.y, at.z, 0, 0);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static Map<BlockPos, BlockState> snapshot(ServerLevel level, BlockPos center) {
        var states = new HashMap<BlockPos, BlockState>();
        for (var pos : BlockPos.betweenClosed(center.offset(-RADIUS, -3, -RADIUS), center.offset(RADIUS, 8, RADIUS)))
            states.put(pos.immutable(), level.getBlockState(pos));
        return states;
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_rules", timeoutTicks = 1200)
    public static void vanillaLightningSpellDamageAndNoBlockWrites(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var difficulty = level.getDifficulty();
        boolean fireTick = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        server.setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, server);
        Vec3 target = site(h, 0);
        var release = forceLoad(level, target);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormCaster"));
        caster.setPos(target.x, target.y, target.z);
        level.addNewPlayer(caster);
        var storm = CumulonimbusEntity.summon(caster, target, 4514);
        h.assertTrue(storm != null && !storm.shouldBeSaved(), "Storm not spawned or would be saved");
        h.assertTrue(storm.getY() == 184 && storm.base() == 184 && storm.wall() == 164 && storm.top() == 224,
                "Incorrect storm geometry above the flat test world");
        var bolts = storm.plan().bolts();
        var first = bolts.getFirst();
        Vec3 golemAt = Vec3.atBottomCenterOf(storm.foot());
        var golem = spawn(level, EntityType.IRON_GOLEM, golemAt);
        var creeper = spawn(level, EntityType.CREEPER, golemAt.add(2.5, 0, 0));
        Vec3 pigAt = golemAt.add(-2.5, 0, 0);
        spawn(level, EntityType.PIG, pigAt);
        Vec3 villagerAt = golemAt.add(0, 0, 2.5);
        spawn(level, EntityType.VILLAGER, villagerAt);
        var before = snapshot(level, BlockPos.containing(target.x, storm.ground(), target.z));

        // The single scheduled finale brings exactly one tagged vanilla lightning caused by the caster.
        Set<UUID> seen = new HashSet<>();
        Map<Integer, Integer> perTick = new HashMap<>();
        int start = (int) h.getTick();
        h.onEachTick(() -> {
            for (var bolt : level.getEntitiesOfClass(LightningBolt.class, new AABB(BlockPos.containing(target)).inflate(RADIUS, 64, RADIUS),
                    b -> b.getTags().contains(CumulonimbusEntity.BOLT_TAG))) {
                if (seen.add(bolt.getUUID())) {
                    perTick.merge(storm.isRemoved() ? -1 : storm.ageTicks(), 1, Integer::sum);
                    h.assertTrue(bolt.getCause() == caster, "Lightning not attributed to the caster");
                }
            }
        });
        h.runAtTickTime(start + first.tick() + CumulonimbusEntity.DAMAGE_DELAY + 2, () -> {
            h.assertTrue(storm.strikes().getFirst().foot().equals(BlockPos.containing(golemAt)), "First bolt missed golem");
            var source = golem.getLastDamageSource();
            h.assertTrue(source != null && source.is(WATER) && source.getEntity() == caster, "Wrong damage source: " + source);
            h.assertTrue(golem.getHealth() <= golem.getMaxHealth() - 38 + 0.01 && golem.getHealth() >= golem.getMaxHealth() - 48,
                    "Bolt total damage was not high enough: " + golem.getHealth());
            h.assertTrue(creeper.isPowered(), "Creeper not charged");
            h.assertTrue(!level.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(pigAt)).inflate(2),
                    m -> m.getType() == EntityType.ZOMBIFIED_PIGLIN).isEmpty(), "Pig did not become a zombified piglin");
            h.assertTrue(!level.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(villagerAt)).inflate(2),
                    m -> m.getType() == EntityType.WITCH).isEmpty(), "Villager did not become a witch");
        });
        var probe = EntityType.LIGHTNING_BOLT.create(level);
        probe.addTag(CumulonimbusEntity.BOLT_TAG);
        probe.setCause(caster);
        var struck = new net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent(caster, probe);
        CumulonimbusEntity.spareCaster(struck);
        var bystander = new net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent(golem, probe);
        CumulonimbusEntity.spareCaster(bystander);
        h.assertTrue(struck.isCanceled() && !bystander.isCanceled(), "Caster exemption is wrong");
        h.runAtTickTime(start + StormParams.DEFAULT.finale() + 4, () -> h.assertTrue(
                caster.getHealth() == caster.getMaxHealth() && !caster.isOnFire(), "The caster was hurt by their own storm"));
        h.runAtTickTime(start + StormParams.DEFAULT.clearEnd() + 3, () -> {
            try {
                h.assertTrue(storm.isRemoved(), "Storm outlived its timeline");
                var expected = new HashMap<Integer, Integer>();
                bolts.forEach(b -> expected.merge(b.tick(), 1, Integer::sum));
                int total = perTick.values().stream().mapToInt(Integer::intValue).sum();
                h.assertTrue(total == 1, "Expected one finale vanilla bolt, saw " + total + " " + perTick);
                for (var entry : expected.entrySet()) {
                    int got = perTick.getOrDefault(entry.getKey(), 0) + perTick.getOrDefault(entry.getKey() + 1, 0);
                    h.assertTrue(got >= entry.getValue(), "Bolts missing at S+" + entry.getKey() + ": " + perTick);
                }
                var after = snapshot(level, BlockPos.containing(target.x, storm.ground(), target.z));
                var changed = before.entrySet().stream().filter(e -> !after.get(e.getKey()).equals(e.getValue())).map(Map.Entry::getKey).toList();
                h.assertTrue(changed.isEmpty(), "Blocks changed with doFireTick off: " + changed.subList(0, Math.min(5, changed.size())));
                h.succeed();
            } finally {
                server.setDifficulty(difficulty, true);
                level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(fireTick, server);
                level.getEntitiesOfClass(Entity.class, new AABB(BlockPos.containing(target)).inflate(RADIUS + 8, 64, RADIUS + 8),
                        e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
                level.removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
                release.run();
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_fire", timeoutTicks = 650)
    public static void withFireTickOnlyFireAppears(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var difficulty = level.getDifficulty();
        boolean fireTick = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        server.setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(true, server);
        Vec3 target = site(h, 1);
        var release = forceLoad(level, target);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormFire"));
        var storm = CumulonimbusEntity.summon(caster, target, 4514);
        var first = storm.plan().bolts().getFirst();
        var center = BlockPos.containing(target.x, storm.ground(), target.z);
        var before = snapshot(level, center);
        int start = (int) h.getTick();
        h.runAtTickTime(start + first.tick() + 2, () -> {
            try {
                var bolts = level.getEntitiesOfClass(LightningBolt.class, new AABB(center).inflate(RADIUS, 64, RADIUS));
                var foot = storm.foot();
                String states = " states=" + level.getBlockState(foot) + "/" + level.getBlockState(foot.below())
                        + " fireState=" + net.minecraft.world.level.block.BaseFireBlock.getState(level, foot)
                        + " survive=" + net.minecraft.world.level.block.BaseFireBlock.getState(level, foot).canSurvive(level, foot)
                        + " difficulty=" + level.getDifficulty() + " rule=" + level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
                h.assertTrue(!bolts.isEmpty() || storm.ageTicks() < first.tick(), "No lightning; storm age " + storm.ageTicks()
                        + " removed=" + storm.isRemoved() + " foot=" + foot + " loaded=" + level.isLoaded(foot));
                var after = snapshot(level, center);
                var changed = before.entrySet().stream().filter(e -> !after.get(e.getKey()).equals(e.getValue())).toList();
                h.assertTrue(!changed.isEmpty(), "No fire at all at normal difficulty with doFireTick on; bolts=" + bolts.size() + " at " + bolts.stream().map(Entity::blockPosition).toList() + " age " + storm.ageTicks() + states);
                h.assertTrue(changed.stream().allMatch(e -> after.get(e.getKey()).is(net.minecraft.world.level.block.Blocks.FIRE)),
                        "A non-fire block changed");
                h.succeed();
            } finally {
                storm.discard();
                for (var pos : BlockPos.betweenClosed(center.offset(-RADIUS, -3, -RADIUS), center.offset(RADIUS, 8, RADIUS)))
                    if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FIRE)) level.removeBlock(pos, false);
                level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(fireTick, server);
                server.setDifficulty(difficulty, true);
                release.run();
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_dimensions", timeoutTicks = 650)
    public static void netherAndEndBothSummon(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var clouds = new ArrayList<CumulonimbusEntity>();
        var releases = new ArrayList<Runnable>();
        var profile = new GameProfile(UUID.randomUUID(), "StormDim");
        for (var key : List.of(Level.NETHER, Level.END)) {
            var level = server.getLevel(key);
            h.assertTrue(level != null, "Missing dimension " + key);
            var caster = new FakePlayer(level, profile);
            caster.setPos(0.5, 70, 0.5);
            // The strike is at a chunk corner. Keep its entire neighborhood
            // ticking even in a fresh, playerless GameTest dimension.
            releases.add(forceLoad(level, caster.position()));
            var storm = CumulonimbusEntity.summon(caster, new Vec3(0.5, 70, 0.5), 7);
            h.assertTrue(storm != null && storm.top() <= level.getMaxBuildHeight() - 4 && storm.base() > storm.ground(),
                    "Bad cloud in " + key.location());
            clouds.add(storm);
        }
        h.runAtTickTime(h.getTick() + StormParams.DEFAULT.finale() + CumulonimbusEntity.DAMAGE_DELAY + 2, () -> {
            try {
                for (var storm : clouds) {
                    h.assertTrue(storm.strikes().size() == 1 && storm.strikes().getFirst().foot().equals(storm.foot()),
                            "First lightning missed the dimension surface in " + storm.level().dimension()
                                    + ", age=" + storm.ageTicks() + ", ticks=" + storm.tickCount
                                    + ", removed=" + storm.isRemoved() + ", loaded=" + storm.level().isLoaded(storm.foot()));
                }
                h.succeed();
            } finally {
                clouds.forEach(Entity::discard);
                releases.forEach(Runnable::run);
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_view")
    public static void interruptedChantsFadeFromTheLastCondensationFrame(GameTestHelper h) {
        for (var params : List.of(StormParams.DEFAULT, StormParams.LIGHTNING)) {
            for (var mode : ChantMode.values()) checkCondensation(h, params, mode);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_view")
    public static void shortChantActivationSnapshotsKeepFormationFrame(GameTestHelper h) {
        for (var params : List.of(StormParams.DEFAULT, StormParams.LIGHTNING)) {
            for (var mode : ChantMode.values()) checkActivation(h, params, mode);
        }
        h.succeed();
    }

    private static void checkActivation(GameTestHelper h, StormParams params, ChantMode mode) {
        boolean lightning = params == StormParams.LIGHTNING;
        var rank = lightning ? Spell.Rank.KING : Spell.Rank.SAINT;
        int duration = mode.timing(rank).chantTicks();
        int release = switch (mode) {
            case FULL -> ChantMode.SHORTENED.timing(rank).chantTicks();
            case SHORTENED, SILENT -> ChantMode.SILENT.timing(rank).chantTicks();
        };
        long born = 100, activated = born + release;
        var plan = new StormPlan(4514, params);
        var view = new StormView(ResourceLocation.withDefaultNamespace("overworld"), UUID.randomUUID(), BlockPos.ZERO,
                184, 184 - params.wallDrop(), 184 + params.thickness(), 4514, born, duration, lightning ? StormView.Kind.LIGHTNING : StormView.Kind.CUMULONIMBUS,
                activated, StormView.UNSET, -1, activated + params.clearEnd(), List.of());
        String label = rank + " " + mode;
        for (long offset : new long[]{-1, 0, 3, params.rainStart() - 1}) {
            long now = activated + offset;
            double handoff = now - born;
            var sample = view.frame(plan, now - born, offset, handoff);
            var preview = plan.forming(now - born, duration, 0);
            h.assertTrue(sample.cloud().equals(preview) && sample.condensation() == plan.formingRain(now - born, duration, 0),
                    label + " activation skipped the forming cloud at offset " + offset);
            h.assertTrue(sample.rainRadius(params) == preview.radius(params), label + " condensation jumped to full width");
            var next = view.frame(plan, now - born + 0.5, offset + 0.5, handoff);
            if (now < born + duration) h.assertTrue(next.cloud().spread() > preview.spread()
                    && next.cloud().spread() < 1, label + " missing interpolated frame at " + offset);
        }
        h.assertTrue(view.age(activated, 0) == 0 && view.cloud(plan, activated + params.rainStart(), 0).equals(plan.active(params.rainStart(), -1)),
                label + " changed the established storm clock");
    }

    private static void checkCondensation(GameTestHelper h, StormParams params, ChantMode mode) {
        boolean lightning = params == StormParams.LIGHTNING;
        var rank = lightning ? Spell.Rank.KING : Spell.Rank.SAINT;
        int duration = mode.timing(rank).chantTicks();
        long born = 100, stop = born + (mode == ChantMode.SILENT ? 2 : duration / 4);
        var plan = new StormPlan(4514, params);
        var forming = new StormView(ResourceLocation.withDefaultNamespace("overworld"), UUID.randomUUID(), BlockPos.ZERO,
                184, 184 - params.wallDrop(), 184 + params.thickness(), 4514, born, duration, lightning ? StormView.Kind.LIGHTNING : StormView.Kind.CUMULONIMBUS,
                StormView.UNSET, StormView.UNSET, -1, born + duration + params.cancelTicks(), List.of());
        var cancelled = new StormView(forming.dimension(), forming.id(), forming.foot(), forming.base(), forming.wall(),
                forming.top(), forming.seed(), born, duration, lightning ? StormView.Kind.LIGHTNING : StormView.Kind.CUMULONIMBUS, StormView.UNSET, stop, -1,
                stop + params.cancelTicks(), List.of());
        String label = rank + " " + mode + " ";
        double rain = forming.condensation(plan, stop, 0);
        double edge = forming.cloud(plan, stop, 0).radius(params);
        h.assertTrue(rain > 0 && edge < params.radius(), label + "missing early condensation");
        h.assertTrue(cancelled.condensation(plan, stop, 0) == rain, label + "rain jumped on cancellation");
        for (long tick = stop; tick < cancelled.expiresAt(); tick++) {
            var sample = cancelled.frame(plan, tick - born + 0.5, -1, -1);
            var fading = sample.cloud();
            double next = sample.condensation();
            double elapsed = tick - stop + 0.5;
            h.assertTrue(next < rain && next == plan.formingRain(stop - born, duration, elapsed),
                    label + "rain after " + elapsed + " ticks: " + rain + " -> " + next);
            h.assertTrue(sample.rainRadius(params) == fading.radius(params) && fading.radius(params) < edge,
                    label + "condensation outran its receding cloud");
            rain = next;
            edge = fading.radius(params);
        }
        h.assertTrue(cancelled.condensation(plan, cancelled.expiresAt(), 0) == 0, label + "expired cloud still condensing");
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_view", timeoutTicks = 180)
    public static void rainRemainsVisibleAfterLeavingTheCloudColumn(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = site(helper, 9);
        var outside = center.add(StormParams.DEFAULT.radius() + 64, 0, 0);
        var releaseCenter = forceLoad(level, center);
        var releaseOutside = forceLoad(level, outside);
        var viewer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormObserver"));
        var received = new ArrayList<StormView>();
        viewer.connection = new ServerGamePacketListenerImpl(level.getServer(), viewer.connection.getConnection(), viewer,
                CommonListenerCookie.createInitial(viewer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof StormView snapshot) {
                    received.add(snapshot);
                }
            }
        };
        viewer.setPos(center);
        level.addNewPlayer(viewer);
        var storm = CumulonimbusEntity.summon(viewer, center, 4514);
        var initial = received.getLast();
        long start = helper.getTick();
        helper.runAtTickTime(start + 100, () -> {
            viewer.setPos(outside);
            received.clear();
            storm.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        });
        helper.runAtTickTime(start + 125, () -> {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                helper.assertTrue(storm.isRemoved() && !received.isEmpty(), "Lost the storm when its center left tracking");
                StormView.CODEC.encode(buffer, received.getLast());
                var remote = StormView.CODEC.decode(buffer);
                helper.assertTrue(remote.equals(initial) && !buffer.isReadable(), "Snapshot changed or restarted on crossing");
                long now = level.getGameTime();
                var plan = storm.plan();
                var frame = remote.frame(plan, now - remote.born(), remote.age(now, 0), -1);
                var cloud = frame.cloud();
                helper.assertTrue(cloud.radius(plan.params()) == plan.params().radius()
                        && frame.rainRadius(plan.params()) == plan.params().radius() && remote.condensation(plan, now, 0) == 0
                        && plan.rain(remote.age(now, 0)) == 1, "Missing mature cloud or rain outside the column");
                helper.assertTrue(remote.expiresAt() == initial.activated() + plan.params().clearEnd()
                        && remote.strikes().isEmpty(), "Untracked storm lost its deadline or invented a strike");
                storm.retire();
                var fading = received.getLast();
                helper.assertTrue(fading.retiredAt() >= 0 && fading.expiresAt() == now + plan.retireTicks(),
                        "Outside observer missed explicit retirement");
                helper.succeed();
            } finally {
                buffer.release();
                storm.discard();
                level.removePlayerImmediately(viewer, Entity.RemovalReason.DISCARDED);
                releaseOutside.run();
                releaseCenter.run();
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_recast", timeoutTicks = 1200)
    public static void sameCasterCanPayForTwoIndependentStorms(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        boolean fireTick = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, server);
        Vec3 first = site(h, 2);
        Vec3 second = first.add(320, 0, 0);
        var releaseFirst = forceLoad(level, first);
        var releaseSecond = forceLoad(level, second);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormTwice"));
        caster.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(SpellData.catalog().find(Spell.STORM),
                SpellData.catalog()));
        PlayerMana.setCap(caster, 126);
        PlayerMana.fill(caster);
        var old = castStormAt(h, caster, first);
        h.assertTrue(caster.getData(PlayerMana.MANA) == 63, "First storm was not paid for exactly once");
        Set<UUID> oldArea = new HashSet<>(), newArea = new HashSet<>();
        int start = (int) h.getTick();
        CumulonimbusEntity[] fresh = {null};
        h.onEachTick(() -> {
            for (var bolt : level.getEntitiesOfClass(LightningBolt.class, new AABB(BlockPos.containing(first)).inflate(RADIUS, 64, RADIUS),
                    b -> b.getTags().contains(CumulonimbusEntity.BOLT_TAG))) oldArea.add(bolt.getUUID());
            for (var bolt : level.getEntitiesOfClass(LightningBolt.class, new AABB(BlockPos.containing(second)).inflate(RADIUS, 64, RADIUS),
                    b -> b.getTags().contains(CumulonimbusEntity.BOLT_TAG))) newArea.add(bolt.getUUID());
        });
        h.runAtTickTime(start + 150, () -> {
            fresh[0] = castStormAt(h, caster, second);
            h.assertTrue(old.active() && fresh[0].active() && old.retiredAt() < 0
                    && !old.getUUID().equals(fresh[0].getUUID()) && old.ageTicks() > fresh[0].ageTicks()
                    && caster.getData(PlayerMana.MANA) == 0 && PlayerSpells.current(caster).practice(Spell.School.WATER) == 2,
                    "Second paid storm replaced, restarted or double charged the first");
        });
        h.runAtTickTime(start + StormParams.DEFAULT.finale() + 3, () ->
                h.assertTrue(!old.isRemoved() && old.strikes().size() == 1 && fresh[0].strikes().isEmpty(),
                        "First storm failed to strike on its own clock"));
        h.runAtTickTime(start + StormParams.DEFAULT.clearEnd() + 3, () ->
                h.assertTrue(old.isRemoved() && !fresh[0].isRemoved(), "Storms did not expire independently"));
        h.runAtTickTime(start + 150 + StormParams.DEFAULT.clearEnd() + 3, () -> {
            try {
                h.assertTrue(fresh[0].isRemoved() && oldArea.size() == 1 && newArea.size() == 1
                        && oldArea.contains(old.strikes().getFirst().lightning())
                        && newArea.contains(fresh[0].strikes().getFirst().lightning()),
                        "Expected a single vanilla bolt at each locked column: " + oldArea + " / " + newArea);
                h.succeed();
            } finally {
                PlayerChants.logout(new PlayerEvent.PlayerLoggedOutEvent(caster));
                level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(fireTick, server);
                releaseFirst.run();
                releaseSecond.run();
            }
        });
    }

    private static CumulonimbusEntity castStormAt(GameTestHelper h, ServerPlayer caster, Vec3 target) {
        caster.setPos(target);
        caster.setXRot(90);
        PlayerChants.start(caster);
        int duration = SpellData.catalog().find(Spell.STORM).chantTicks();
        for (int i = 0; i < duration; i++) PlayerChants.tick(new PlayerTickEvent.Post(caster));
        var clouds = caster.serverLevel().getEntitiesOfClass(CumulonimbusEntity.class, cloudColumn(caster),
                cloud -> caster.getUUID().equals(cloud.owner()) && cloud.active());
        h.assertTrue(clouds.size() == 1, "No unique paid storm at " + target + ": " + clouds.size());
        return clouds.getFirst();
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_learn", timeoutTicks = 600)
    public static void grantAndCastWithOneHundredWaterCasts(GameTestHelper h) {
        var reader = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "StormLearner"));
        SpellTestContent.prepareCaster(reader);
        Vec3 at = site(h, 3);
        var release = forceLoad(h.getLevel(), at);
        var releaseAim = forceLoad(h.getLevel(), at.add(0, 0, StormParams.DEFAULT.range()));
        reader.setPos(at.x, h.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                (int) Math.floor(at.x), (int) Math.floor(at.z)), at.z);
        var storm = ResourceLocation.parse(Spell.STORM);
        reader.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.WATER,
                new SpellProgress.Practice(Spell.School.WATER, 100)), Spell.WATER));
        SpellCommands.grant(reader, SpellData.catalog().find(Spell.STORM));
        var progress = PlayerSpells.current(reader);
        h.assertTrue(progress.title(Spell.School.WATER, SpellData.catalog()).orElseThrow() == Spell.Rank.SAINT, "Title not raised to saint");
        PlayerSpells.editBar(reader, storm, true);
        PlayerSpells.select(reader, Optional.of(storm));
        PlayerMana.set(reader, 100);
        reader.setYRot(180);
        reader.setXRot(0);
        var obstacle = BlockPos.containing(reader.getEyePosition()).north(96);
        var original = h.getLevel().getBlockState(obstacle);
        try {
            h.getLevel().setBlockAndUpdate(obstacle, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(BlockPos.containing(CumulonimbusEntity.aim(reader)).equals(obstacle), "Aim missed the wall's northward column");
        } finally {
            h.getLevel().setBlockAndUpdate(obstacle, original);
        }
        reader.setYRot(0);
        PlayerChants.start(reader);
        h.assertTrue(PlayerChants.active(reader), "Chant did not start");
        var forming = h.getLevel().getEntitiesOfClass(CumulonimbusEntity.class, cloudColumn(reader));
        h.assertTrue(forming.size() == 1 && !forming.getFirst().active(), "Missing cloud at chant start");
        var fixed = forming.getFirst().position();
        h.assertTrue(fixed.y == 184, "Chant did not start at Y=184");
        h.assertTrue(fixed.z == reader.getZ() + 128, "Unobstructed aim did not reach 128 blocks");
        reader.setYRot(180);
        reader.setXRot(-10);
        reader.setPos(reader.position().add(12, 0, 0));
        for (int i = 0; i < 399; i++) PlayerChants.tick(new PlayerTickEvent.Post(reader));
        h.assertTrue(PlayerChants.active(reader) && reader.getData(PlayerMana.MANA) == 100, "Finished before 400 ticks");
        PlayerChants.tick(new PlayerTickEvent.Post(reader));
        var clouds = h.getLevel().getEntitiesOfClass(CumulonimbusEntity.class, cloudColumn(reader));
        h.assertTrue(clouds.size() == 1, "Expected one cloud, found " + clouds.size());
        h.assertTrue(clouds.getFirst() == forming.getFirst() && clouds.getFirst().active()
                && clouds.getFirst().position().equals(fixed), "Activation re-aimed or replaced the forming cloud");
        PlayerChants.interrupt(reader);
        h.assertTrue(!clouds.getFirst().cancelled(), "Late release cancelled a completed cast");
        h.assertTrue(reader.getData(PlayerMana.MANA) == 37, "Mana after the cast: " + reader.getData(PlayerMana.MANA));
        h.assertTrue(PlayerSpells.current(reader).practice(Spell.School.WATER) == 101, "Practice not recorded once");
        clouds.forEach(Entity::discard);
        releaseAim.run();
        release.run();
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "storm2d_cancel", timeoutTicks = 1100)
    public static void releaseNeverStartsTheStorm(GameTestHelper h) {
        var level = h.getLevel();
        Vec3 at = site(h, 4);
        var release = forceLoad(level, at);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormCancel"));
        SpellTestContent.prepareCaster(caster);
        caster.setPos(at);
        caster.setXRot(80);
        caster.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.STORM,
                new SpellProgress.Practice(Spell.School.WATER, 0)), Spell.STORM));
        PlayerMana.set(caster, 62);
        PlayerChants.start(caster);
        var box = cloudColumn(caster);
        h.assertTrue(!PlayerChants.active(caster) && level.getEntitiesOfClass(CumulonimbusEntity.class, box).isEmpty(), "Rejected cast left a cloud");
        var old = CumulonimbusEntity.summon(caster, at, 99);
        for (int elapsed : new int[]{1, 200, 399, 400}) {
            PlayerMana.set(caster, 100);
            PlayerChants.start(caster);
            h.assertTrue(PlayerChants.active(caster), "Cancel left recovery or blocked next cast");
            if (elapsed == 400) PlayerMana.set(caster, 62);
            for (int tick = 0; tick < elapsed; tick++) PlayerChants.tick(new PlayerTickEvent.Post(caster));
            PlayerChants.interrupt(caster);
            h.assertTrue(old.retiredAt() < 0 && caster.getData(PlayerMana.MANA) == (elapsed == 400 ? 62 : 100), "Cancelled cast charged mana or retired old cloud");
        }
        List<Runnable> interruptions = List.of(
                () -> PlayerChants.death(new LivingDeathEvent(caster, caster.damageSources().generic())),
                () -> PlayerChants.logout(new PlayerEvent.PlayerLoggedOutEvent(caster)),
                () -> PlayerChants.dimensionChanged(new PlayerEvent.PlayerChangedDimensionEvent(caster, Level.OVERWORLD, Level.NETHER)));
        for (var interruption : interruptions) {
            PlayerMana.set(caster, 100);
            PlayerChants.start(caster);
            h.assertTrue(PlayerChants.active(caster), "Could not restart after interruption");
            interruption.run();
            h.assertTrue(!PlayerChants.active(caster) && caster.getData(PlayerMana.MANA) == 100 && old.retiredAt() < 0,
                    "Interrupted chant replaced the old storm, stayed active or consumed mana");
        }
        old.discard();
        var cancelled = level.getEntitiesOfClass(CumulonimbusEntity.class, box);
        h.assertTrue(cancelled.size() == 4 + interruptions.size() && cancelled.stream().allMatch(CumulonimbusEntity::cancelled), "Missing fading clouds");
        h.assertTrue(PlayerSpells.current(caster).practice(Spell.School.WATER) == 0, "Interruption granted practice");
        int start = (int) h.getTick();
        h.runAtTickTime(start + 60, () -> h.assertTrue(cancelled.stream().allMatch(c -> !c.isRemoved() && c.cloud(0).opacity() > 0), "Fade cut short"));
        h.runAtTickTime(start + 122, () -> h.assertTrue(cancelled.stream().allMatch(Entity::isRemoved), "Expired cloud remains"));
        h.runAtTickTime(start + 970, () -> {
            release.run();
            h.assertTrue(cancelled.stream().noneMatch(c -> c.active() || c.boltsSpawned() != 0), "A cancelled cloud fired");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty", batch = "storm2e_copper", timeoutTicks = 650)
    public static void lockedFinaleSparesCasterAndCleansCopper(GameTestHelper h) {
        var level = h.getLevel();
        var at = site(h, 6);
        var release = forceLoad(level, at);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormEmpty"));
        caster.setPos(at);
        level.addNewPlayer(caster);
        var rules = level.getGameRules();
        boolean fire = rules.getBoolean(GameRules.RULE_DOFIRETICK);
        rules.getRule(GameRules.RULE_DOFIRETICK).set(false, level.getServer());
        var cloud = CumulonimbusEntity.summon(caster, at, 4514);
        var center = cloud.foot();
        caster.setPos(Vec3.atBottomCenterOf(center));
        var observed = new HashSet<LightningBolt>();
        h.onEachTick(() -> observed.addAll(level.getEntitiesOfClass(LightningBolt.class,
                new AABB(center).inflate(RADIUS, 64, RADIUS), b -> b.getCause() == caster)));
        var copper = center.below();
        var original = level.getBlockState(copper);
        level.setBlockAndUpdate(copper, net.minecraft.world.level.block.Blocks.OXIDIZED_COPPER.defaultBlockState());
        h.runAtTickTime(h.getTick() + StormParams.DEFAULT.finale() + CumulonimbusEntity.DAMAGE_DELAY + 2, () -> {
            try {
                var strikes = cloud.strikes();
                h.assertTrue(strikes.size() == 1, "Empty sky lost the finale: " + strikes.size());
                h.assertTrue(strikes.getFirst().foot().equals(center), "Finale moved from the locked column: " + strikes.getFirst());
                h.assertTrue(observed.size() == 1 && observed.iterator().next().getUUID().equals(strikes.getFirst().lightning()),
                        "Expected exactly the confirmed vanilla bolt at the caster's feet");
                h.assertTrue(caster.getHealth() == caster.getMaxHealth() && !caster.isOnFire() && caster.getLastDamageSource() == null,
                        "The caster took damage or caught fire at the locked impact point");
                h.assertTrue(level.getBlockState(copper).is(net.minecraft.world.level.block.Blocks.COPPER_BLOCK),
                        "Vanilla lightning did not clean copper");
                h.succeed();
            } finally {
                cloud.discard();
                level.setBlockAndUpdate(copper, original);
                level.removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
                rules.getRule(GameRules.RULE_DOFIRETICK).set(fire, level.getServer());
                release.run();
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "storm2d_lock", timeoutTicks = 700)
    public static void fixedFinaleOnlyDamagesMobsInRangeAtImpact(GameTestHelper h) {
        var level = h.getLevel();
        var center = site(h, 5);
        var release = forceLoad(level, center);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormEdge"));
        caster.setPos(center);
        var cloud = CumulonimbusEntity.summon(caster, center, 4514);
        var floor = BlockPos.containing(cloud.getX(), cloud.ground(), cloud.getZ());
        var point = Vec3.atBottomCenterOf(floor);
        var moving = spawn(level, EntityType.IRON_GOLEM, point);
        var inside = spawn(level, EntityType.IRON_GOLEM, point.add(-9, 0, 0));
        var outside = spawn(level, EntityType.IRON_GOLEM, point.add(5, 0, 4));
        var roof = floor.above(10);
        var original = level.getBlockState(roof);
        level.setBlockAndUpdate(roof, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        int start = (int) h.getTick();
        h.runAtTickTime(start + StormParams.DEFAULT.finale() - 2, () -> {
            h.assertTrue(cloud.strikes().isEmpty(), "Lightning appeared before the finale: " + cloud.strikes());
            moving.setPos(point.add(9, 0, 0));
            inside.setPos(point.add(-StormParams.DEFAULT.finaleRadius(), 0, 0));
        });
        h.runAtTickTime(start + StormParams.DEFAULT.finale() + 32, () -> {
            try {
                var hits = cloud.strikes();
                h.assertTrue(hits.size() == 1 && hits.getFirst().index() == 0 && hits.getFirst().foot().equals(floor),
                        "Finale moved after the target entity moved: " + hits);
                h.assertTrue(inside.getHealth() == inside.getMaxHealth() - StormParams.DEFAULT.damage(),
                        "Expected one water hit at the radius boundary, health=" + inside.getHealth());
                h.assertTrue(moving.getHealth() == moving.getMaxHealth() && outside.getHealth() == outside.getMaxHealth(),
                        "The finale followed a mob or damaged a corner outside the circle");
                h.succeed();
            } finally {
                for (var entity : List.of(moving, outside, inside, cloud)) entity.discard();
                level.setBlockAndUpdate(roof, original);
                release.run();
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "lightning", timeoutTicks = 180)
    public static void lightningVariantStrikesAndDamagesAtLockedPoint(GameTestHelper h) {
        var level = h.getLevel();
        var center = site(h, 7);
        var release = forceLoad(level, center);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LightningCaster"));
        SpellTestContent.prepareCaster(caster);
        caster.setPos(center);
        level.addNewPlayer(caster);
        var storm = CumulonimbusEntity.summon(caster, center, 4513);
        var cloud = CumulonimbusEntity.summonLightning(caster, center, 4514);
        h.assertTrue(cloud != null && cloud.plan().params() == StormParams.LIGHTNING,
                "Lightning did not use its compact storm profile");
        h.assertTrue(storm != null && storm.retiredAt() < 0 && !storm.getUUID().equals(cloud.getUUID()),
                "Lightning displaced the same caster's Cumulonimbus at the same column");
        var point = Vec3.atBottomCenterOf(cloud.foot());
        var innerBlock = cloud.foot().above().east(4);
        // Keep the wide-range probe on a separate ray so the near probe cannot shield it.
        var outerBlock = cloud.foot().above().north(10).east(10);
        level.setBlockAndUpdate(innerBlock, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(outerBlock, Blocks.OAK_PLANKS.defaultBlockState());
        var golem = spawn(level, EntityType.IRON_GOLEM, point.add(2, 0, 0));
        int start = (int) h.getTick();
        h.runAtTickTime(start + StormParams.LIGHTNING.finale() + CumulonimbusEntity.DAMAGE_DELAY + 2, () -> {
            try {
                h.assertTrue(cloud.strikes().size() == 1 && cloud.strikes().getFirst().foot().equals(cloud.foot()),
                        "Lightning missed its locked impact column");
                h.assertTrue(!golem.isAlive() || golem.getHealth() <= golem.getMaxHealth() - StormParams.LIGHTNING.damage(),
                        "Lightning did not deliver its large-area damage: " + golem.getHealth());
                h.assertTrue(level.isEmptyBlock(innerBlock) && level.isEmptyBlock(outerBlock),
                        "Lightning explosion did not destroy blocks across its wider radius: inner="
                                + level.getBlockState(innerBlock).getBlock() + " outer=" + level.getBlockState(outerBlock).getBlock());
                h.assertTrue(caster.getHealth() == caster.getMaxHealth() && !caster.isOnFire(),
                        "Caster was hit by their own Lightning");
                h.succeed();
            } finally {
                cloud.discard();
                storm.discard();
                golem.discard();
                level.removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
                release.run();
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "lightning_chant", timeoutTicks = 760)
    public static void lightningChantWaitsForReleaseBeforeRecovery(GameTestHelper h) {
        checkLightningRelease(h, 0);
    }

    @GameTest(template = "gametest_empty", batch = "lightning_held", timeoutTicks = 270)
    public static void holdingLightningPastClearanceStillRequiresKeyUp(GameTestHelper h) {
        checkLightningRelease(h, 142);
    }

    private static void checkLightningRelease(GameTestHelper h, int holdTicks) {
        var level = h.getLevel();
        var center = site(h, 8);
        var release = forceLoad(level, center);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LightningChanter"));
        SpellTestContent.prepareCaster(caster);
        caster.setPos(center);
        caster.setXRot(90);
        caster.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.LIGHTNING,
                new SpellProgress.Practice(Spell.School.WATER, 0)), Spell.LIGHTNING));
        PlayerMana.set(caster, 100);
        level.addNewPlayer(caster);
        PlayerChants.start(caster);
        var clouds = level.getEntitiesOfClass(CumulonimbusEntity.class, cloudColumn(caster),
                c -> caster.getUUID().equals(c.owner()));
        h.assertTrue(PlayerChants.active(caster) && clouds.size() == 1 && !clouds.getFirst().active(),
                "Expected one forming Lightning cloud for this caster, found " + clouds.size());
        var cloud = clouds.getFirst();
        for (int tick = 0; tick < SpellData.catalog().find(Spell.LIGHTNING).chantTicks(); tick++)
            PlayerChants.tick(new PlayerTickEvent.Post(caster));
        h.assertTrue(PlayerChants.active(caster) && cloud.active(), "Lightning did not activate at 600 ticks");
        h.assertTrue(caster.getData(PlayerMana.MANA) == 20
                && PlayerSpells.current(caster).practice(Spell.School.WATER) == 1, "Lightning settlement was not charged once");
        Runnable keyUp = () -> {
            if (holdTicks > 0) {
                PlayerChants.tick(new PlayerTickEvent.Post(caster));
                h.assertTrue(cloud.isRemoved() && PlayerChants.active(caster),
                        "Cloud expiry must not release the held cast, nor may holding prolong the cloud");
            }
            PlayerChants.interrupt(caster);
            h.assertTrue(!PlayerChants.active(caster) && !cloud.cancelled(), "Release cancelled the completed Lightning storm");
            // Enough mana for another cast, so only recovery can block it.
            PlayerMana.fill(caster);
            PlayerChants.start(caster);
            h.assertTrue(!PlayerChants.active(caster), "Lightning recast before its release cooldown elapsed");
        };
        if (holdTicks == 0) keyUp.run();
        else h.runAfterDelay(holdTicks, keyUp);
        int recovery = SpellData.catalog().find(Spell.LIGHTNING).recoveryTicks();
        h.runAfterDelay(holdTicks + recovery - 1, () -> {
            PlayerChants.start(caster);
            h.assertTrue(!PlayerChants.active(caster), "Lightning recovered before the last tick");
        });
        h.runAfterDelay(holdTicks + recovery, () -> {
            try {
                PlayerChants.start(caster);
                h.assertTrue(PlayerChants.active(caster), "Lightning did not become castable after recovery");
                PlayerChants.interrupt(caster);
                // The first cloud may still be raining. Both clouds sit far above the player's Y.
                level.getEntitiesOfClass(CumulonimbusEntity.class, cloudColumn(caster),
                        c -> caster.getUUID().equals(c.owner())).forEach(Entity::discard);
                h.assertTrue(level.getEntitiesOfClass(CumulonimbusEntity.class, cloudColumn(caster),
                        c -> caster.getUUID().equals(c.owner()) && !c.isRemoved()).isEmpty(),
                        "Lightning release fixture left its clouds in the next test");
                h.succeed();
            } finally {
                release.run();
                level.removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
            }
        });
    }
}
