package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.storm.Bolt;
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
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Slice 2c L3. Every storm test runs in its own batch: a 32-block storm would strike neighbouring tests. */
@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class CumulonimbusGameTests {
    private static final ResourceKey<DamageType> WATER = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.parse("mushoku_tensei_reborn:water"));
    private static final int RADIUS = (int) StormParams.DEFAULT.radius() + 2;

    /**
     * GameTests run concurrently on one grid, so each storm test gets its own site far from the grid (and from
     * the other storm sites) where a 32-block storm cannot reach another test.
     */
    private static Vec3 site(GameTestHelper h, int slot) {
        return h.absoluteVec(new Vec3(1.5, 1, 1.5)).add(3000 + 400 * slot, 0, 0);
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

    /** Bolts of the plan far enough apart that each one's effects can be told apart. */
    private static List<Bolt> spread(List<Bolt> bolts, int count, double gap) {
        var picked = new ArrayList<Bolt>();
        for (var bolt : bolts) {
            if (bolt.kind() != Bolt.Kind.FLURRY && bolt.kind() != Bolt.Kind.WAVE) continue;
            if (bolt.distance() > 26) continue;
            if (picked.stream().allMatch(b -> Math.hypot(b.dx() - bolt.dx(), b.dz() - bolt.dz()) > gap)
                    && picked.stream().noneMatch(b -> Math.abs(b.tick() - bolt.tick()) < 4)) picked.add(bolt);
            if (picked.size() == count) break;
        }
        return picked;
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
        var bolts = storm.plan().bolts();
        var stage = spread(bolts, 5, 9);
        h.assertTrue(stage.size() == 5, "Plan lacks five separate early bolts");
        Vec3 golemAt = Vec3.atBottomCenterOf(storm.foot(stage.get(0)));
        var golem = spawn(level, EntityType.IRON_GOLEM, golemAt);
        // 2.5 blocks out: inside vanilla lightning's reach (3), outside the spell's 1.5.
        var creeper = spawn(level, EntityType.CREEPER, Vec3.atBottomCenterOf(storm.foot(stage.get(1))).add(2.5, 0, 0));
        Vec3 pigAt = Vec3.atBottomCenterOf(storm.foot(stage.get(2))).add(2.5, 0, 0);
        spawn(level, EntityType.PIG, pigAt);
        Vec3 villagerAt = Vec3.atBottomCenterOf(storm.foot(stage.get(3))).add(2.5, 0, 0);
        spawn(level, EntityType.VILLAGER, villagerAt);
        Vec3 casterAt = Vec3.atBottomCenterOf(storm.foot(stage.get(4)));
        caster.teleportTo(level, casterAt.x, casterAt.y, casterAt.z, 0, 0);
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
        h.runAtTickTime(start + stage.get(0).tick() + CumulonimbusEntity.DAMAGE_DELAY + 2, () -> {
            var source = golem.getLastDamageSource();
            h.assertTrue(source != null && source.is(WATER) && source.getEntity() == caster, "Golem not hit by water damage from the caster: " + source);
            h.assertTrue(golem.getHealth() <= golem.getMaxHealth() - 20 + 0.01 && golem.getHealth() >= golem.getMaxHealth() - 22,
                    "Bolt total damage was not 20: " + golem.getHealth());
        });
        h.runAtTickTime(start + stage.get(1).tick() + 4, () -> h.assertTrue(creeper.isPowered(), "Creeper not charged"));
        h.runAtTickTime(start + stage.get(2).tick() + 4, () -> h.assertTrue(
                !level.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(pigAt)).inflate(2), m -> m.getType() == EntityType.ZOMBIFIED_PIGLIN).isEmpty(),
                "Pig did not become a zombified piglin"));
        h.runAtTickTime(start + stage.get(3).tick() + 4, () -> h.assertTrue(
                !level.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(villagerAt)).inflate(2), m -> m.getType() == EntityType.WITCH).isEmpty(),
                "Villager did not become a witch"));
        var probe = EntityType.LIGHTNING_BOLT.create(level);
        probe.addTag(CumulonimbusEntity.BOLT_TAG);
        probe.setCause(caster);
        var struck = new net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent(caster, probe);
        CumulonimbusEntity.spareCaster(struck);
        var bystander = new net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent(golem, probe);
        CumulonimbusEntity.spareCaster(bystander);
        h.assertTrue(struck.isCanceled() && !bystander.isCanceled(), "Caster exemption is wrong");
        h.runAtTickTime(start + stage.get(4).tick() + 4, () -> h.assertTrue(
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

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_dimensions")
    public static void netherAndEndBothSummon(GameTestHelper h) {
        var server = h.getLevel().getServer();
        for (var key : List.of(Level.NETHER, Level.END)) {
            var level = server.getLevel(key);
            h.assertTrue(level != null, "Missing dimension " + key);
            var caster = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "StormDim"));
            caster.setPos(0.5, 70, 0.5);
            var storm = CumulonimbusEntity.summon(caster, new Vec3(0.5, 70, 0.5), 7);
            h.assertTrue(storm != null && storm.top() <= level.getMaxBuildHeight() - 4 && storm.base() > storm.ground(),
                    "Bad cloud in " + key.location());
            storm.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "cumulonimbus_replace", timeoutTicks = 600)
    public static void aNewCloudReplacesTheCastersOldOne(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        boolean fireTick = level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, server);
        Vec3 first = site(h, 2);
        Vec3 second = first.add(90, 0, 0);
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
        reader.setXRot(60);
        PlayerChants.start(reader);
        h.assertTrue(PlayerChants.active(reader), "Chant did not start");
        for (int i = 0; i < 399; i++) PlayerChants.tick(new PlayerTickEvent.Post(reader));
        h.assertTrue(PlayerChants.active(reader) && reader.getData(PlayerMana.MANA) == 100, "Finished before 400 ticks");
        PlayerChants.tick(new PlayerTickEvent.Post(reader));
        var clouds = h.getLevel().getEntitiesOfClass(CumulonimbusEntity.class, new AABB(reader.blockPosition()).inflate(80, 128, 80));
        h.assertTrue(clouds.size() == 1, "Expected one cloud, found " + clouds.size());
        h.assertTrue(reader.getData(PlayerMana.MANA) == 20, "Mana after the cast: " + reader.getData(PlayerMana.MANA));
        h.assertTrue(PlayerSpells.current(reader).practice(Spell.School.WATER) == 101, "Practice not recorded once");
        clouds.forEach(Entity::discard);
        release.run();
        h.succeed();
    }
}
