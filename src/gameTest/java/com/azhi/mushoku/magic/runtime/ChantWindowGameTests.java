package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Mode;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import static com.azhi.mushoku.magic.core.Spell.School.*;
import static com.azhi.mushoku.magic.runtime.PlayerChants.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class ChantWindowGameTests {
    private static final int GOAL = (int) ChantMastery.THRESHOLD;
    private static final ChantMastery OPEN = new ChantMastery(GOAL, 0, 0);
    private static final ChantMastery SHORT = new ChantMastery(GOAL, GOAL, 0);
    private static final ChantMastery SILENT = new ChantMastery(GOAL, GOAL, GOAL);
    private static final BlockPos FOOT = new BlockPos(7, 3, 7);

    private static ServerPlayer caster(GameTestHelper h, String id, ChantMastery mastery) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "WindowCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FOOT)));
        var catalog = SpellData.catalog();
        var spell = catalog.find(id);
        p.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(spell, catalog).withMastery(spell.school(), mastery));
        return p;
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) tick(new PlayerTickEvent.Post(p));
    }

    private static void settled(GameTestHelper h, ServerPlayer p, int mana, ChantMastery expected) {
        var progress = PlayerSpells.current(p);
        var spell = SpellData.catalog().find(progress.selected());
        h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == mana && progress.mastery(spell.school()).equals(expected),
                "Unexpected charge or progress for " + spell.id() + " " + progress.mastery(spell.school()));
    }

    /** Refill mana and retry the actual spell, since every other ID has its own timer. */
    private static void recovery(GameTestHelper h, ServerPlayer p, int cd) {
        PlayerMana.fill(p);
        h.runAfterDelay(cd - 1, () -> {
            start(p);
            h.assertTrue(!active(p), "Recovered before " + cd + " ticks");
        });
        h.runAfterDelay(cd, () -> {
            start(p);
            h.assertTrue(active(p), "Recovery exceeded " + cd + " ticks");
            interrupt(p, false);
        });
    }

    @GameTest(template = "gametest_empty")
    public static void networkSnapshotsRoundTripIntentAndTiming(GameTestHelper h) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            for (boolean release : List.of(true, false)) {
                var packet = new ChantPackets.Interrupt(release);
                ChantPackets.Interrupt.CODEC.encode(buf, packet);
                h.assertTrue(packet.equals(ChantPackets.Interrupt.CODEC.decode(buf)) && !buf.isReadable(), "Release state");
            }
            for (var mastery : List.of(ChantMastery.EMPTY, OPEN, SHORT, SILENT)) {
                var plan = ChantPlan.forCaster(Spell.Rank.KING, mastery);
                var packet = new ChantPackets.State(11, ChantPackets.Phase.CHANTING,
                        ResourceLocation.parse(Spell.LIGHTNING), ResourceLocation.parse(Spell.LIGHTNING_EFFECT),
                        plan.start(plan.automatic()), 4, plan);
                ChantPackets.State.CODEC.encode(buf, packet);
                h.assertTrue(packet.equals(ChantPackets.State.CODEC.decode(buf)) && !buf.isReadable(), "Chant plan");
            }
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void allShippedSpellsUseTheSpeccedFullTiming(GameTestHelper h) {
        for (String id : List.of(Spell.WATER, Spell.BURNING_PLACE, Spell.FLAME_SLICE, Spell.FIREBALL,
                Spell.EX_FLAME, Spell.DEEP_MIST, Spell.LANCE, Spell.PILLAR,
                Spell.FORTRESS, Spell.HEDGEHOG, Spell.BLIZZARD, Spell.STORM, Spell.LIGHTNING, Spell.EXODUS)) {
            var spell = SpellData.catalog().find(id);
            h.assertTrue(ChantMode.FULL.timing(spell).equals(ChantMode.FULL.timing(spell.rank())),
                    "Wrong full chant or cooldown in spell data: " + id);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void missedLockedAndCancelledWindowsNeverLaunch(GameTestHelper h) {
        var p = caster(h, Spell.WATER, new ChantMastery(GOAL - 1, 0, 0));
        start(p);
        advance(p, 5);
        interrupt(p, true);
        settled(h, p, 100, new ChantMastery(GOAL - 1, 0, 0));
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(WATER, OPEN));
        for (int elapsed : new int[]{4, 5, 9, 10, 39, 45, 99}) {
            start(p);
            advance(p, elapsed);
            h.assertTrue(active(p), "Lost the full chant at " + elapsed);
            interrupt(p, true);
            settled(h, p, 100, OPEN);
        }
        List<Runnable> cancellations = List.of(() -> interrupt(p, false),
                () -> death(new LivingDeathEvent(p, p.damageSources().generic())),
                () -> logout(new PlayerEvent.PlayerLoggedOutEvent(p)),
                () -> dimensionChanged(new PlayerEvent.PlayerChangedDimensionEvent(p, Level.OVERWORLD, Level.NETHER)));
        for (var cancel : cancellations) {
            start(p);
            advance(p, 40);
            h.assertTrue(active(p), "Missed release imposed recovery");
            cancel.run();
            interrupt(p, true);
            settled(h, p, 100, OPEN);
        }
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(WATER, SHORT));
        for (int elapsed : new int[]{4, 10}) {
            start(p);
            advance(p, elapsed);
            interrupt(p, true);
            settled(h, p, 100, SHORT);
        }
        start(p);
        advance(p, 9);
        PlayerMana.set(p, 0);
        interrupt(p, true);
        settled(h, p, 0, SHORT);
        h.assertTrue(h.getLevel().getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(3)).isEmpty(),
                "Failed cast still launched");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void unlockedReleaseTrainsItsOwnStageAndDeterminesCooldown(GameTestHelper h) {
        for (int elapsed : new int[]{5, 9, 40, 44}) {
            boolean silent = elapsed <= 9;
            var p = caster(h, Spell.WATER, silent ? SHORT : OPEN);
            start(p);
            advance(p, elapsed);
            interrupt(p, true);
            interrupt(p, true);
            advance(p, 100);
            settled(h, p, 96, silent ? new ChantMastery(GOAL, GOAL, 1) : new ChantMastery(GOAL, 1, 0));
            var shots = h.getLevel().getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(3));
            h.assertTrue(shots.size() == 1 && shots.getFirst().getOwner() == p, "Window at " + elapsed + " misfired");
            shots.forEach(Entity::discard);
            recovery(h, p, silent ? 10 : 4);
        }
        h.runAfterDelay(11, h::succeed);
    }

    private static void autoBall(GameTestHelper h, ServerPlayer p, int ticks) {
        start(p);
        advance(p, ticks - 1);
        h.assertTrue(active(p), "Water ball unavailable or launched too early");
        advance(p, 1);
        h.assertTrue(!active(p), "Water ball did not launch at " + ticks);
        h.getLevel().getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(3),
                shot -> shot.getOwner() == p).forEach(Entity::discard);
    }

    private static void releaseAfter(GameTestHelper h, ServerPlayer p, int ticks) {
        start(p);
        advance(p, ticks);
        h.assertTrue(active(p), "Expected an active chant before release at " + ticks);
        interrupt(p, true);
    }

    @GameTest(template = "gametest_fortress")
    public static void fullCastAfterFirstShorteningOnlyTrainsFull(GameTestHelper h) {
        var before = new ChantMastery(GOAL, 1, 0);
        var p = caster(h, Spell.WATER, before);
        releaseAfter(h, p, 45);
        settled(h, p, 100, before);
        autoBall(h, p, 100);
        settled(h, p, 96, new ChantMastery(GOAL + 1, 1, 0));
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void shortenedCastAfterFirstSilentCastOnlyTrainsShortening(GameTestHelper h) {
        var before = new ChantMastery(GOAL, GOAL, 1);
        var p = caster(h, Spell.WATER, before);
        releaseAfter(h, p, 10);
        settled(h, p, 100, before);
        autoBall(h, p, 40);
        settled(h, p, 96, new ChantMastery(GOAL, GOAL + 1, 1));
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", batch = "chant_training", timeoutTicks = 14 * GOAL + 45)
    public static void trainBothStagesWithoutEditingMasteryBetweenCasts(GameTestHelper h) {
        var p = caster(h, Spell.WATER, ChantMastery.EMPTY);
        // One mist replaces the first silent ball. One final automatic ball proves mastery.
        int ball = 4, mistCost = 15;
        PlayerMana.setCap(p, 3 * GOAL * ball + mistCost);
        PlayerMana.fill(p);
        for (int i = 0; i < GOAL - 1; i++) autoBall(h, p, 100);
        releaseAfter(h, p, 40);
        settled(h, p, (2 * GOAL + 1) * ball + mistCost, new ChantMastery(GOAL - 1, 0, 0));
        autoBall(h, p, 100);
        settled(h, p, 2 * GOAL * ball + mistCost, OPEN);

        // Release every water ball in the shortened window, allowing 4 ticks for recovery.
        releaseAfter(h, p, 40);
        settled(h, p, (2 * GOAL - 1) * ball + mistCost, new ChantMastery(GOAL, 1, 0));
        for (int i = 1; i < GOAL - 1; i++) h.runAfterDelay(i * 4, () -> releaseAfter(h, p, 40));
        h.runAfterDelay((GOAL - 1) * 4, () -> {
            releaseAfter(h, p, 5);
            settled(h, p, (GOAL + 1) * ball + mistCost, new ChantMastery(GOAL, GOAL - 1, 0));
            releaseAfter(h, p, 40);
            settled(h, p, GOAL * ball + mistCost, SHORT);
            SpellCommands.grant(p, SpellData.catalog().find(Spell.DEEP_MIST));
            PlayerSpells.editBar(p, ResourceLocation.parse(Spell.DEEP_MIST), true);
            PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.DEEP_MIST)));
            releaseAfter(h, p, 6);
            settled(h, p, GOAL * ball, new ChantMastery(GOAL, GOAL, 1));
            PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.WATER)));
        });
        // After the last shortened recovery, silent balls need 10 ticks each, independent of mist.
        int nextBall = GOAL * 4;
        for (int i = 0; i < GOAL - 1; i++) h.runAfterDelay(nextBall + i * 10, () -> releaseAfter(h, p, 5));
        h.runAfterDelay(nextBall + (GOAL - 1) * 10, () -> {
            settled(h, p, ball, SILENT);
            autoBall(h, p, 5);
            settled(h, p, 0, new ChantMastery(GOAL, GOAL, GOAL + 1));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "chant_elems")
    public static void masteryReplacesSlowerAutomaticCastsAcrossEffects(GameTestHelper h) {
        var fire = caster(h, Spell.BURNING_PLACE, SHORT);
        start(fire);
        advance(fire, 39);
        h.assertTrue(active(fire) && BurningPlace.current(fire).isEmpty(), "Early ring");
        advance(fire, 1);
        h.assertTrue(!active(fire), "Shortened ring did not fire at 40 ticks");
        advance(fire, 100);
        settled(h, fire, 95, new ChantMastery(GOAL, GOAL + 1, 0));
        h.assertTrue(BurningPlace.current(fire).size() == 1 && PlayerSpells.current(fire).practice(WATER) == 0,
                "Short fire did not ignite or affected water");
        BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(fire));
        recovery(h, fire, 4);

        var mist = caster(h, Spell.DEEP_MIST, SILENT);
        start(mist);
        advance(mist, 5);
        h.assertTrue(active(mist) && DeepMistField.current(mist).isEmpty(), "Early mist");
        advance(mist, 1);
        settled(h, mist, 85, new ChantMastery(GOAL, GOAL, GOAL + 1));
        h.assertTrue(DeepMistField.current(mist).size() == 1, "Silent mist missing");
        recovery(h, mist, 20);

        var ice = caster(h, Spell.BLIZZARD, SHORT);
        var pig = h.spawn(EntityType.PIG, FOOT.south(2));
        pig.setNoGravity(true);
        pig.setNoAi(true);
        start(ice);
        advance(ice, 8);
        interrupt(ice, true);
        settled(h, ice, 75, new ChantMastery(GOAL, GOAL, 1));
        recovery(h, ice, 40);
        h.runAfterDelay(41, () -> {
            h.assertTrue(!pig.isAlive(), "Early silent blizzard produced no damage");
            h.succeed();
        });
    }

    private static void floor(GameTestHelper h) {
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++)
            h.setBlock(FOOT.offset(x, -1, z), Blocks.GRASS_BLOCK);
    }

    @GameTest(template = "gametest_fortress", batch = "chant_storm", timeoutTicks = 220)
    public static void cloudActivationUsesActualModeAndLightningWaitsForKeyUp(GameTestHelper h) {
        checkCloud(h, Spell.STORM, OPEN, 400, false, 60);
        checkCloud(h, Spell.STORM, OPEN, 164, true, 40);
        checkCloud(h, Spell.STORM, SILENT, 10, false, 100);
        checkCloud(h, Spell.LIGHTNING, OPEN, 240, true, 80);
        checkCloud(h, Spell.LIGHTNING, SILENT, 14, false, 200);
        h.runAfterDelay(201, h::succeed);
    }

    private static void checkCloud(GameTestHelper h, String id, ChantMastery mastery, int ticks, boolean early, int cd) {
        var p = caster(h, id, mastery);
        p.setXRot(90);
        start(p);
        var column = new AABB(p.blockPosition()).inflate(4, 384, 4);
        var clouds = h.getLevel().getEntitiesOfClass(CumulonimbusEntity.class, column, c -> c.owner().equals(p.getUUID()));
        h.assertTrue(clouds.size() == 1, "Cloud not locked on start");
        var cloud = clouds.getFirst();
        advance(p, ticks - 1);
        h.assertTrue(active(p) && !cloud.active() && p.getData(PlayerMana.MANA) == 100, "Early storm");
        advance(p, 1);
        if (early) interrupt(p, true);
        h.assertTrue(cloud.active() && !cloud.cancelled(), "Failed to activate locked cloud");
        cloud.discard();
        if (id.equals(Spell.LIGHTNING) && !early) {
            advance(p, 10);
            h.assertTrue(active(p), "Expiry of a completed cloud started cooldown before release");
            interrupt(p, true);
        }
        var expected = early ? new ChantMastery(GOAL, 1, 0)
                : mastery.equals(SILENT) ? new ChantMastery(GOAL, GOAL, GOAL + 1) : new ChantMastery(GOAL + 1, 0, 0);
        settled(h, p, id.equals(Spell.STORM) ? 37 : 20, expected);
        recovery(h, p, cd);
    }

    @GameTest(template = "gametest_fortress")
    public static void releasedLanceSettlesOnlyOnLandingAndCannotChargeTwice(GameTestHelper h) {
        floor(h);
        var p = caster(h, Spell.LANCE, SHORT);
        start(p);
        advance(p, 6);
        interrupt(p, true);
        advance(p, 19);
        h.assertTrue(!active(p) && busy(p) && p.getData(PlayerMana.MANA) == 85
                && PlayerSpells.current(p).mastery(EARTH).equals(SHORT), "Paid lance must still be moving");
        advance(p, 41);
        settled(h, p, 85, new ChantMastery(GOAL, GOAL, 1));
        h.assertTrue(h.getBlockState(FOOT.above(3)).is(Blocks.PACKED_MUD) && h.getBlockState(FOOT.above(4)).isAir(),
                "Started a second lance section on key-up");
        recovery(h, p, 20);
        h.runAfterDelay(21, h::succeed);
    }

    @GameTest(template = "gametest_fortress")
    public static void twoReleasedLancesCanFinishAtDifferentFeet(GameTestHelper h) {
        floor(h);
        var p = caster(h, Spell.LANCE, SHORT);
        start(p);
        advance(p, 60);
        interrupt(p, true);
        var other = FOOT.east(4);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(other)));
        h.runAfterDelay(10, () -> {
            advance(p, 10);
            start(p);
            advance(p, 6);
            interrupt(p, true);
            h.assertTrue(p.getData(PlayerMana.MANA) == 70 && !active(p) && busy(p), "Second stroke refused");
            advance(p, 4);
            h.assertTrue(h.getBlockState(FOOT.above(3)).is(Blocks.PACKED_MUD) && h.getBlockState(other).isAir()
                    && PlayerSpells.current(p).mastery(EARTH).equals(new ChantMastery(GOAL, GOAL + 1, 0)),
                    "The second lance replaced the first landing or settled too early");
            advance(p, 16);
            h.assertTrue(h.getBlockState(other.above(3)).is(Blocks.PACKED_MUD), "Second lance did not land");
            settled(h, p, 70, new ChantMastery(GOAL, GOAL + 1, 1));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void blockedOrCancelledFirstLanceSectionRefundsWithoutPractice(GameTestHelper h) {
        floor(h);
        for (var release : List.of(true, false)) {
            var p = caster(h, Spell.LANCE, SHORT);
            start(p);
            advance(p, release ? 6 : 60);
            interrupt(p, release);
            if (release) h.setBlock(FOOT.above(), Blocks.STONE);
            advance(p, 21);
            settled(h, p, 100, SHORT);
            h.assertTrue(h.getLevel().noCollision(new AABB(h.absolutePos(FOOT))), "Lingering lance collision");
            h.setBlock(FOOT.above(), Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void silentFortressLiftsExistingOccupants(GameTestHelper h) {
        fortressRider(h, Mode.WALL, SILENT, 0);
    }

    @GameTest(template = "gametest_fortress")
    public static void silentFortressWindowLiftsExistingOccupants(GameTestHelper h) {
        fortressRider(h, Mode.WALL, SHORT, 0);
    }

    @GameTest(template = "gametest_fortress")
    public static void silentFortressMustNotLiftThroughCeiling(GameTestHelper h) {
        fortressRider(h, Mode.WALL, SILENT, 5);
    }

    @GameTest(template = "gametest_fortress")
    public static void silentDomeLiftsExistingOccupants(GameTestHelper h) {
        fortressRider(h, Mode.FORTRESS, SILENT, 0);
    }

    @GameTest(template = "gametest_fortress")
    public static void silentDomeWindowLiftsExistingOccupants(GameTestHelper h) {
        fortressRider(h, Mode.FORTRESS, SHORT, 0);
    }

    @GameTest(template = "gametest_fortress")
    public static void silentDomeWindowMustNotLiftThroughCeiling(GameTestHelper h) {
        // The destination is free, but a single-tick catch-up must not cross the stone.
        fortressRider(h, Mode.FORTRESS, SHORT, 3);
    }

    private static void fortressRider(GameTestHelper h, Mode mode, ChantMastery mastery, int ceiling) {
        floor(h);
        var p = caster(h, Spell.FORTRESS, mastery);
        p.setYRot(0);
        var base = FOOT.south(4);
        var foot = h.absolutePos(base);
        var pig = h.spawn(EntityType.PIG, base);
        pig.setPos(Vec3.atBottomCenterOf(foot));
        pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        if (mode == Mode.FORTRESS && mastery == SILENT) pig.setNoAi(true);
        pig.setNoGravity(true);
        if (ceiling > 0) h.setBlock(base.above(ceiling), Blocks.STONE);
        start(p, mode);
        // Real server ticks matter: the piston movement budget resets once per world tick.
        for (int tick = 1; tick <= 8; tick++) {
            int age = tick;
            h.runAfterDelay(tick, () -> {
                advance(p, 1);
                if (age == 8 && mastery == SHORT) interrupt(p, true);
                if (ceiling == 0) h.assertTrue(h.getLevel().noCollision(pig, pig.getBoundingBox()),
                        "Rising wall passed through rider at tick " + age + ", lift " + (pig.getY() - foot.getY()));
                else h.assertTrue(pig.getBoundingBox().maxY <= foot.getY() + ceiling, "Crossed ceiling at " + age);
                if (age != 8) {
                    h.assertTrue(active(p) && h.getBlockState(base).isAir()
                            && !h.getLevel().noCollision(new AABB(foot)), "Missing moving wall at " + age);
                    return;
                }
                if (ceiling > 0) {
                    settled(h, p, 100, mastery);
                    h.assertTrue(h.getBlockState(base).isAir() && h.getBlockState(base.above(ceiling)).is(Blocks.STONE)
                            && pig.isAlive() && h.getLevel().noCollision(pig, pig.getBoundingBox()), "Trapped rider");
                } else {
                    h.assertTrue(!h.getBlockState(base.above(4)).isAir() && pig.getY() >= foot.getY() + 5
                            && pig.isAlive(), "Rider missed finished wall");
                    settled(h, p, 68, mastery == SHORT ? new ChantMastery(GOAL, GOAL, 1) : new ChantMastery(GOAL, GOAL, GOAL + 1));
                }
                h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void silentWindowCancellationAndDeniedPlacementClearEveryPlate(GameTestHelper h) {
        floor(h);
        var p = caster(h, Spell.FORTRESS, SHORT);
        p.setYRot(0);
        int[] attempts = {0};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
            if (event.getEntity() == p) {
                attempts[0]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            for (var mode : Mode.values()) {
                for (var release : List.of(false, true)) {
                    int before = attempts[0];
                    start(p, mode);
                    advance(p, 8);
                    interrupt(p, release);
                    settled(h, p, 100, SHORT);
                    h.assertTrue(attempts[0] == before + (release ? 1 : 0), "Incorrect placement attempt");
                    var origin = mode == Mode.WALL ? FOOT.south(FortressPlan.WALL_DISTANCE) : FOOT;
                    for (var c : FortressPlan.columns(mode)) {
                        for (int y = c.bottom(); y < c.top(); y++) {
                            var pos = origin.south(c.z()).west(c.x()).above(y);
                            h.assertTrue(h.getBlockState(pos).isAir() && h.getLevel().noCollision(new AABB(h.absolutePos(pos))),
                                    "Left a block or a collision at " + pos);
                        }
                    }
                }
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void silentFortressRechecksPlacementAfterTemporaryCollision(GameTestHelper h) {
        floor(h);
        var p = caster(h, Spell.FORTRESS, SILENT);
        p.setYRot(0);
        var base = FOOT.south(4);
        start(p);
        advance(p, 7);
        h.assertTrue(active(p) && h.getBlockState(base).isAir()
                && !h.getLevel().noCollision(new AABB(h.absolutePos(base))), "Missing moving wall");
        h.setBlock(base.above(2), Blocks.STONE);
        advance(p, 1);
        settled(h, p, 100, SILENT);
        h.assertTrue(h.getLevel().noCollision(new AABB(h.absolutePos(base))), "Blocked wall not cleared");
        h.setBlock(base.above(2), Blocks.AIR);
        start(p);
        advance(p, 8);
        settled(h, p, 68, new ChantMastery(GOAL, GOAL, GOAL + 1));
        h.assertTrue(!h.getBlockState(base.above(4)).isAir(), "Silent wall not placed");
        recovery(h, p, 40);
        h.runAfterDelay(41, h::succeed);
    }
}
