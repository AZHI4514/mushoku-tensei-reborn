package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;
import static com.azhi.mushoku.magic.runtime.ConfinementGameTests.*;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class WaterCannonGameTests {
    private static final BlockPos FEET = new BlockPos(13, 4, 3);
    private static final BlockPos ROW = FEET.above();

    private static ServerPlayer caster(GameTestHelper h, ChantMastery mastery) {
        return player(h, Vec3.atBottomCenterOf(h.absolutePos(FEET)), Spell.WATER_CANNON, mastery);
    }

    private static Villager mob(GameTestHelper h, int z) {
        var target = h.spawn(EntityType.VILLAGER, FEET.south(z));
        target.setNoAi(true);
        target.setNoGravity(true);
        return target;
    }

    private static WaterCannonEntity shot(GameTestHelper h, ServerPlayer caster) {
        var list = h.getLevel().getEntitiesOfClass(WaterCannonEntity.class, caster.getBoundingBox().inflate(3),
                s -> s.getOwner() == caster);
        h.assertTrue(list.size() == 1, "Expected a single water cannon, got " + list.size());
        return list.getFirst();
    }

    private static WaterCannonEntity fire(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(SpellEffects.cast(SpellData.catalog().find(Spell.WATER_CANNON), p), "Cannon failed to launch");
        return shot(h, p);
    }

    private static void fly(GameTestHelper h, WaterCannonEntity s) {
        for (int i = 0; i < 16 && s.stopped() < 0; i++) h.getLevel().tickNonPassenger(s);
        h.assertTrue(s.stopped() >= 0 && !s.isRemoved(), "No terminal splash at " + s.tip());
    }

    @GameTest(template = "gametest_exodus")
    public static void oneCastOneVictimEvenWithoutInvulnerability(GameTestHelper h) {
        var p = caster(h, SILENT);
        var back = mob(h, 9);
        var front = mob(h, 7);
        var beside = mob(h, 7);
        beside.setPos(beside.position().add(1.5, 0, 0));
        var glass = ROW.south(7).east();
        h.setBlock(glass, Blocks.GLASS);
        var s = fire(h, p);
        fly(h, s);
        h.assertTrue(Math.abs(s.tip().z - front.getBoundingBox().minZ) < .001,
                "Tip missed front surface " + s.tip());
        h.assertTrue(h.getBlockState(glass).isAir(), "Direct hit did not blast nearby glass");
        for (int i = 0; i < 12; ++i) {
            front.invulnerableTime = 0;
            h.getLevel().tickNonPassenger(s);
        }
        h.assertTrue(front.getHealth() == 6 && front.getDeltaMovement().z > .97 && front.getDeltaMovement().z < 1.01
                && back.getHealth() == 20 && beside.getHealth() == 20 && back.getDeltaMovement().length() < .001
                && beside.getDeltaMovement().length() < .001 && p.getHealth() == 20,
                "Expected only the front target to lose 14 once: " + front.getHealth() + " / " + back.getHealth()
                        + " / " + beside.getHealth() + " motion " + front.getDeltaMovement());
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void continuousBlastsStopAtStone(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = ROW.south(14);
        h.setBlock(ROW.south(4), Blocks.GLASS_PANE);
        h.setBlock(ROW.south(6), Blocks.OAK_PLANKS);
        h.setBlock(ROW.south(7), Blocks.OAK_PLANKS);
        h.setBlock(ROW.south(9), Blocks.DIRT);
        h.setBlock(ROW.south(11), Blocks.GLASS);
        h.setBlock(wall, Blocks.STONE);
        var hidden = mob(h, 15);
        var s = fire(h, p);
        fly(h, s);
        for (int z : new int[]{4, 6, 7, 9, 11})
            h.assertTrue(h.getBlockState(ROW.south(z)).isAir(), "Unbroken soft layer " + z + " at " + s.tip());
        h.assertTrue(h.getBlockState(wall).is(Blocks.STONE) && Math.abs(s.tip().z - h.absolutePos(wall).getZ()) < .001
                && hidden.getHealth() == 20 && hidden.getDeltaMovement().length() < .001, "Hard wall leaked " + s.tip());
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void softWallDoesNotEndShot(GameTestHelper h) {
        var p = caster(h, SILENT);
        var target = mob(h, 10);
        for (int z = 4; z <= 8; z++) h.setBlock(ROW.south(z), Blocks.OAK_PLANKS);
        var s = fire(h, p);
        fly(h, s);
        h.assertTrue(target.getHealth() == 6 && Math.abs(s.tip().z - target.getBoundingBox().minZ) < .001,
                "Water stopped before first mob behind breakable wall: " + s.tip());
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void vetoAndContainerBlockTheJet(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = ROW.south(5);
        var hidden = mob(h, 8);
        Consumer<BlockEvent.BreakEvent> veto = e -> {
            if (e.getPlayer() == p && e.getPos().equals(h.absolutePos(wall))) e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try {
            for (var block : new net.minecraft.world.level.block.Block[]{Blocks.GLASS, Blocks.CHEST}) {
                h.setBlock(wall, block);
                var s = fire(h, p);
                fly(h, s);
                h.assertTrue(h.getBlockState(wall).is(block) && hidden.getHealth() == 20
                        && s.tip().z < hidden.getZ() - 2, "Broke protected wall or container " + block);
                s.discard();
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void directQuenchDoesNotFloodOrBlast(GameTestHelper h) {
        var p = caster(h, SILENT);
        var wall = ROW.south(6);
        h.setBlock(wall.below(), Blocks.SOUL_SOIL);
        h.setBlock(wall.east(), Blocks.GLASS);
        for (var block : new net.minecraft.world.level.block.Block[]{Blocks.FIRE, Blocks.SOUL_FIRE, Blocks.LAVA}) {
            h.setBlock(wall, block);
            var s = fire(h, p);
            fly(h, s);
            h.assertTrue(h.getBlockState(wall).is(block == Blocks.LAVA ? Blocks.OBSIDIAN : Blocks.AIR)
                    && h.getBlockState(wall.east()).is(Blocks.GLASS) && h.getBlockState(wall.north()).isAir()
                    && Math.abs(s.tip().z - h.absolutePos(wall).getZ()) < .001,
                    "Water Ball quench mismatch " + block + " at " + s.tip());
            s.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void sixteenStepsFromPalmAndNoRetarget(GameTestHelper h) {
        var p = caster(h, SILENT);
        var palm = CastAnchor.hand(p, 1, 1);
        var s = fire(h, p);
        p.setYRot(135);
        p.setXRot(50);
        for (int i = 1; i <= 16; ++i) {
            h.getLevel().tickNonPassenger(s);
            h.assertTrue(s.position().distanceTo(palm) < .001 && s.tip().z > palm.z
                    && Math.abs(s.tip().distanceTo(palm) - 2*i) < .001 && (s.stopped() >= 0) == (i == 16),
                    "Wrong range or release direction on step " + i + " at " + s.tip());
        }
        h.runAfterDelay(11, () -> {
            h.assertTrue(s.isRemoved(), "Water remained after splash");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void correctPalmParallaxAboveStoneLedge(GameTestHelper h) {
        var p = caster(h, SILENT);
        // Match the actual client scene. The lower bearing clips stone with the underside
        // of the jet. At the upper bearing both the aim and the full radius clear the lip.
        var target = h.spawn(EntityType.CREEPER, FEET.offset(0, 7, 14));
        target.setNoGravity(true);
        target.setNoAi(true);
        var lip = FEET.offset(0, 6, 13);
        for (int z = 0; z < 3; z++) h.setBlock(lip.south(z), Blocks.STONE_BRICKS);
        p.setXRot(-(float) Math.toDegrees(Math.atan(6.3 / 14)));
        var blocked = fire(h, p);
        fly(h, blocked);
        h.assertTrue(Math.abs(blocked.tip().z - h.absolutePos(lip).getZ()) < .001 && target.getHealth() == 20,
                "Lower bearing should clip the front of the ledge " + blocked.tip());
        blocked.discard();
        p.setXRot(-(float) Math.toDegrees(Math.atan(7.0 / 14)));
        var clear = fire(h, p);
        fly(h, clear);
        h.assertTrue(target.getHealth() == 6 && target.getBoundingBox().distanceToSqr(clear.tip()) < .00001,
                "High crosshair missed the mob above the ledge: " + clear.tip() + " health " + target.getHealth());
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void raisedVictimAndResistantTarget(GameTestHelper h) {
        var p = caster(h, SILENT);
        p.setXRot(-25);
        var mob = mob(h, 12);
        mob.setPos(p.getEyePosition().add(p.getLookAngle().scale(13)).add(0, -1, 0));
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        var s = fire(h, p);
        p.setXRot(35);
        fly(h, s);
        h.assertTrue(s.tip().y > p.getEyeY() + 4 && mob.getBoundingBox().distanceToSqr(s.tip()) < .00001
                && mob.getHealth() == 6 && mob.getDeltaMovement().length() < .001, "Missed raised mob " + s.tip());
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void castOnceAndPushFourBlocks(GameTestHelper h) {
        var p = caster(h, ChantMastery.EMPTY);
        for (int z = 0; z <= 16; z++) h.setBlock(FEET.south(z).below(), Blocks.STONE);
        var mob = mob(h, 6);
        mob.setNoAi(false);
        mob.setNoGravity(false);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        var start = mob.position();
        PlayerMana.set(p, 11);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "11 mana allowed Water Cannon");
        PlayerMana.fill(p);
        PlayerChants.start(p);
        advance(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100, "Early release spent mana");
        h.runAfterDelay(5, () -> {
            PlayerChants.start(p);
            advance(p, 160);
            h.assertTrue(p.getData(PlayerMana.MANA) == 88 && PlayerSpells.current(p).practice(Spell.School.WATER) == 1,
                    "Expected one practice and 12 mana spent");
            shot(h, p);
        });
        h.runAfterDelay(35, () -> {
            var travel = mob.position().subtract(start);
            System.out.println("Water Cannon ground travel " + travel);
            h.assertTrue(mob.getHealth() == 6 && Math.abs(travel.z - 4) < .25 && Math.abs(travel.x) < .1
                    && Math.abs(travel.y) < .05, "Grounded target lost four-block travel " + travel);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void cannonTimingsAndRecovery(GameTestHelper h) {
        for (int duration : new int[]{160, 60, 6}) {
            var p = caster(h, duration == 160 ? ChantMastery.EMPTY : duration == 60
                    ? new ChantMastery(THRESHOLD, THRESHOLD, 0) : SILENT);
            PlayerChants.start(p);
            advance(p, duration - 1);
            h.assertTrue(PlayerChants.active(p), "Cannon fired early " + duration);
            advance(p, 1);
            h.assertTrue(p.getData(PlayerMana.MANA) == 88 && !PlayerChants.active(p), "Bad duration " + duration);
            shot(h, p).discard();
            int cd = duration == 6 ? 20 : 10;
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Cannon recovery ended early");
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Cannon recovery too long");
                PlayerChants.interrupt(p, false);
                if (duration == 6) h.succeed();
            });
        }
    }
}
