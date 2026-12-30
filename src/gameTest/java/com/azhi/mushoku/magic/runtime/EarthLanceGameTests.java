package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.earth.EarthMotion;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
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
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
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
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.runtime.PlayerChants.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class EarthLanceGameTests {
    private static final BlockPos FOOT = new BlockPos(6, 3, 6);

    private static ServerPlayer prepare(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "LanceCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FOOT)));
        for (int x = -1; x <= 5; x++) for (int z = -1; z <= 1; z++)
            h.setBlock(FOOT.offset(x, -1, z), Blocks.GRASS_BLOCK);
        SpellCommands.grant(p, SpellCommands.resolve(ResourceLocation.parse("earth_lance")));
        return p;
    }

    private static void advance(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) tick(new PlayerTickEvent.Post(p));
    }

    private static void checkColumn(GameTestHelper h, boolean landed) {
        // East-facing local grid. Build the expected footprint independently of LancePlan.
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            int top = !landed || Math.abs(x) > 1 || Math.abs(z) > 1 ? 0 : 4;
            var c = new Column(z, x, 0, top, 0, false);
            for (int y = 0; y <= 4; y++) {
                var pos = FOOT.offset(x, y, z);
                var expected = y < top ? EarthFortress.material(c, y) : Blocks.AIR.defaultBlockState();
                h.assertTrue(h.getBlockState(pos).equals(expected),
                        "Unexpected lift block at " + pos + ": " + h.getBlockState(pos) + " expected " + expected);
            }
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void lanceDirectoryAndMovingColumnRoundTrip(GameTestHelper h) {
        var p = prepare(h);
        var data = SpellView.of(SpellData.catalog(), PlayerSpells.current(p));
        var entry = data.find(Spell.LANCE).orElseThrow();
        h.assertTrue(entry.school() == Spell.School.EARTH && entry.rank() == Spell.Rank.INTERMEDIATE
                && entry.learned() && entry.mana() == 15 && entry.chantTicks() == 160 && entry.recoveryTicks() == 10,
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
    public static void lanceSurfacesMatchRaysAndPermanentBlocks(GameTestHelper h) {
        var p = prepare(h);
        var base = h.absolutePos(FOOT);
        // The centre must be the block under the feet, including near its north-west corner.
        p.setPos(Vec3.atBottomCenterOf(base).add(-.4, 0, -.4));
        var view = new EarthRise(p.level().dimension().location(), UUID.randomUUID(), base,
                Direction.EAST, EarthRise.Form.LANCE, 0, LancePlan.COLUMNS, 0, 20, ChantPackets.Phase.CHANTING);
        start(p);
        advance(p, 160);
        h.assertTrue(view.columns().size() == 9, "Expected nine lifting columns, got " + view.columns().size());
        for (int tick = 1; tick <= 20; tick++) {
            advance(p, 1);
            for (var c : view.columns()) {
                var ground = Vec3.atBottomCenterOf(view.position(c, 0));
                var hit = p.level().clip(new ClipContext(ground.add(0, 5, 0), ground,
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                var plate = view.plate(c, tick / 20.0);
                h.assertTrue(hit.getType() == HitResult.Type.BLOCK && plate != null
                        && Math.abs(hit.getLocation().y - (plate.y() + c.top())) < 1e-5,
                        "Rendered lift and collision disagree at " + c + " tick " + tick);
            }
        }
        interrupt(p);
        checkColumn(h, true);
        h.assertTrue(Math.abs(p.getY() - base.getY() - 4) < 1e-5, "Off-centre caster missed the platform");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void lanceLeavesOverhangsAndUsesAnUnaccentedFlatTop(GameTestHelper h) {
        var p = prepare(h);
        var corner = FOOT.south().east().above(4);
        var shoulder = FOOT.west().above(4);
        h.setBlock(corner, Blocks.GLASS);
        h.setBlock(shoulder, Blocks.GLASS);
        start(p);
        advance(p, 180);
        interrupt(p);
        h.assertTrue(h.getBlockState(corner).is(Blocks.GLASS) && h.getBlockState(shoulder).is(Blocks.GLASS)
                && h.getBlockState(corner.below()).is(Blocks.COARSE_DIRT)
                && h.getBlockState(shoulder.below()).is(Blocks.PACKED_MUD),
                "A free space above the corner or shoulder blocked the lift or was overwritten");
        for (int y = 2; y < 4; y++) {
            h.assertTrue(h.getBlockState(FOOT.above(y)).is(Blocks.PACKED_MUD),
                    "The flat column must keep the same packed mud as its shoulders at layer " + y);
        }
        h.succeed();
    }

    private static void clearFooting(GameTestHelper h) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            h.setBlock(FOOT.offset(x, -1, z), Blocks.AIR);
    }

    @GameTest(template = "gametest_fortress")
    public static void oneSturdyCornerSupportsTheEntireLance(GameTestHelper h) {
        var p = prepare(h);
        clearFooting(h);
        var corner = FOOT.north().west().below();
        h.setBlock(corner, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        start(p);
        advance(p, 168);
        h.assertTrue(p.getData(PlayerMana.MANA) == 85 && p.getY() > h.absolutePos(FOOT).getY(),
                "One sturdy upper slab at a corner must start the lift");
        interrupt(p);
        // The remaining support may change while the released lance is still rising.
        h.setBlock(FOOT.south().east().below(), Blocks.STONE);
        h.setBlock(corner, Blocks.AIR);
        advance(p, 12);
        checkColumn(h, true);
        h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == 85
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 1
                && Math.abs(p.getY() - h.absolutePos(FOOT).getY() - 4) < 1e-5,
                "One remaining support must land all 36 blocks and settle once");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void lowerSlabCannotSupportALance(GameTestHelper h) {
        var p = prepare(h);
        clearFooting(h);
        h.setBlock(FOOT.below(), Blocks.STONE_SLAB);
        start(p);
        advance(p, 160);
        h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0,
                "A lower slab or a block outside the footprint started the lift");
        checkColumn(h, false);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void losingTheLastSupportRefundsTheWholeLift(GameTestHelper h) {
        var p = prepare(h);
        start(p);
        advance(p, 168);
        var corner = FOOT.north().west();
        h.assertTrue(p.getData(PlayerMana.MANA) == 85, "Expected an active lift");
        clearFooting(h);
        advance(p, 12);
        interrupt(p);
        checkColumn(h, false);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0
                && h.getLevel().noCollision(new AABB(h.absolutePos(corner)).expandTowards(2, 3, 2)),
                "Loss of all support left payment, practice or collision");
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
        PlayerMana.set(p, 14);
        advance(p, 1);
        start(p);
        h.assertTrue(!active(p) && p.getData(PlayerMana.MANA) == 14
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0, "Insufficient mana cast");
        checkColumn(h, false);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void holdingLanceLiftsCasterMobAndLooseItemExactlyOnce(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var from = p.position();
        var pig = h.spawn(EntityType.PIG, FOOT.north());
        pig.setPos(from.add(0, 0, -1));
        var item = EntityType.ITEM.create(level);
        item.setPos(from.add(-1, 0, -1));
        level.addFreshEntity(item);
        start(p);
        advance(p, 160);
        h.assertTrue(p.getData(PlayerMana.MANA) == 85, "Missing payment");
        for (int i = 1; i <= 40; i++) {
            advance(p, 1);
            double fraction = Math.min(i / 20.0, 1);
            double lift = .65 * fraction + .35 * EarthMotion.lift(fraction, 0);
            h.assertTrue(Math.abs(p.getY() - from.y - lift * 4) < 1e-5, "Caster off centre lift at step " + i);
            h.assertTrue(Math.abs(pig.getY() - from.y - lift * 4) < 1e-5, "Mob off rectangular column at step " + i);
            h.assertTrue(Math.abs(item.getY() - from.y - lift * 4) < 1e-5, "Item off rectangular column at step " + i);
            h.assertTrue(p.getData(PlayerMana.MANA) == 85, "Held key charged again at step " + i);
            h.assertTrue(PlayerSpells.current(p).practice(Spell.School.EARTH) == (i < LancePlan.TICKS ? 0 : 1),
                    "Wrong practice count at step " + i);
        }
        start(p); // A repeated start without a release cannot begin another chant.
        advance(p, 200);
        checkColumn(h, true);
        h.assertTrue(active(p) && p.getData(PlayerMana.MANA) == 85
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
        PlayerMana.set(p, 15);
        start(p);
        advance(p, 161);
        h.assertTrue(p.getData(PlayerMana.MANA) == 0, "No first charge");
        PlayerMana.fill(p);
        advance(p, 90);
        checkColumn(h, true);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100, "Restarted when refilled mid-lift");
        interrupt(p);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void holdingMasteredLanceNeverRepeatsAfterLanding(GameTestHelper h) {
        for (var mastery : List.of(new ChantMastery(THRESHOLD, THRESHOLD, 0), new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD))) {
            var p = prepare(h);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH, mastery));
            var foot = mastery.silent() == 0 ? FOOT : FOOT.east(4);
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(foot)));
            start(p);
            advance(p, mastery.silent() == 0 ? 60 : 6);
            h.assertTrue(p.getData(PlayerMana.MANA) == 85 && h.getBlockState(foot).isAir(), "Wrong automatic timing");
            advance(p, 100);
            h.assertTrue(active(p) && p.getData(PlayerMana.MANA) == 85
                    && PlayerSpells.current(p).practice(Spell.School.EARTH) == mastery.total() + 1
                    && h.getBlockState(foot.above(3)).is(Blocks.PACKED_MUD) && h.getBlockState(foot.above(4)).isAir(),
                    "Automatic lance repeated for " + mastery);
            interrupt(p);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void lanceUnlocksSilentReleaseWhenLandingCompletesShortenedTraining(GameTestHelper h) {
        var p = prepare(h);
        var before = new ChantMastery(THRESHOLD, THRESHOLD - 1, 0);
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
        checkColumn(h, true);
        h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == 85
                && PlayerSpells.current(p).mastery(Spell.School.EARTH).equals(new ChantMastery(THRESHOLD, THRESHOLD, 0)),
                "Shortened release did not train on landing");
        h.runAfterDelay(10, () -> {
            var next = FOOT.east(4);
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(next)));
            start(p);
            advance(p, 6);
            interrupt(p);
            advance(p, LancePlan.TICKS);
            checkColumn(h, true);
            h.assertTrue(!busy(p) && p.getData(PlayerMana.MANA) == 70
                    && PlayerSpells.current(p).mastery(Spell.School.EARTH).equals(new ChantMastery(THRESHOLD, THRESHOLD, 1))
                    && h.getBlockState(next.above(3)).is(Blocks.PACKED_MUD) && h.getBlockState(next.above(4)).isAir(),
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
                checkColumn(h, true);
                h.assertTrue(p.getData(PlayerMana.MANA) == 85 && PlayerSpells.current(p).practice(Spell.School.EARTH) == 1,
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
        pig.setPos(origin.add(.75, 1.5, 0)); // Straddle the shoulder and centre.
        interrupt(p);
        advance(p, 40);
        h.assertTrue(Math.abs(pig.getY() - origin.y - 4) < 1e-6, "Missed newcomer");
        checkColumn(h, true);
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
        checkColumn(h, true);
        h.assertTrue(p.getY() == from.y && h.getBlockState(FOOT.east(3)).isAir(), "Re-targeted the pillar");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void obstructionDuringGrowthProtectsTheNewBlock(GameTestHelper h) {
        var p = prepare(h);
        start(p);
        advance(p, 166);
        var pos = FOOT.west().above();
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
        h.setBlock(FOOT.above(5), Blocks.STONE);
        start(p);
        advance(p, 200);
        interrupt(p);
        checkColumn(h, false);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && h.getBlockState(FOOT.above(5)).is(Blocks.STONE)
                && p.getBoundingBox().maxY <= h.absolutePos(FOOT).getY()+5, "Crushed caster or lost payment");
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
            h.assertTrue(p.getData(PlayerMana.MANA) == 30, "No payment to refund");
            advance(p, 70);
        } finally { NeoForge.EVENT_BUS.unregister(deny); }
        interrupt(p);
        checkColumn(h, false);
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
