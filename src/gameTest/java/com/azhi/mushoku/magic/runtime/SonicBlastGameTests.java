package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SonicBlastGameTests {
    private static final BlockPos START = new BlockPos(13, 3, 2);

    private static ServerPlayer caster(GameTestHelper h, ChantMastery mastery) {
        return player(h, Vec3.atBottomCenterOf(h.absolutePos(START)), Spell.SONIC_BLAST, mastery);
    }

    private static Villager target(GameTestHelper h, int x, int z) {
        var mob = h.spawn(EntityType.VILLAGER, START.offset(x, 0, z));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
        mob.setHealth(60);
        return mob;
    }

    private static List<SonicBlastEntity> waves(ServerPlayer p) {
        return p.level().getEntitiesOfClass(SonicBlastEntity.class, p.getBoundingBox().inflate(4),
                wave -> wave.getOwner() == p);
    }

    private static SonicBlastEntity cast(GameTestHelper h, ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        advance(p, ticks - 1);
        h.assertTrue(PlayerChants.active(p) && waves(p).isEmpty(), "Wave fired too early or chant refused");
        advance(p, 1);
        h.assertTrue(waves(p).size() == 1 && p.getData(PlayerMana.MANA) == 68, "Expected one paid wave");
        var wave = waves(p).getFirst();
        PlayerChants.interrupt(p);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Missing recovery");
        return wave;
    }

    // Advance just this projectile. The target stays put so the exact impulse can be checked before drag.
    private static void through(GameTestHelper h, SonicBlastEntity wave, int age) {
        for (int i = wave.age(); i < age && !wave.isRemoved(); ++i) h.getLevel().tickNonPassenger(wave);
    }

    private static void wall(GameTestHelper h, int z, Block block) {
        for (int x = -5; x <= 5; ++x) for (int y = 0; y <= 5; ++y)
            h.setBlock(START.offset(x, y, z), block);
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_cancel")
    public static void interruptedOrUnaffordableWindDoesNotEditOrCharge(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        var wall = START.south(4).above();
        h.setBlock(wall, Blocks.GLASS);
        PlayerChants.start(p);
        advance(p, 239);
        h.assertTrue(PlayerChants.active(p), "No full wind chant");
        PlayerChants.interrupt(p);
        h.assertTrue(waves(p).isEmpty() && p.getData(PlayerMana.MANA) == 100, "Cancelled wind settled");
        PlayerChants.start(p);
        advance(p, 239);
        PlayerMana.set(p, 31);
        advance(p, 1);
        h.assertTrue(waves(p).isEmpty() && p.getData(PlayerMana.MANA) == 31 && h.getBlockState(wall).is(Blocks.GLASS)
                && PlayerSpells.current(p).practice(Spell.School.WIND) == 0, "Unaffordable wind settled");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_full")
    public static void oneImpulseAcrossMovingFrontEvenIfTargetReenters(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        var first = target(h, 0, 9);
        var side = target(h, 2, 9);
        var miss = target(h, 4, 9);
        side.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.5);
        var wave = cast(h, p, 240);
        p.setYRot(145);
        p.setXRot(-60);
        through(h, wave, 4);
        h.assertTrue(first.getHealth() == 60, "Wave travelled faster than 40 blocks per second");
        through(h, wave, 5);
        h.assertTrue(first.getHealth() == 45 && side.getHealth() == 45 && miss.getHealth() == 60,
                "Expected two hits within the front and one miss");
        h.assertTrue(first.getDeltaMovement().closerThan(new Vec3(0, 1.18, 1.6), 1e-5)
                && side.getDeltaMovement().closerThan(new Vec3(0, .59, .8), 1e-5),
                "Wrong wind impulse " + first.getDeltaMovement() + " / " + side.getDeltaMovement());
        first.invulnerableTime = 0;
        first.setPos(p.position().add(0, 0, 14));
        first.setDeltaMovement(Vec3.ZERO);
        through(h, wave, 26);
        h.assertTrue(first.getHealth() == 45 && first.getDeltaMovement().equals(Vec3.ZERO)
                && wave.isRemoved() && p.getData(PlayerMana.MANA) == 68
                && PlayerSpells.current(p).practice(Spell.School.WIND) == 1,
                "Wave repeated its damage, impulse, practice or charge");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_three")
    public static void threeLayersOpenAndTransmitWithoutExcavatingFloor(GameTestHelper h) {
        var p = caster(h, new ChantMastery(ChantMastery.THRESHOLD, ChantMastery.THRESHOLD, 0));
        wall(h, 10, Blocks.DIRT);
        wall(h, 11, Blocks.OAK_PLANKS);
        wall(h, 12, Blocks.GLASS);
        var behind = target(h, 0, 15);
        for (int z = 4; z <= 24; ++z) h.setBlock(START.south(z).below(), Blocks.DIRT);
        var wave = cast(h, p, 100);
        through(h, wave, 4);
        h.assertTrue(h.getBlockState(START.south(10).above()).is(Blocks.DIRT), "Premature opening");
        through(h, wave, 6);
        for (int z = 10; z <= 12; z++) for (int x = -1; x <= 1; x++)
            h.assertTrue(h.getBlockState(START.offset(x, 1, z)).isAir(), "Blocked three-layer path " + x + "/" + z);
        h.assertTrue(behind.getHealth() == 60, "Instant damage beyond the wall");
        through(h, wave, 16);
        h.assertTrue(behind.getHealth() == 45, "Survivor behind newly opened hole was not hit");
        for (int z = 4; z <= 24; ++z)
            h.assertTrue(h.getBlockState(START.south(z).below()).is(Blocks.DIRT), "Level shot excavated floor");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_oblique")
    public static void oneLayerStillCountsOnceAtTheEdgeOfTheWave(GameTestHelper h) {
        var p = caster(h, SILENT);
        for (int z = 12; z <= 15; ++z) wall(h, z, Blocks.OAK_PLANKS);
        var wave = cast(h, p, 8);
        through(h, wave, 10);
        for (int x : new int[]{-3, 3}) {
            // The ray to x=3,z=14 crosses both x=2 and x=3 within the first row (z=12).
            for (int z = 12; z <= 14; z++)
                h.assertTrue(h.getBlockState(START.offset(x, 1, z)).isAir(),
                        "A single oblique row spent two layers at x=" + x + " z=" + z);
            h.assertTrue(h.getBlockState(START.offset(x, 1, 15)).is(Blocks.OAK_PLANKS),
                    "Fourth row lost at the rim");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_four")
    public static void fourthLayerShieldsOnlyItsOwnPath(GameTestHelper h) {
        var p = caster(h, SILENT);
        for (int z : new int[]{7, 9, 11, 13}) {
            for (int x = -2; x <= 0; x++) for (int y = 0; y <= 4; y++)
                h.setBlock(START.offset(x, y, z), Blocks.OAK_LOG);
        }
        var behind = target(h, 0, 17);
        var flank = target(h, 3, 17);
        var wave = cast(h, p, 8);
        through(h, wave, 10);
        for (int z : new int[]{7, 9, 11})
            h.assertTrue(h.getBlockState(START.south(z).above()).isAir(), "Did not spend all three layers");
        h.assertTrue(h.getBlockState(START.south(13).above()).is(Blocks.OAK_LOG),
                "Fourth layer breached after earlier cells became air");
        h.assertTrue(behind.getHealth() == 60 && flank.getHealth() == 45, "Wall shadow leaked or stopped entire wave");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_block")
    public static void deniedAndReplacedBlocksRemainCover(GameTestHelper h) {
        var p = caster(h, SILENT);
        var denied = START.south(10).above();
        var changed = denied.east();
        for (int x = -2; x <= 2; x++) {
            h.setBlock(denied.offset(x, 0, 0), switch (x) {
                case -2 -> Blocks.BEDROCK;
                case -1 -> Blocks.CHEST;
                case 2 -> Blocks.OBSIDIAN;
                default -> Blocks.OAK_PLANKS;
            });
        }
        h.setBlock(denied.below(), Blocks.OBSIDIAN);
        h.setBlock(denied.south(2), Blocks.GLASS);
        var target = target(h, 0, 15);
        int[] attempts = {0};
        Consumer<BlockEvent.BreakEvent> protect = e -> {
            if (e.getPlayer() != p) return;
            if (e.getPos().equals(h.absolutePos(denied))) {
                attempts[0]++;
                e.setCanceled(true);
            }
            if (e.getPos().equals(h.absolutePos(changed))) h.setBlock(changed, Blocks.DIRT);
        };
        NeoForge.EVENT_BUS.addListener(protect);
        try {
            var wave = cast(h, p, 8);
            through(h, wave, 10);
            h.assertTrue(attempts[0] == 1 && h.getBlockState(denied).is(Blocks.OAK_PLANKS)
                    && h.getBlockState(changed).is(Blocks.DIRT), "Ignored protection, retried, or broke replacement");
            h.assertTrue(h.getBlockState(denied.west(2)).is(Blocks.BEDROCK) && h.getBlockState(denied.west()).is(Blocks.CHEST)
                    && h.getBlockState(denied.east(2)).is(Blocks.OBSIDIAN), "Protected material broken");
            h.assertTrue(h.getBlockState(denied.south(2)).is(Blocks.GLASS) && target.getHealth() == 60,
                    "Cancelled break leaked terrain or damage");
        } finally {
            NeoForge.EVENT_BUS.unregister(protect);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_material")
    public static void harvestableBlocksOpenButStoneAndOreShieldTheirLane(GameTestHelper h) {
        var p = caster(h, SILENT);
        var row = START.south(16).above();
        // The old tag let stone through and missed gravel, sand and wool.
        var blocks = List.of(Blocks.SAND, Blocks.GRAVEL, Blocks.DIAMOND_ORE, Blocks.STONE,
                Blocks.STONE_BRICKS, Blocks.WHITE_WOOL, Blocks.OAK_LOG);
        for (int x = -3; x <= 3; ++x) {
            h.setBlock(row.offset(x, -1, 0), Blocks.OBSIDIAN);
            h.setBlock(row.offset(x, 0, 0), blocks.get(x + 3));
        }
        h.setBlock(row.south(), Blocks.GLASS);
        var shielded = target(h, 0, 20);
        var exposed = target(h, 3, 20);
        var wave = cast(h, p, 8);
        through(h, wave, 12);
        for (int x = -3; x <= 3; ++x) {
            var expected = Math.abs(x) <= 1 ? blocks.get(x + 3) : Blocks.AIR;
            h.assertTrue(h.getBlockState(row.offset(x, 0, 0)).is(expected),
                    "Wrong bare-hand eligibility for " + blocks.get(x + 3));
        }
        h.assertTrue(h.getBlockState(row.south()).is(Blocks.GLASS) && shielded.getHealth() == 60
                && shielded.getDeltaMovement().equals(Vec3.ZERO) && exposed.getHealth() == 45,
                "Tool-only wall must stop damage and excavation locally, not across the wave");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_fluid")
    public static void waterRemainsAndOnlyBrokenSolidsConsumeLayers(GameTestHelper h) {
        var p = caster(h, SILENT);
        var row = START.south(10).above();
        h.setBlock(row, Blocks.WATER);
        h.setBlock(row.south(), Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        for (int z = 2; z <= 4; z++) h.setBlock(row.south(z), Blocks.GLASS);
        var wave = cast(h, p, 8);
        through(h, wave, 8);
        h.assertTrue(h.getBlockState(row).is(Blocks.WATER) && h.getBlockState(row.south()).is(Blocks.WATER),
                "Break the slab and preserve both water sources");
        h.assertTrue(h.getBlockState(row.south(2)).isAir() && h.getBlockState(row.south(3)).isAir()
                && h.getBlockState(row.south(4)).is(Blocks.GLASS), "Only the slab and two glass layers should break");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_lift")
    public static void levelShotLaunchesSettledMobAboutSevenBlocksBeforeFallDamage(GameTestHelper h) {
        var p = caster(h, SILENT);
        for (int z = 1; z <= 32; z++) h.setBlock(START.south(z).below(), Blocks.STONE);
        var mob = target(h, 0, 9);
        mob.setNoAi(false);
        mob.setNoGravity(false);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Vec3 start = mob.position();
        double[] peak = {0};
        h.runAfterDelay(6, () -> {
            h.assertTrue(mob.onGround() && mob.getDeltaMovement().y < -.07 && mob.position().distanceTo(start) < .01,
                    "Expected a settled, stationary target under vanilla gravity");
            var wave = cast(h, p, 8);
            through(h, wave, 5);
            h.assertTrue(mob.getHealth() == 45, "Expected 15 direct damage, health was " + mob.getHealth());
        });
        for (int tick = 7; tick <= 35; tick++) {
            h.runAfterDelay(tick, () -> peak[0] = Math.max(peak[0], mob.getY() - start.y));
        }
        h.runAfterDelay(36, () -> {
            System.out.println("Sonic Blast peak=" + peak[0] + " travel=" + mob.position().subtract(start)
                    + " health 60 -> 45 -> " + mob.getHealth());
            h.assertTrue(Math.abs(peak[0] - 7) < .25, "Expected seven-block rise, got " + peak[0]);
            h.assertTrue(mob.onGround() && mob.getZ() > start.z + 1 && mob.getHealth() < 45,
                    "Mob must move forward and take separate vanilla fall damage when landing");
            h.succeed();
        });
    }

    private static void emptyHand(GameTestHelper h, GameType mode) {
        var p = caster(h, SILENT);
        p.gameMode.changeGameModeForPlayer(mode);
        h.assertTrue(p.gameMode.getGameModeForPlayer() == mode, "Incorrect mode");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        var at = START.south(8).above();
        h.setBlock(at, Blocks.OAK_PLANKS);
        h.setBlock(at.south(), Blocks.GLASS);
        h.setBlock(at.south(2), Blocks.STONE);
        h.setBlock(at.south(3), Blocks.DIRT);
        var wave = cast(h, p, 8);
        through(h, wave, 7);
        h.assertTrue(h.getBlockState(at).isAir() && h.getBlockState(at.south()).isAir(),
                "Planks and glass should break in " + mode);
        h.assertTrue(h.getBlockState(at.south(2)).is(Blocks.STONE) && h.getBlockState(at.south(3)).is(Blocks.DIRT),
                "A held pick must not let the blast mine stone or reach dirt behind it in " + mode);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(3));
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(Items.OAK_PLANKS)
                && drops.getFirst().getItem().getCount() == 1 && p.getMainHandItem().getDamageValue() == 0,
                "Expected one plank only with empty-hand loot in " + mode + ", got " + drops);
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_survival")
    public static void emptyHandLootInSurvival(GameTestHelper h) { emptyHand(h, GameType.SURVIVAL); }

    @GameTest(template = "gametest_exodus", batch = "sonic_creative")
    public static void emptyHandLootInCreative(GameTestHelper h) { emptyHand(h, GameType.CREATIVE); }

    @GameTest(template = "gametest_exodus", batch = "sonic_far")
    public static void crossesBothSealWallsThenStopsAtNewCover(GameTestHelper h) {
        var p = caster(h, SILENT);
        var seal = seal(h, p.position().add(0, 0, 10), UUID.randomUUID());
        try {
            var inside = target(h, 0, 10);
            var far = target(h, 0, 16);
            var blocked = target(h, 0, 21);
            var wave = cast(h, p, 8);
            p.setPos(seal.origin().add(1, 0, 0));
            through(h, wave, 6);
            wall(h, 18, Blocks.OBSIDIAN);
            through(h, wave, 16);
            h.assertTrue(inside.getHealth() == 45 && far.getHealth() == 45 && blocked.getHealth() == 60
                    && ConfinementData.silenced(p), "Launch origin, far wall, late cover or silence lost");
        } finally {
            remove(h, seal);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_debris")
    public static void lateSampleRetainsRealImpactWithoutRefreshingItsAge(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = START.south(16).above();
        h.setBlock(wall, Blocks.OAK_PLANKS);
        h.setBlock(wall.south(2), Blocks.GLASS);
        var wave = cast(h, p, 8);
        through(h, wave, 7);
        h.assertTrue(wave.material().isAir() && wave.impactTick() < 0, "Debris before contact");
        through(h, wave, 8);
        h.assertTrue(wave.material().is(Blocks.OAK_PLANKS) && wave.impactTick() == 8, "Missing initial contact");
        through(h, wave, 14);
        h.assertTrue(wave.material().is(Blocks.GLASS) && wave.impact().equals(h.absolutePos(wall.south(2)))
                && wave.impactTick() == 9, "Late sample lost the tick-nine glass impact");
        through(h, wave, 20);
        h.assertTrue(wave.impactTick() == 9 && wave.material().is(Blocks.GLASS), "Fade reset the impact clock");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_pitch")
    public static void verticalShotUsesPitchAndStopsAtFourthHorizontalLayer(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setXRot(-90);
        var at = START.above(5);
        for (int i = 0; i < 4; i++) h.setBlock(at.above(i), Blocks.WHITE_WOOL);
        var horizontal = target(h, 0, 6);
        var wave = cast(h, p, 8);
        p.setXRot(0);
        through(h, wave, 5);
        for (int i = 0; i < 3; i++)
            h.assertTrue(h.getBlockState(at.above(i)).isAir(), "Pitch did not reach ceiling layer " + i);
        h.assertTrue(h.getBlockState(at.above(3)).is(Blocks.WHITE_WOOL)
                && horizontal.getHealth() == 60 && wave.forward().y > .9999, "Lost pitch or fourth layer");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_restrict")
    public static void noBuildStopsExcavationAndOwnerLossStopsWave(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.gameMode.changeGameModeForPlayer(GameType.ADVENTURE);
        h.assertTrue(!p.mayBuild(), "Expected a no-build caster");
        wall(h, 7, Blocks.OAK_PLANKS);
        var protectedMob = target(h, 0, 9);
        var wave = cast(h, p, 8);
        through(h, wave, 6);
        h.assertTrue(h.getBlockState(START.south(7).above()).is(Blocks.OAK_PLANKS)
                && protectedMob.getHealth() == 60 && wave.material().isAir(), "No-build player destroyed cover");
        p.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
        through(h, wave, 7);
        h.assertTrue(wave.isRemoved(), "Spectator kept a live wave");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_diagonal")
    public static void diagonalWaveHitsANewArrivalAndDoesNotChaseOneLeaving(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setYRot(-45);
        var late = target(h, 0, 10);
        var leaving = target(h, 7, 7);
        var wave = cast(h, p, 8);
        through(h, wave, 4);
        h.assertTrue(late.getHealth() == 60 && leaving.getHealth() == 60, "Diagonal wave arrived early");
        late.setPos(p.position().add(7, 0, 7));
        leaving.setPos(p.position().add(0, 0, 10));
        through(h, wave, 7);
        h.assertTrue(late.getHealth() == 45 && leaving.getHealth() == 60
                && late.getDeltaMovement().closerThan(new Vec3(1.6 / Math.sqrt(2), 1.18, 1.6 / Math.sqrt(2)), 1e-5),
                "Wave locked entities at cast time or applied knockback along the wrong axis");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "sonic_rim")
    public static void lastPlaneAndWings(GameTestHelper h) {
        var p = caster(h, SILENT);
        var far = target(h, 7, 32);
        var wide = target(h, 8, 32);
        var distant = target(h, 0, 33);
        var wave = cast(h, p, 8);
        through(h, wave, 15);
        h.assertTrue(far.getHealth() == 60, "Far edge arrived early");
        through(h, wave, 24);
        h.assertTrue(far.getHealth() == 45 && wide.getHealth() == 60 && distant.getHealth() == 60,
                "Expected 15-wide front ending at 32");
        h.succeed();
    }
}
