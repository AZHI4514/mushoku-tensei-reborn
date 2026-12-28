package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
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
import static com.azhi.mushoku.magic.runtime.PlayerChants.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class EarthLanceGameTests {
    private static final BlockPos FOOT = new BlockPos(6, 3, 6);

    private static ServerPlayer prepare(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "LanceCaster"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FOOT)));
        for (int x = -1; x <= 4; x++) for (int z = -1; z <= 4; z++)
            h.setBlock(FOOT.offset(x, -1, z), Blocks.GRASS_BLOCK);
        SpellCommands.grant(p, SpellCommands.resolve(ResourceLocation.parse("earth_lance")));
        return p;
    }

    private static void advance(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) tick(new PlayerTickEvent.Post(p));
    }

    private static void checkColumn(GameTestHelper h, int height) {
        for (int y = 0; y <= height; y++) {
            for (int x = -1; x <= 2; x++) for (int z = -1; z <= 2; z++) {
                var pos = FOOT.offset(x, y, z);
                boolean inside = x >= 0 && x <= 1 && z >= 0 && z <= 1 && y < height;
                h.assertTrue(h.getBlockState(pos).is(inside ? Blocks.DIRT : Blocks.AIR), "Unexpected block at " + pos);
            }
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void lanceDirectoryAndMovingColumnRoundTrip(GameTestHelper h) {
        var p = prepare(h);
        var data = SpellView.of(SpellData.catalog(), PlayerSpells.current(p));
        var entry = data.find(Spell.LANCE).orElseThrow();
        h.assertTrue(entry.school() == Spell.School.EARTH && entry.rank() == Spell.Rank.INTERMEDIATE
                && entry.learned() && entry.mana() == 10 && entry.chantTicks() == 160 && entry.recoveryTicks() == 10,
                "Incorrect Earth Lance details");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            SpellUiPackets.View.CODEC.encode(buf, new SpellUiPackets.View(data));
            h.assertTrue(data.equals(SpellUiPackets.View.CODEC.decode(buf).data()) && !buf.isReadable(), "Spell view");
            for (var phase : ChantPackets.Phase.values()) {
                var rise = new EarthRise(p.level().dimension().location(), UUID.randomUUID(), p.blockPosition().above(6),
                        Direction.EAST, EarthRise.Form.LANCE, 6, LancePlan.COLUMNS, 25, LancePlan.TICKS, phase);
                EarthRise.CODEC.encode(buf, rise);
                h.assertTrue(rise.equals(EarthRise.CODEC.decode(buf)) && !buf.isReadable(), "Lance view");
            }
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void earlyReleaseAndInsufficientManaNeverRaiseEarth(GameTestHelper h) {
        var p = prepare(h);
        start(p);
        advance(p, 159);
        interrupt(p);
        h.assertTrue(!active(p) && p.getData(PlayerMana.MANA) == 100, "Early charge");
        start(p);
        advance(p, 159);
        PlayerMana.set(p, 9);
        advance(p, 1);
        start(p);
        h.assertTrue(!active(p) && p.getData(PlayerMana.MANA) == 9
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0, "Insufficient mana cast");
        checkColumn(h, 0);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void holdingLanceLiftsCasterMobAndLooseItemExactlyOnce(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var from = p.position();
        var pig = h.spawn(EntityType.PIG, FOOT.south());
        var item = EntityType.ITEM.create(level);
        item.setPos(from.add(1, 0, 0));
        level.addFreshEntity(item);
        start(p);
        advance(p, 160);
        h.assertTrue(p.getData(PlayerMana.MANA) == 90, "Missing payment");
        for (int i = 1; i <= 40; i++) {
            advance(p, 1);
            double y = from.y + LancePlan.lift((double) i / LancePlan.TICKS);
            for (var e : List.of(p, pig, item)) {
                h.assertTrue(Math.abs(e.getY() - y) < 1e-5, e.getType() + " at " + e.getY() + " expected " + y + " step " + i);
            }
            h.assertTrue(p.getData(PlayerMana.MANA) == 90, "Held key charged again at step " + i);
            h.assertTrue(PlayerSpells.current(p).practice(Spell.School.EARTH) == (i < LancePlan.TICKS ? 0 : 1),
                    "Wrong practice count at step " + i);
        }
        start(p); // A repeated start without a release cannot begin another chant.
        advance(p, 200);
        checkColumn(h, 2);
        h.assertTrue(active(p) && p.getData(PlayerMana.MANA) == 90
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 1,
                "Held key repeated the cast or started recovery before release");
        pig.discard();
        item.discard();
        // Let more than one full cooldown pass on the world clock before releasing.
        h.runAfterDelay(12, () -> interrupt(p));
        h.runAfterDelay(21, () -> {
            start(p);
            h.assertTrue(!busy(p), "Recovered before ten ticks from release");
        });
        h.runAfterDelay(22, () -> {
            start(p);
            h.assertTrue(active(p), "Press blocked after recovery");
            interrupt(p);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void refillingDuringTheLiftDoesNotRestart(GameTestHelper h) {
        var p = prepare(h);
        PlayerMana.set(p, 10);
        start(p);
        advance(p, 161);
        h.assertTrue(p.getData(PlayerMana.MANA) == 0, "No first charge");
        PlayerMana.fill(p);
        advance(p, 90);
        checkColumn(h, 2);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100, "Restarted when refilled mid-lift");
        interrupt(p);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void holdingMasteredLanceNeverRepeatsAfterLanding(GameTestHelper h) {
        for (var mastery : List.of(new ChantMastery(20, 20, 0), new ChantMastery(20, 20, 20))) {
            var p = prepare(h);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH, mastery));
            var foot = mastery.silent() == 0 ? FOOT : FOOT.east(3);
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(foot)));
            start(p);
            advance(p, mastery.silent() == 0 ? 60 : 6);
            h.assertTrue(p.getData(PlayerMana.MANA) == 90 && h.getBlockState(foot).isAir(), "Wrong automatic timing");
            advance(p, 100);
            h.assertTrue(active(p) && p.getData(PlayerMana.MANA) == 90
                    && PlayerSpells.current(p).practice(Spell.School.EARTH) == mastery.total() + 1
                    && h.getBlockState(foot.above()).is(Blocks.DIRT) && h.getBlockState(foot.above(2)).isAir(),
                    "Automatic lance repeated for " + mastery);
            interrupt(p);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void lanceUnlocksSilentReleaseAfterTwentiethShortenedLanding(GameTestHelper h) {
        var p = prepare(h);
        var before = new ChantMastery(20, 19, 0);
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH, before));
        start(p);
        advance(p, 6);
        interrupt(p);
        h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).mastery(Spell.School.EARTH).equals(before),
                "Silent release unlocked before shortened mastery");
        start(p);
        advance(p, 60);
        interrupt(p);
        advance(p, LancePlan.TICKS);
        checkColumn(h, 2);
        h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == 90
                && PlayerSpells.current(p).mastery(Spell.School.EARTH).equals(new ChantMastery(20, 20, 0)),
                "Shortened release did not train on landing");
        h.runAfterDelay(10, () -> {
            var next = FOOT.east(3);
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(next)));
            start(p);
            advance(p, 6);
            interrupt(p);
            advance(p, LancePlan.TICKS);
            checkColumn(h, 2);
            h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == 80
                    && PlayerSpells.current(p).mastery(Spell.School.EARTH).equals(new ChantMastery(20, 20, 1))
                    && h.getBlockState(next.above()).is(Blocks.DIRT) && h.getBlockState(next.above(2)).isAir(),
                    "New press after recovery did not train one silent cast");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void releaseLandsPaidSectionAndStartsTenTickRecovery(GameTestHelper h) {
        var p = prepare(h);
        start(p);
        advance(p, 162);
        interrupt(p);
        var released = p.level().getGameTime();
        h.assertTrue(!active(p), "Still channeling");
        h.onEachTick(() -> {
            long elapsed = p.level().getGameTime() - released;
            if (elapsed == 9 || elapsed == 10) {
                start(p);
                h.assertTrue(active(p) == (elapsed == 10), "Recovery mismatch at " + elapsed);
                interrupt(p);
            }
            if (elapsed == 11) {
                advance(p, 60);
                checkColumn(h, 2);
                h.assertTrue(p.getData(PlayerMana.MANA) == 90 && PlayerSpells.current(p).practice(Spell.School.EARTH) == 1,
                        "Wrong released payment");
                h.succeed();
            }
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void movingLanceBlocksShotsAndLiftsLateArrivals(GameTestHelper h) {
        var p = prepare(h);
        var origin = p.position();
        start(p);
        advance(p, 166);
        var shot = origin.add(0, .2, -2);
        var hit = p.level().clip(new ClipContext(shot, shot.add(0, 0, 5), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        h.assertTrue(hit.getType() == HitResult.Type.BLOCK && h.getBlockState(FOOT).isAir(), "No exposed collision");
        var pig = h.spawn(EntityType.PIG, FOOT.north(2));
        pig.move(MoverType.SELF, new Vec3(0, 0, 4));
        h.assertTrue(pig.horizontalCollision, "Walked through moving dirt");
        pig.setPos(origin.add(1, 1.5, 1));
        interrupt(p);
        advance(p, 40);
        h.assertTrue(Math.abs(pig.getY() - origin.y - 2) < 1e-6, "Missed newcomer");
        checkColumn(h, 2);
        pig.discard();
        h.getLevel().destroyBlock(h.absolutePos(FOOT), false);
        h.assertTrue(h.getLevel().noCollision(new AABB(h.absolutePos(FOOT))), "Ghost after mining");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void locksTheFootOnlyOnCompletionAndNeverFollowsTheCaster(GameTestHelper h) {
        var p = prepare(h);
        var from = p.position();
        p.setPos(from.add(3, 0, 0));
        start(p);
        advance(p, 159);
        p.setPos(from);
        advance(p, 5);
        p.setPos(from.add(3, 0, 0));
        advance(p, 20);
        interrupt(p);
        advance(p, 20);
        checkColumn(h, 2);
        h.assertTrue(p.getY() == from.y && h.getBlockState(FOOT.east(3)).isAir(), "Re-targeted the pillar");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void obstructionDuringGrowthProtectsTheNewBlock(GameTestHelper h) {
        var p = prepare(h);
        start(p);
        advance(p, 166);
        var pos = FOOT.east().south().above();
        h.setBlock(pos, Blocks.STONE);
        advance(p, 30);
        interrupt(p);
        h.assertTrue(h.getBlockState(pos).is(Blocks.STONE) && p.getData(PlayerMana.MANA) == 100
                && h.getLevel().noCollision(new AABB(h.absolutePos(FOOT))), "Overwrote a later build or charged");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void lowCeilingStopsWithoutCrushingOrCharging(GameTestHelper h) {
        var p = prepare(h);
        h.setBlock(FOOT.above(3), Blocks.STONE);
        start(p);
        advance(p, 200);
        interrupt(p);
        checkColumn(h, 0);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && h.getBlockState(FOOT.above(3)).is(Blocks.STONE)
                && p.getBoundingBox().maxY <= h.absolutePos(FOOT).getY()+3, "Crushed caster or lost payment");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void deniedLancePlacementRefundsExactlyOnceAndClearsCollision(GameTestHelper h) {
        var p = prepare(h);
        PlayerMana.set(p, 45);
        int[] attempts = {0};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
            if (event.getEntity() == p) {
                attempts[0]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            start(p);
            advance(p, 160);
            h.assertTrue(p.getData(PlayerMana.MANA) == 35, "No payment to refund");
            advance(p, 70);
        } finally { NeoForge.EVENT_BUS.unregister(deny); }
        interrupt(p);
        checkColumn(h, 0);
        h.assertTrue(attempts[0] == 1 && p.getData(PlayerMana.MANA) == 45
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0
                && h.getLevel().noCollision(new AABB(h.absolutePos(FOOT))), "Retried, charged or blocked by rejected dirt");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void leavingClearsBothHeldAndReleasedLances(GameTestHelper h) {
        for (int i = 0; i < 3; i++) {
            var p = prepare(h);
            var base = new AABB(p.blockPosition());
            start(p);
            advance(p, 166);
            h.assertTrue(!h.getLevel().noCollision(base), "No rising collision");
            if (i == 0) death(new LivingDeathEvent(p, p.damageSources().generic()));
            if (i == 1) { interrupt(p); logout(new PlayerEvent.PlayerLoggedOutEvent(p)); }
            if (i == 2) dimensionChanged(new PlayerEvent.PlayerChangedDimensionEvent(p, Level.OVERWORLD, Level.NETHER));
            h.assertTrue(!active(p) && h.getLevel().noCollision(base) && p.getData(PlayerMana.MANA) == 100, "Stale lift " + i);
        }
        h.succeed();
    }
}
