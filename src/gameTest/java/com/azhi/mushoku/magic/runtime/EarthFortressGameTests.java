package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Mode;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import com.azhi.mushoku.registry.ModEntities;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
public class EarthFortressGameTests {
    private static final BlockPos CENTER = new BlockPos(7, 3, 7);

    private static ServerPlayer prepare(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "EarthCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER)));
        p.setYRot(0);
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++)
            h.setBlock(CENTER.offset(x, -1, z), Blocks.GRASS_BLOCK);
        var spell = SpellCommands.resolve(net.minecraft.resources.ResourceLocation.parse("earth_fortress"));
        h.assertTrue(spell != null && spell.school() == Spell.School.EARTH && spell.rank() == Spell.Rank.ADVANCED,
                "Missing advanced earth spell");
        h.assertTrue(spell.mana() == 32 && spell.chantTicks() == 240 && spell.recoveryTicks() == 20, "Earth balance");
        SpellCommands.grant(p, spell);
        return p;
    }

    private static void advance(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) tick(new PlayerTickEvent.Post(p));
    }

    private static void settlement(GameTestHelper h, ServerPlayer p, boolean success) {
        h.assertTrue(!active(p) && PlayerSpells.current(p).practice(Spell.School.EARTH) == (success ? 1 : 0)
                && p.getData(PlayerMana.MANA) == (success ? 68 : 100), "Wrong settlement for success=" + success);
    }

    @GameTest(template = "gametest_fortress")
    public static void castWallLocksAndBlocks(GameTestHelper h) {
        var p = prepare(h);
        var foot = p.blockPosition().south(4);
        start(p, Mode.WALL);
        h.assertTrue(active(p), "Cannot start wall");
        p.setYRot(180);
        advance(p, 239);
        h.assertTrue(h.getLevel().isEmptyBlock(foot), "Materialized during a cancellable chant");
        advance(p, 1);
        settlement(h, p, true);
        h.assertTrue(h.getLevel().getBlockState(foot.above(4)).is(Blocks.PACKED_MUD)
                && !h.getLevel().noCollision(new AABB(foot)) && h.getLevel().isEmptyBlock(foot.above(5)), "Wall geometry");
        var hit = h.getLevel().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(0,0,6),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        h.assertTrue(hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(foot.above()), "Shot passed wall");
        start(p, Mode.FORTRESS);
        h.assertTrue(!active(p), "Swapping mode skipped recovery");
        h.succeed();
    }

    private static BlockHitResult ray(ServerPlayer p, Vec3 from, Vec3 to) {
        return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    }

    @GameTest(template = "gametest_fortress")
    public static void risingWallBlocksOnlyExposedStone(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var foot = p.blockPosition().south(4);
        var base = Vec3.atBottomCenterOf(foot.north(1));
        start(p);
        h.assertTrue(level.noCollision(new AABB(foot)), "Wall visible before the first rise");
        advance(p, 1);
        var low = base.add(0, .05, 0);
        h.assertTrue(ray(p, low, low.add(0, 0, 3)).getType() == HitResult.Type.BLOCK, "First lift lacked collision");
        h.assertTrue(ray(p, base.add(0, .5, 0), base.add(0, .5, 3)).getType() == HitResult.Type.MISS, "Invisible wall");
        advance(p, 29);
        h.assertTrue(level.isEmptyBlock(foot) && !level.noCollision(new AABB(foot)), "Missing temporary collision");
        var pig = h.spawn(EntityType.PIG, CENTER.south(2));
        pig.move(MoverType.SELF, new Vec3(0, 0, 5));
        h.assertTrue(pig.horizontalCollision && Math.abs(pig.getBoundingBox().maxZ - foot.getZ()) < 1e-5, "Pig passed wall");
        pig.discard();
        var item = EntityType.ITEM.create(level);
        item.setPos(base);
        item.move(MoverType.SELF, new Vec3(0, 0, 4));
        h.assertTrue(item.horizontalCollision && item.getZ() < foot.getZ(), "Item passed wall");
        advance(p, 50);
        h.assertTrue(active(p) && p.getData(PlayerMana.MANA) == 100 && level.isEmptyBlock(foot.above(4))
                && !level.noCollision(new AABB(foot.above(4))) && level.noCollision(new AABB(foot.above(5))),
                "Wall should be full height at four seconds without settling");
        advance(p, 159);
        h.assertTrue(active(p) && !level.noCollision(new AABB(foot.above(4))), "Barrier expired before settlement");
        interrupt(p);
        settlement(h, p, false);
        item.move(MoverType.SELF, new Vec3(0, 0, 3));
        h.assertTrue(item.getZ() > foot.getZ() + 2 && level.noCollision(new AABB(foot)), "Invisible wall after interrupt");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void standingOnRisingStoneKeepsFooting(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var foot = p.blockPosition().south(4);
        start(p);
        advance(p, 18);
        var pig = h.spawn(EntityType.PIG, CENTER.south(4).above(4));
        pig.setPos(Vec3.atBottomCenterOf(foot.above(4)));
        pig.move(MoverType.SELF, new Vec3(0, -4, 0));
        double landing = pig.getY();
        h.assertTrue(pig.onGround() && landing > foot.getY() + 1, "Did not land on the exposed stone");
        advance(p, 4);
        h.assertTrue(pig.getY() > landing && level.noCollision(pig, pig.getBoundingBox()),
                "Next thrust rose through a creature standing on the stone");
        pig.discard();
        interrupt(p);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void risingWallInterceptsWaterBallAndArrow(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var foot = p.blockPosition().south(4);
        start(p);
        advance(p, 20);
        var origin = Vec3.atCenterOf(foot.north(1));
        var shot = ModEntities.WATER_BALL.get().create(level);
        shot.setPos(origin);
        shot.setDeltaMovement(0, 0, .9);
        level.addFreshEntity(shot);
        var hits = new java.util.ArrayList<WaterImpact>();
        Consumer<WaterImpact.Hit> listener = e -> {
            if (e.impact.id().equals(shot.getUUID())) hits.add(e.impact);
        };
        NeoForge.EVENT_BUS.addListener(listener);
        try {
            shot.tick();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        h.assertTrue(shot.isRemoved() && hits.size() == 1 && foot.equals(hits.getFirst().block())
                && hits.getFirst().face() == Direction.NORTH && Math.abs(hits.getFirst().point().z - foot.getZ()) < 1e-5,
                "Water ball missed the exposed face");
        var arrow = EntityType.ARROW.create(level);
        arrow.setPos(origin);
        arrow.setDeltaMovement(0, 0, 5);
        level.addFreshEntity(arrow);
        arrow.tick();
        h.assertTrue(arrow.getZ() < foot.getZ() && arrow.getZ() > origin.z && arrow.shakeTime > 0, "Arrow passed wall");
        h.assertTrue(level.isEmptyBlock(foot), "Impact placed a block");
        interrupt(p);
        h.assertTrue(ray(p, origin, origin.add(0, 0, 3)).getType() == HitResult.Type.MISS, "Ray blocked after cancel");
        for (int i = 0; i < 4; i++) arrow.tick();
        h.assertTrue(arrow.getY() < origin.y, "Arrow stayed suspended in air after cancel");
        arrow.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void overlappingWallsRespectEachOtherAndSolidGround(GameTestHelper h) {
        var p = prepare(h);
        var other = prepare(h);
        var level = h.getLevel();
        var foot = p.blockPosition().south(4);
        var low = new AABB(foot);
        var high = new AABB(foot.above(4));
        start(p);
        advance(p, 80);
        start(other);
        advance(other, 20);
        h.assertTrue(!level.noCollision(low) && !level.noCollision(high), "Short wall hid the tall one");
        interrupt(p);
        h.assertTrue(!level.noCollision(low) && level.noCollision(high), "Wrong barrier removed");
        level.setBlockAndUpdate(foot, Blocks.STONE_SLAB.defaultBlockState());
        var aboveSlab = low.contract(0, -.6, 0);
        h.assertTrue(!level.noCollision(aboveSlab), "Partial block punched a hole in a moving column");
        interrupt(other);
        h.assertTrue(!level.noCollision(low) && level.noCollision(aboveSlab), "Cancel changed a real slab");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void risingDomeClosesFromRimAndClearsOnCancel(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var center = p.blockPosition();
        var base = Vec3.atBottomCenterOf(center);
        var roof = center.above(5);
        start(p, Mode.FORTRESS);
        advance(p, 68);
        h.assertTrue(ray(p, base.add(0, 8, 0), p.getEyePosition()).getType() == HitResult.Type.MISS,
                "Center blocked before cap arrived");
        // Facing south, the center cap approaches from the west. Probe its leading
        // edge between grid planes, at a height just below the adjacent arch.
        var cap = FortressPlan.columns(Mode.FORTRESS).stream()
                .filter(c -> c.x() == 0 && c.z() == 0).findFirst().orElseThrow();
        double progress = 68 / 80.0;
        double edge = base.x - cap.motion(progress).x() + cap.scale(progress) / 2;
        var probe = base.add(0, 3.95, 0);
        var hit = ray(p, probe, probe.add(-4, 0, 0));
        h.assertTrue(hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.EAST
                && Math.abs(hit.getLocation().x - edge) < 1e-5, "Cap collision did not track its inset and translation");
        advance(p, 12);
        var below = ray(p, p.getEyePosition(), base.add(0, 8, 0));
        var above = ray(p, base.add(0, 8, 0), p.getEyePosition());
        h.assertTrue(level.noCollision(p.getBoundingBox()) && level.isEmptyBlock(roof)
                && below.getBlockPos().equals(roof) && below.getDirection() == Direction.DOWN
                && above.getBlockPos().equals(roof.above()) && above.getDirection() == Direction.UP,
                "Roof did not close over the empty room by tick 80");
        for (var c : FortressPlan.columns(Mode.FORTRESS)) {
            var column = center.south(c.z()).west(c.x());
            h.assertTrue(level.noCollision(new AABB(column.above(c.top()))), "Phantom cap above dome");
            for (int y = 0; y < c.top(); y++) {
                var pos = column.above(y);
                h.assertTrue(level.isEmptyBlock(pos) && level.noCollision(new AABB(pos)) == (y < c.bottom()),
                        "Wrong temporary dome cell at " + pos);
            }
        }
        advance(p, 159);
        h.assertTrue(!level.noCollision(new AABB(roof)), "Roof opened during chant");
        interrupt(p);
        settlement(h, p, false);
        h.assertTrue(level.noCollision(new AABB(center).inflate(5, 0, 5).expandTowards(0, 6, 0)), "Dome left collision");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", timeoutTicks = 660)
    public static void domeIsHollowPermanentAndMineable(GameTestHelper h) {
        var p = prepare(h);
        var center = p.blockPosition();
        var level = h.getLevel();
        level.setBlockAndUpdate(center.east(5), Blocks.SHORT_GRASS.defaultBlockState());
        start(p, Mode.FORTRESS);
        advance(p, 240);
        settlement(h, p, true);
        for (var d : Direction.Plane.HORIZONTAL)
            h.assertTrue(!level.isEmptyBlock(center.relative(d, 5)), "Missing side " + d);
        h.assertTrue(level.noCollision(p.getBoundingBox()) && !level.isEmptyBlock(center.above(5)), "Dome not hollow and roofed");
        var replacement = center.west(5);
        h.assertTrue(level.destroyBlock(replacement, true) && level.noCollision(new AABB(replacement)),
                "Temporary collision persisted after mining");
        level.setBlockAndUpdate(replacement, Blocks.GOLD_BLOCK.defaultBlockState());
        h.runAtTickTime(620, () -> {
            for (var c : FortressPlan.columns(Mode.FORTRESS)) {
                for (int y = c.bottom(); y < c.top(); y++) {
                    var pos = center.south(c.z()).west(c.x()).above(y);
                    var state = level.getBlockState(pos);
                    h.assertTrue(state == (pos.equals(replacement) ? Blocks.GOLD_BLOCK.defaultBlockState()
                            : EarthFortress.material(c, y)), "Missing permanent cell at " + pos);
                    h.assertTrue(state.is(Blocks.GOLD_BLOCK) || state.is(Blocks.PACKED_MUD)
                            || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.DRIPSTONE_BLOCK), "Unexpected material");
                }
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void cancellationAndOccupants(GameTestHelper h) {
        var p = prepare(h);
        var foot = p.blockPosition().south(4);
        start(p, Mode.FORTRESS);
        advance(p, 67);
        interrupt(p);
        settlement(h, p, false);
        h.assertTrue(h.getLevel().noCollision(new AABB(foot)), "Cancelled wall kept virtual collision");
        h.assertTrue(h.getLevel().isEmptyBlock(p.blockPosition().above(5)), "Cancelled roof");
        start(p);
        var pig = h.spawn(EntityType.PIG, CENTER.south(4));
        advance(p, 240);
        settlement(h, p, false);
        h.assertTrue(pig.isAlive() && h.getLevel().isEmptyBlock(foot), "Crushed a creature");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void wallBuildsAroundLateChestWithoutTouchingContents(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var foot = p.blockPosition().south(4);
        var chest = foot.above(3);
        var stone = foot.east().above();
        level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(foot, Blocks.FERN.defaultBlockState());
        level.setBlockAndUpdate(foot.west(), Blocks.SHORT_GRASS.defaultBlockState());
        start(p, Mode.WALL);
        advance(p, 239);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        var inventory = (ChestBlockEntity) level.getBlockEntity(chest);
        inventory.setItem(0, new ItemStack(Items.DIAMOND));
        advance(p, 1);
        h.assertTrue(level.getBlockEntity(chest) == inventory && inventory.getItem(0).is(Items.DIAMOND)
                && level.getBlockState(stone).is(Blocks.STONE), "Wall overwrote an occupied cell or chest contents");
        h.assertTrue(!level.isEmptyBlock(chest.below()) && !level.isEmptyBlock(chest.above()),
                "An occupied cell cancelled the wall or skipped its entire column");
        settlement(h, p, true);
        for (var c : FortressPlan.columns(Mode.WALL)) {
            for (int y = c.bottom(); y < c.top(); y++) {
                var pos = foot.south(c.z()).west(c.x()).above(y);
                if (!pos.equals(chest) && !pos.equals(stone))
                    h.assertTrue(level.getBlockState(pos).equals(EarthFortress.material(c, y)),
                            "Missing wall cell at " + pos);
            }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void fullDomeIsFreeAndOneOpenRoofCellSettlesOnce(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var center = p.blockPosition();
        var roof = center.above(6);
        for (var c : FortressPlan.columns(Mode.FORTRESS)) {
            for (int y = c.bottom(); y < c.top(); y++)
                level.setBlockAndUpdate(center.south(c.z()).west(c.x()).above(y), Blocks.STONE.defaultBlockState());
        }
        start(p, Mode.FORTRESS);
        h.assertTrue(active(p), "Occupied dome rejected before completion");
        advance(p, 240);
        settlement(h, p, false);
        start(p, Mode.FORTRESS);
        h.assertTrue(active(p), "An empty placement started a cooldown");
        advance(p, 239);
        level.removeBlock(roof, false);
        advance(p, 1);
        h.assertTrue(level.getBlockState(roof).is(Blocks.PACKED_MUD)
                && level.getBlockState(roof.below()).is(Blocks.STONE), "Dome did not fill just the last free roof cell");
        settlement(h, p, true);
        start(p, Mode.WALL);
        h.assertTrue(!active(p), "Single-cell placement bypassed recovery");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void lifecycleInterruptsClearCollision(GameTestHelper h) {
        var p = prepare(h);
        var low = new AABB(p.blockPosition().south(4));
        var stops = List.<Runnable>of(
                () -> death(new LivingDeathEvent(p, p.damageSources().generic())),
                () -> logout(new PlayerEvent.PlayerLoggedOutEvent(p)),
                () -> dimensionChanged(new PlayerEvent.PlayerChangedDimensionEvent(p, Level.OVERWORLD, Level.NETHER)));
        for (var stop : stops) {
            start(p);
            advance(p, 25);
            h.assertTrue(!h.getLevel().noCollision(low), "Expected exposed earth");
            stop.run();
            settlement(h, p, false);
            h.assertTrue(h.getLevel().noCollision(low), "Left a barrier after leaving the cast");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void checksManaAndPositionAtCompletion(GameTestHelper h) {
        var p = prepare(h);
        var foot = p.blockPosition().south(4);
        PlayerMana.set(p, 31);
        start(p);
        h.assertTrue(!active(p), "Started with insufficient mana");
        PlayerMana.fill(p);
        start(p);
        advance(p, 239);
        PlayerMana.set(p, 12);
        advance(p, 1);
        h.assertTrue(!active(p) && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0
                && p.getData(PlayerMana.MANA) == 12 && h.getLevel().isEmptyBlock(foot)
                && h.getLevel().noCollision(new AABB(foot)), "Lost mana during chant");
        PlayerMana.fill(p);
        start(p, Mode.WALL);
        p.setPos(Vec3.atBottomCenterOf(foot));
        advance(p, 240);
        settlement(h, p, false);
        // Centre the floating dome inside the template so the enclosing barriers cannot support it.
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER.above(3))));
        var floating = EarthFortress.begin(p, Mode.FORTRESS, 240);
        for (var column : floating.columns()) {
            var below = floating.position(column, column.bottom()).below();
            h.assertTrue(h.getLevel().isEmptyBlock(below), "Floating dome has support at " + below
                    + " from " + h.getLevel().getBlockState(below));
        }
        start(p, Mode.FORTRESS);
        h.assertTrue(active(p), "A floating dome was rejected at chant start");
        advance(p, 240);
        settlement(h, p, false);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void startsThroughUnevenGroundAndLiftsExistingEntity(GameTestHelper h) {
        var p = prepare(h);
        var foot = p.blockPosition().south(4);
        h.setBlock(foot.below(), Blocks.AIR);
        h.setBlock(foot.below(2), Blocks.AIR);
        var pig = h.spawn(EntityType.PIG, CENTER.south(4));
        pig.setPos(Vec3.atBottomCenterOf(foot));
        pig.setNoGravity(true);
        var item = EntityType.ITEM.create(h.getLevel());
        item.setPos(Vec3.atBottomCenterOf(foot.east()));
        item.setNoGravity(true);
        h.getLevel().addFreshEntity(item);
        double pigBefore = pig.getY();
        double itemBefore = item.getY();
        start(p);
        h.assertTrue(active(p), "Uneven ground or an occupant blocked chant start");
        advance(p, 20);
        h.assertTrue(pig.getY() > pigBefore + .05 && item.getY() > itemBefore + .05 && pig.onGround()
                        && item.onGround(),
                "Rising fortress did not lift existing entities");
        interrupt(p);
        settlement(h, p, false);
        pig.discard();
        item.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void protectedAreaRollsBack(GameTestHelper h) {
        var p = prepare(h);
        var foot = p.blockPosition().south(4);
        h.getLevel().setBlockAndUpdate(foot.above(2), Blocks.GLASS.defaultBlockState());
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
            if (event.getEntity() == p) {
                seen[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            start(p);
            advance(p, 240);
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
        }
        settlement(h, p, false);
        h.assertTrue(seen[0] && h.getLevel().isEmptyBlock(foot) && h.getLevel().isEmptyBlock(foot.west(4))
                && h.getLevel().getBlockState(foot.above(2)).is(Blocks.GLASS) && h.getLevel().noCollision(new AABB(foot)),
                "Protection did not roll back the whole wall");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void wallBridgesMixedAirAndPartialSupport(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var rise = EarthFortress.begin(p, Mode.WALL, 240);
        h.assertTrue(rise != null, "Could not fit wall");
        for (var c : rise.columns()) {
            if (!c.roof()) level.setBlockAndUpdate(rise.position(c, c.bottom()).below(), Blocks.AIR.defaultBlockState());
        }
        h.assertTrue(!EarthFortress.activate(p, rise), "Air-only wall was accepted");
        var support = rise.columns().stream().filter(c -> !c.roof()).findFirst().orElseThrow();
        level.setBlockAndUpdate(rise.position(support, support.bottom()).below(), Blocks.STONE_SLAB.defaultBlockState());
        h.assertTrue(EarthFortress.activate(p, rise), "Wall rejected mixed air and partial support");
        h.assertTrue(!level.isEmptyBlock(rise.position(support, support.bottom())), "Wall was not placed");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void fortressBridgesMixedAirAndFullSupport(GameTestHelper h) {
        var p = prepare(h);
        var level = h.getLevel();
        var rise = EarthFortress.begin(p, Mode.FORTRESS, 240);
        h.assertTrue(rise != null, "Could not fit fortress");
        for (var c : rise.columns()) {
            if (!c.roof()) level.setBlockAndUpdate(rise.position(c, c.bottom()).below(), Blocks.AIR.defaultBlockState());
        }
        h.assertTrue(!EarthFortress.activate(p, rise), "Air-only fortress was accepted");
        var support = rise.columns().stream().filter(c -> !c.roof()).findFirst().orElseThrow();
        level.setBlockAndUpdate(rise.position(support, support.bottom()).below(), Blocks.STONE.defaultBlockState());
        h.assertTrue(EarthFortress.activate(p, rise), "Fortress rejected mixed air and full support");
        h.assertTrue(!level.isEmptyBlock(rise.position(support, support.bottom())), "Fortress was not placed");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void bothModesRoundTripOnUnevenGround(GameTestHelper h) {
        var p = prepare(h);
        h.setBlock(CENTER.south(4).below(), Blocks.AIR);
        h.setBlock(CENTER.south(4).below(2), Blocks.STONE);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            for (var mode : Mode.values()) {
                var request = new ChantPackets.Start(SpellMode.earth(mode));
                ChantPackets.Start.CODEC.encode(buf, request);
                h.assertTrue(request.equals(ChantPackets.Start.CODEC.decode(buf)), "Mode changed");
                var rise = EarthFortress.begin(p, mode, 240);
                h.assertTrue(rise != null && rise.columns().stream().anyMatch(c -> c.bottom() == -1), "Did not fit slope");
                for (var phase : ChantPackets.Phase.values()) {
                    EarthRise.CODEC.encode(buf, rise.stage(phase));
                    h.assertTrue(rise.stage(phase).equals(EarthRise.CODEC.decode(buf)) && !buf.isReadable(), "Earth snapshot");
                }
            }
        } finally { buf.release(); }
        h.succeed();
    }
}
