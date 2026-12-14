package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Slice 2d L3. Every storm test runs in its own batch: a 128-block strike radius would strike neighbouring tests. */
@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class CumulonimbusGameTests {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.parse("mushoku_tensei_reborn:water"));
    private static final int RADIUS = (int) StormParams.DEFAULT.targetRadius() + 2;

    /**
     * GameTests run concurrently on one grid, so each storm test gets its own site far from the grid (and from
     * the other storm sites) where a 128-block strike radius cannot reach another test.
     */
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

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_rules", timeoutTicks = 900)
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
        Vec3 golemAt = Vec3.atBottomCenterOf(storm.foot(first));
        var golem = spawn(level, EntityType.IRON_GOLEM, golemAt);
        // The golem is closest to the seed. Its neighbours are inside vanilla reach but outside water damage.
        var creeper = spawn(level, EntityType.CREEPER, golemAt.add(2.5, 0, 0));
        Vec3 pigAt = golemAt.add(-2.5, 0, 0);
        spawn(level, EntityType.PIG, pigAt);
        Vec3 villagerAt = golemAt.add(0, 0, 2.5);
        spawn(level, EntityType.VILLAGER, villagerAt);
        var before = snapshot(level, BlockPos.containing(target.x, storm.ground(), target.z));

        // Every scheduled tick brings exactly its bolts as tagged vanilla lightning caused by the caster.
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
            h.assertTrue(golem.getHealth() <= golem.getMaxHealth() - 40 + 0.01 && golem.getHealth() >= golem.getMaxHealth() - 42,
                    "Bolt total damage was not 40: " + golem.getHealth());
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
                h.assertTrue(total == 61, "Expected 61 vanilla bolts, saw " + total + " " + perTick);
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

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_fire", timeoutTicks = 300)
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
                var foot = storm.foot(first);
                String states = " states=" + level.getBlockState(foot) + "/" + level.getBlockState(foot.below())
                        + " fireState=" + net.minecraft.world.level.block.BaseFireBlock.getState(level, foot)
                        + " survive=" + net.minecraft.world.level.block.BaseFireBlock.getState(level, foot).canSurvive(level, foot)
                        + " difficulty=" + level.getDifficulty() + " rule=" + level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
                h.assertTrue(!bolts.isEmpty() || storm.ageTicks() < first.tick(), "No lightning; storm age " + storm.ageTicks()
                        + " removed=" + storm.isRemoved() + " foot=" + storm.foot(first) + " loaded=" + level.isLoaded(storm.foot(first)));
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

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_dimensions", timeoutTicks = 220)
    public static void netherAndEndBothSummon(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var clouds = new ArrayList<CumulonimbusEntity>();
        var releases = new ArrayList<Runnable>();
        for (var key : List.of(Level.NETHER, Level.END)) {
            var level = server.getLevel(key);
            h.assertTrue(level != null, "Missing dimension " + key);
            var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormDim"));
            caster.setPos(0.5, 70, 0.5);
            if (level.setChunkForced(0, 0, true)) releases.add(() -> level.setChunkForced(0, 0, false));
            var storm = CumulonimbusEntity.summon(caster, new Vec3(0.5, 70, 0.5), 7);
            h.assertTrue(storm != null && storm.top() <= level.getMaxBuildHeight() - 4 && storm.base() > storm.ground(),
                    "Bad cloud in " + key.location());
            clouds.add(storm);
            var first = storm.plan().bolts().getFirst();
            int x = (int) Math.floor(storm.getX() + first.dx()) >> 4;
            int z = (int) Math.floor(storm.getZ() + first.dz()) >> 4;
            if (level.setChunkForced(x, z, true)) releases.add(() -> level.setChunkForced(x, z, false));
        }
        h.runAtTickTime(h.getTick() + 106, () -> {
            try {
                for (var storm : clouds) {
                    h.assertTrue(storm.strikes().size() == 1 && storm.strikes().getFirst().foot().equals(storm.foot(storm.plan().bolts().getFirst())),
                            "First lightning missed the dimension surface in " + storm.level().dimension());
                }
                h.succeed();
            } finally {
                clouds.forEach(Entity::discard);
                releases.forEach(Runnable::run);
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_replace", timeoutTicks = 600)
    public static void aNewCloudReplacesTheCastersOldOne(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        boolean fireTick = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, server);
        Vec3 first = site(h, 2);
        Vec3 second = first.add(320, 0, 0);
        var releaseFirst = forceLoad(level, first);
        var releaseSecond = forceLoad(level, second);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormTwice"));
        var old = CumulonimbusEntity.summon(caster, first, 11);
        Set<UUID> oldArea = new HashSet<>(), newArea = new HashSet<>();
        int start = (int) h.getTick();
        int[] replacedAt = {-1};
        CumulonimbusEntity[] fresh = {null};
        h.onEachTick(() -> {
            if (replacedAt[0] < 0 || h.getTick() <= replacedAt[0] + 1) return;
            for (var bolt : level.getEntitiesOfClass(LightningBolt.class, new AABB(BlockPos.containing(first)).inflate(RADIUS, 64, RADIUS),
                    b -> b.getTags().contains(CumulonimbusEntity.BOLT_TAG) && b.tickCount <= 1)) oldArea.add(bolt.getUUID());
            for (var bolt : level.getEntitiesOfClass(LightningBolt.class, new AABB(BlockPos.containing(second)).inflate(RADIUS, 64, RADIUS),
                    b -> b.getTags().contains(CumulonimbusEntity.BOLT_TAG))) newArea.add(bolt.getUUID());
        });
        h.runAtTickTime(start + 150, () -> {
            fresh[0] = CumulonimbusEntity.summon(caster, second, 12);
            h.assertTrue(old.retiredAt() == 150 || old.retiredAt() == 149 || old.retiredAt() == 151, "Old cloud not retired: " + old.retiredAt());
            replacedAt[0] = (int) h.getTick();
        });
        h.runAtTickTime(start + 150 + old.plan().retireTicks() + 3, () ->
                h.assertTrue(old.isRemoved() && !fresh[0].isRemoved(), "Old cloud lingered or new one vanished"));
        h.runAtTickTime(start + 150 + 320, () -> {
            try {
                h.assertTrue(oldArea.isEmpty(), "Replaced cloud kept striking: " + oldArea.size());
                h.assertTrue(newArea.size() >= 12, "New cloud did not strike: " + newArea.size());
                h.succeed();
            } finally {
                fresh[0].discard();
                level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(fireTick, server);
                releaseFirst.run();
                releaseSecond.run();
            }
        });
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_learn", timeoutTicks = 600)
    public static void learnAtOneHundredThenCastFromTheTextbook(GameTestHelper h) {
        var reader = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "StormLearner"));
        Vec3 at = site(h, 3);
        var release = forceLoad(h.getLevel(), at);
        reader.setPos(at.x, h.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                (int) Math.floor(at.x), (int) Math.floor(at.z)), at.z);
        reader.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WATER_BOOK.toStack());
        var storm = ResourceLocation.parse(Spell.STORM);
        reader.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.WATER,
                new SpellProgress.Practice(Spell.School.WATER, 99)), Spell.WATER));
        h.assertTrue(PlayerSpells.learnFromBook(reader, InteractionHand.MAIN_HAND, storm) == SpellUiPackets.Outcome.INSUFFICIENT,
                "Learned with 99 water casts");
        reader.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.WATER,
                new SpellProgress.Practice(Spell.School.WATER, 100)), Spell.WATER));
        h.assertTrue(PlayerSpells.learnFromBook(reader, InteractionHand.MAIN_HAND, storm) == SpellUiPackets.Outcome.LEARNED,
                "Could not learn with 100 water casts");
        var progress = PlayerSpells.current(reader);
        h.assertTrue(progress.title(Spell.School.WATER, SpellData.catalog()).orElseThrow() == Spell.Rank.SAINT, "Title not raised to saint");
        PlayerSpells.select(reader, Optional.of(storm));
        PlayerMana.set(reader, 100);
        reader.setYRot(0);
        reader.setXRot(0);
        var obstacle = BlockPos.containing(reader.getEyePosition()).south(96);
        var original = h.getLevel().getBlockState(obstacle);
        try {
            h.getLevel().setBlockAndUpdate(obstacle, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(CumulonimbusEntity.aim(reader).z == obstacle.getZ(), "Aim passed through a wall at 96 blocks");
        } finally {
            h.getLevel().setBlockAndUpdate(obstacle, original);
        }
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
        h.assertTrue(reader.getData(PlayerMana.MANA) == 20, "Mana after the cast: " + reader.getData(PlayerMana.MANA));
        h.assertTrue(PlayerSpells.current(reader).practice(Spell.School.WATER) == 101, "Practice not recorded once");
        clouds.forEach(Entity::discard);
        release.run();
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "storm2d_cancel", timeoutTicks = 1100)
    public static void releaseNeverStartsTheStorm(GameTestHelper h) {
        var level = h.getLevel();
        Vec3 at = site(h, 4);
        var release = forceLoad(level, at);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormCancel"));
        caster.setPos(at);
        caster.setXRot(80);
        caster.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.STORM,
                new SpellProgress.Practice(Spell.School.WATER, 0)), Spell.STORM));
        PlayerMana.set(caster, 79);
        PlayerChants.start(caster);
        var box = cloudColumn(caster);
        h.assertTrue(!PlayerChants.active(caster) && level.getEntitiesOfClass(CumulonimbusEntity.class, box).isEmpty(), "Rejected cast left a cloud");
        var old = CumulonimbusEntity.summon(caster, at, 99);
        for (int elapsed : new int[]{1, 200, 399, 400}) {
            PlayerMana.set(caster, 100);
            PlayerChants.start(caster);
            h.assertTrue(PlayerChants.active(caster), "Cancel left recovery or blocked next cast");
            if (elapsed == 400) PlayerMana.set(caster, 79);
            for (int tick = 0; tick < elapsed; tick++) PlayerChants.tick(new PlayerTickEvent.Post(caster));
            PlayerChants.interrupt(caster);
            h.assertTrue(old.retiredAt() < 0 && caster.getData(PlayerMana.MANA) == (elapsed == 400 ? 79 : 100), "Cancelled cast charged mana or retired old cloud");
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

    private static AABB vanillaHitBox(BlockPos column) {
        return AABB.ofSize(Vec3.atBottomCenterOf(column).add(0, 3, 0), 6, 12, 6);
    }

    @GameTest(template = "gametest_empty", batch = "storm2d_fallback", timeoutTicks = 650)
    public static void emptyStormKeepsAllSeededColumnsAndCleansCopper(GameTestHelper h) {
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
        var expected = cloud.plan().bolts().stream().map(cloud::foot).toList();
        var center = expected.getLast();
        caster.setPos(Vec3.atBottomCenterOf(center));
        var observed = new HashSet<LightningBolt>();
        h.onEachTick(() -> observed.addAll(level.getEntitiesOfClass(LightningBolt.class,
                new AABB(center).inflate(RADIUS, 64, RADIUS), b -> b.getCause() == caster)));
        var copper = expected.getFirst().below();
        var original = level.getBlockState(copper);
        level.setBlockAndUpdate(copper, net.minecraft.world.level.block.Blocks.OXIDIZED_COPPER.defaultBlockState());
        h.runAtTickTime(h.getTick() + 567, () -> {
            try {
                var strikes = cloud.strikes();
                h.assertTrue(strikes.size() == 61, "Empty sky lost scheduled bolts: " + strikes.size());
                for (var strike : strikes) {
                    var safe = !vanillaHitBox(expected.get(strike.index())).intersects(caster.getBoundingBox());
                    if (safe) h.assertTrue(strike.foot().equals(expected.get(strike.index())), "Safe fallback moved for #" + strike.index());
                }
                h.assertTrue(strikes.stream().noneMatch(strike ->
                                vanillaHitBox(strike.foot()).intersects(caster.getBoundingBox())),
                        "An empty-field bolt struck the caster");
                h.assertTrue(observed.size() == 61 && observed.stream().flatMap(LightningBolt::getHitEntities)
                                .noneMatch(e -> e.getUUID().equals(caster.getUUID())),
                        "Caster appeared in a vanilla bolt's hit list, observed " + observed.size() + " bolts");
                h.assertTrue(strikes.getLast().foot().distSqr(center) == 16,
                        "Finale did not use a nearest safe column: " + strikes.getLast());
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
    public static void edgeTargetMovesButFinaleStaysCentred(GameTestHelper h) {
        var level = h.getLevel();
        var center = site(h, 5);
        var release = forceLoad(level, center);
        var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormEdge"));
        caster.setPos(center);
        var cloud = CumulonimbusEntity.summon(caster, center, 4514);
        var floor = BlockPos.containing(cloud.getX(), cloud.ground(), cloud.getZ());
        var point = Vec3.atBottomCenterOf(floor);
        var mob = spawn(level, EntityType.IRON_GOLEM, point.add(120, 0, 0));
        mob.setInvulnerable(true);
        caster.setPos(point.add(3.5, 0, 0));
        var outside = spawn(level, EntityType.IRON_GOLEM, point.add(91, 0, 91));
        var high = spawn(level, EntityType.BAT, point.add(5, 12, 0));
        high.setNoGravity(true);
        var roof = floor.offset(-16, 3, 0);
        var original = level.getBlockState(roof);
        level.setBlockAndUpdate(roof, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var inside = spawn(level, EntityType.COW, point.add(-16, 0, 0));
        int start = (int) h.getTick();
        h.runAtTickTime(start + 104, () -> {
            h.assertTrue(cloud.strikes().size() == 1 && cloud.strikes().getFirst().foot().equals(floor.offset(120,0,0)), "Single outer target was missed: " + cloud.strikes());
            mob.setPos(point.add(-128, 0, 0));
        });
        h.runAtTickTime(start + 565, () -> {
            try {
                var hits = cloud.strikes();
                h.assertTrue(hits.size() == 61, "Missing strikes: " + hits.size());
                for (int i = 1; i < 60; i++) h.assertTrue(hits.get(i).index() == i && hits.get(i).foot().equals(floor.offset(-128,0,0)), "Wrong target for #" + i + " at " + hits.get(i));
                h.assertTrue(hits.getLast().index() == 60 && hits.getLast().foot().equals(floor),
                        "Finale moved despite a safe centre: " + hits.getLast());
                h.assertTrue(hits.stream().map(StormStrikes.Strike::lightning).distinct().count() == 61, "Duplicate vanilla identity");
                h.succeed();
            } finally {
                for (var entity : List.of(mob, outside, high, inside, cloud)) entity.discard();
                level.setBlockAndUpdate(roof, original);
                release.run();
            }
        });
    }
}
