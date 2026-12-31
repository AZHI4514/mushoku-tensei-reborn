package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class FlameSliceGameTests {
    private static final BlockPos FEET = new BlockPos(7, 4, 2);
    private static final ResourceLocation ID = ResourceLocation.parse(Spell.FLAME_SLICE);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SliceCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static List<FlameSliceEntity> blades(ServerPlayer p) {
        return p.level().getEntitiesOfClass(FlameSliceEntity.class, p.getBoundingBox().inflate(14),
                blade -> blade.getOwner() == p);
    }

    private static FlameSliceEntity launch(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(FlameSliceEntity.launch(p), "Failed to launch Flame Slice");
        var shots = blades(p);
        h.assertTrue(shots.size() == 1, "Expected one blade");
        return shots.getFirst();
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    @GameTest(template = "gametest_fortress")
    public static void sliceGrantBarCancelCostAndFirePractice(GameTestHelper h) {
        var p = caster(h);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.BURNING_PLACE));
        SpellCommands.grant(p, SpellData.catalog().find(Spell.FLAME_SLICE));
        PlayerSpells.editBar(p, ID, true);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.FLAME_SLICE.equals(PlayerSpells.current(p).selected()), "V missed the second beginner");
        PlayerMana.set(p, 3);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p) && blades(p).isEmpty(), "Three mana launched a blade");
        PlayerMana.fill(p);
        chant(p, 99);
        PlayerChants.interrupt(p);
        h.assertTrue(blades(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 0, "Cancelled blade settled");
        chant(p, 100);
        h.assertTrue(blades(p).size() == 1 && p.getData(PlayerMana.MANA) == 96
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 1, "Full chant cost or practice");
        chant(p, 100);
        h.assertTrue(blades(p).size() == 2 && p.getData(PlayerMana.MANA) == 92
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 2, "Recast replaced the first blade");
        blades(p).forEach(FlameSliceEntity::discard);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void slicePracticeWindowsUseTheirOwnCooldowns(GameTestHelper h) {
        var shorter = caster(h);
        var silent = caster(h);
        for (var p : List.of(shorter, silent)) {
            SpellCommands.grant(p, SpellData.catalog().find(Spell.FLAME_SLICE));
            var before = p == shorter ? new ChantMastery(THRESHOLD, 0, 0) : new ChantMastery(THRESHOLD, THRESHOLD, 0);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE, before));
            chant(p, p == shorter ? 40 : 5);
            PlayerChants.interrupt(p, true);
            var after = p == shorter ? new ChantMastery(THRESHOLD, 1, 0) : new ChantMastery(THRESHOLD, THRESHOLD, 1);
            h.assertTrue(blades(p).size() == 1 && p.getData(PlayerMana.MANA) == 96
                    && PlayerSpells.current(p).mastery(Spell.School.FIRE).equals(after), "Wrong practice window");
            blades(p).forEach(FlameSliceEntity::discard);
            int cd = p == shorter ? 4 : 10;
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Released before cooldown " + cd);
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Cooldown exceeded " + cd);
                PlayerChants.interrupt(p, false);
                if (p == silent) h.succeed();
            });
        }
    }

    private static LivingEntity target(GameTestHelper h, double x, double y, double z) {
        var villager = h.spawn(EntityType.VILLAGER, FEET);
        villager.setNoAi(true);
        villager.setNoGravity(true);
        villager.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)).add(x, y, z));
        return villager;
    }

    @GameTest(template = "gametest_fortress")
    public static void slicePiercesBothLevelTipsOnce(GameTestHelper h) {
        var p = caster(h);
        var direct = target(h, 0, 0, 2.6);
        var left = target(h, 1.95, 0, 4);
        var right = target(h, -1.95, 0, 5);
        var behind = target(h, 0, 0, 8.5);
        var under = target(h, 1.65, -.7, 4);
        var over = target(h, -1.65, 1.95, 5);
        var outside = target(h, 2.5, 0, 7);
        var resistant = target(h, 0, 0, 6);
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        var blade = launch(h, p);
        p.setYRot(90);
        int flashes = 0;
        // Stop sampling at ten blocks, before the back wall of this 15-block template.
        for (int i = 0; i < 7; i++) {
            h.getLevel().tickNonPassenger(blade);
            flashes += Integer.bitCount(blade.sparks());
            // Do not let vanilla immunity hide an extra hit on a straddling target.
            for (var target : List.of(direct, left, right, behind)) target.invulnerableTime = 0;
        }
        for (var target : List.of(direct, left, right, behind))
            h.assertTrue(target.getHealth() == 15 && !target.isOnFire(), "Wrong sweep hit at "
                    + target.position() + " health " + target.getHealth());
        for (var target : List.of(p, under, over, outside, resistant))
            h.assertTrue(target.getHealth() == target.getMaxHealth(), "Damage outside blade or through immunity");
        h.assertTrue(flashes == 4 && blade.stopped() < 0 && blade.distance() == 10,
                "Expected four sparks in ten blocks, got " + flashes + " by " + blade.distance());
        blade.discard();
        h.succeed();
    }

    private static void travel(GameTestHelper h, FlameSliceEntity blade, int ticks) {
        for (int i = 0; i < ticks && blade.stopped() < 0 && !blade.isRemoved(); i++)
            h.getLevel().tickNonPassenger(blade);
        h.assertTrue(!blade.isRemoved(), "Blade disappeared during travel");
    }

    @GameTest(template = "gametest_fortress")
    public static void slicePassesPartialBlocksButStopsAtDoubleSlab(GameTestHelper h) {
        var p = caster(h);
        var row = FEET.above();
        var slab = Blocks.STONE_SLAB.defaultBlockState();
        h.setBlock(row.south(2), slab.setValue(SlabBlock.TYPE, SlabType.TOP));
        h.setBlock(row.south(3), Blocks.STONE_STAIRS);
        h.setBlock(row.south(4), Blocks.OAK_FENCE);
        h.setBlock(row.south(5), Blocks.GLASS_PANE);
        h.setBlock(row.south(5).east(), Blocks.GLASS_PANE);
        h.setBlock(row.south(9), slab.setValue(SlabBlock.TYPE, SlabType.DOUBLE));
        var before = target(h, 0, 0, 7);
        var after = target(h, 0, 0, 10);
        var blade = launch(h, p);
        travel(h, blade, 9);
        h.assertTrue(before.getHealth() == 15, "Partial blocks cut off the blade at " + blade.distance());
        h.assertTrue(blade.stopped() >= 0 && Math.abs(blade.distance() - 8.41) < .001
                && after.getHealth() == 20, "Double slab failed to block at its front face");
        h.assertTrue(h.getBlockState(row.south(5)).is(Blocks.GLASS_PANE)
                && h.getBlockState(row.south(9)).getValue(SlabBlock.TYPE) == SlabType.DOUBLE, "Block destroyed");
        for (var pos : BlockPos.betweenClosed(FEET.west(2), FEET.east(2).south(10).above(3)))
            h.assertTrue(!h.getBlockState(pos).is(Blocks.FIRE), "Flame Slice placed fire");
        blade.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void sliceFitsOneHighThreeWideWithoutHittingThroughJambs(GameTestHelper h) {
        var p = caster(h);
        var gap = FEET.south(5).above();
        for (int x = -3; x <= 3; x++) for (int y = -1; y <= 1; y++) {
            if (y != 0 || Math.abs(x) > 1) h.setBlock(gap.offset(x, y, 0), Blocks.STONE);
        }
        var open = target(h, 1.95, 0, 3);
        var through = target(h, 0, 0, 8);
        var left = target(h, 2, 0, 8);
        var right = target(h, -2, 0, 8);
        var blade = launch(h, p);
        travel(h, blade, 7);
        h.assertTrue(blade.stopped() < 0 && through.getHealth() == 15,
                "Centred 1-high 3-wide passage blocked at " + blade.distance());
        h.assertTrue(open.getHealth() == 15 && left.getHealth() == 20 && right.getHealth() == 20,
                "Blade tips lost width in the open or hit through a solid jamb");
        blade.discard();

        h.setBlock(gap.east(), Blocks.GLASS);
        var twoWide = target(h, 0, 0, 7);
        blade = launch(h, p);
        travel(h, blade, 7);
        h.assertTrue(blade.stopped() < 0 && twoWide.getHealth() == 15,
                "A glass jamb blocked a clear two-wide opening");
        blade.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void slicePassesOffCentreOneBlockHoleButNotItsSides(GameTestHelper h) {
        var p = caster(h);
        var gap = FEET.south(5).above();
        for (int x = -3; x <= 3; x++) for (int y = -1; y <= 1; y++) {
            if (x != 0 || y != 0) h.setBlock(gap.offset(x, y, 0), Blocks.STONE);
        }
        p.setPos(p.position().add(.4, 0, 0));
        var through = target(h, .4, 0, 8);
        // Both side targets are inside the old three-wide unobstructed strip.
        var left = target(h, -1, 0, 8);
        var right = target(h, 1, 0, 8);
        var blade = launch(h, p);
        travel(h, blade, 7);
        h.assertTrue(blade.stopped() < 0 && blade.distance() == 10 && through.getHealth() == 15,
                "Off-centre 1x1 shot blocked at " + blade.distance() + ", health " + through.getHealth());
        h.assertTrue(left.getHealth() == 20 && right.getHealth() == 20,
                "Hit through 1x1 side wall: " + left.getHealth() + "/" + right.getHealth());
        blade.discard();

        h.setBlock(gap, Blocks.GLASS);
        var protectedTarget = target(h, .4, 0, 7);
        blade = launch(h, p);
        travel(h, blade, 7);
        h.assertTrue(blade.stopped() >= 0 && blade.distance() > 4 && blade.distance() < 5
                && protectedTarget.getHealth() == 20 && h.getBlockState(gap).is(Blocks.GLASS),
                "Full glass in the 1x1 opening failed to stop the blade");
        blade.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void sliceCannotSpawnPastAFaceOrPierceRisingEarth(GameTestHelper h) {
        var p = caster(h);
        var face = FEET.south().above();
        h.setBlock(face, Blocks.STONE);
        var blade = launch(h, p);
        h.assertTrue(blade.stopped() >= 0 && blade.distance() < .5 && h.getBlockState(face).is(Blocks.STONE),
                "Launch skipped immediate wall");
        blade.discard();
        h.setBlock(face, Blocks.AIR);
        var base = FEET.south(6);
        var rise = new EarthRise(h.getLevel().dimension().location(), UUID.randomUUID(),
                h.absolutePos(base), Direction.SOUTH, EarthRise.Form.LANCE, 0,
                LancePlan.COLUMNS, 0, LancePlan.TICKS, ChantPackets.Phase.CHANTING);
        var wall = new EarthCollision(h.getLevel(), rise);
        try {
            wall.update(LancePlan.TICKS - 1);
            var shielded = target(h, 0, 0, 8);
            blade = launch(h, p);
            travel(h, blade, 8);
            h.assertTrue(h.getBlockState(base.above()).isAir() && blade.distance() < 5
                    && shielded.getHealth() == 20, "Rising earth failed to block the blade");
            blade.discard();
        } finally {
            wall.close();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void sliceLocksTheEyeRayAtRelease(GameTestHelper h) {
        for (int pitch : new int[]{-35, 25, -90, 90}) {
            var p = caster(h);
            SpellCommands.grant(p, SpellData.catalog().find(Spell.FLAME_SLICE));
            chant(p, 99);
            p.setYRot(-37);
            p.setXRot(pitch);
            var expected = p.getEyePosition().add(p.getLookAngle().scale(3.75));
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            var blade = blades(p).getFirst();
            p.setYRot(0);
            p.setXRot(0);
            travel(h, blade, 2);
            h.assertTrue(blade.distance() == 3.75 && blade.position().closerThan(expected, .001),
                    "Flame Slice missed release crosshair at " + pitch + ": " + blade.position() + " vs " + expected);
            blade.discard();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void sliceClimbsThroughOneBlockHoleButNotItsJambs(GameTestHelper h) {
        var p = caster(h);
        p.setXRot((float) -Math.toDegrees(Math.atan(.36)));
        var gap = FEET.south(5).above(3);
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 1; y++) {
            if (x != 0 || y != 0) h.setBlock(gap.offset(x, y, 0), Blocks.STONE);
        }
        var through = target(h, 0, 3.8, 8);
        var flank = target(h, 1, 3.8, 8);
        var low = target(h, 0, 0, 3);
        var blade = launch(h, p);
        travel(h, blade, 7);
        h.assertTrue(blade.distance() == 10 && through.getHealth() == 15
                && flank.getHealth() == 20 && low.getHealth() == 20, "Inclined 1x1 path or cover lost");
        blade.discard();
        h.setBlock(gap, Blocks.GLASS);
        var blocked = launch(h, p);
        travel(h, blocked, 7);
        h.assertTrue(blocked.stopped() >= 0 && blocked.distance() > 4.5 && blocked.distance() < 5,
                "Oblique centre ray ignored a solid block");
        blocked.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void sliceSendsPitchWithoutShiftingTrackingSlots(GameTestHelper h) {
        var p = caster(h);
        p.setYRot(-90);
        p.setXRot(-30);
        h.setBlock(FEET.east().above(), Blocks.STONE);
        var blade = launch(h, p);
        h.assertTrue(blade.stopped() >= 0 && blade.sparks() != 0, "Missing impact sample");
        // A player entering tracking range receives only values that differ from defaults.
        var data = blade.getEntityData().getNonDefaultValues();
        int yaw = data.stream().filter(v -> v.value().equals(-90f)).findFirst().orElseThrow().id();
        h.assertTrue(data.stream().anyMatch(v -> v.id() == yaw + 1 && v.value().equals(-30f))
                && data.stream().anyMatch(v -> v.id() == yaw + 2 && v.value().equals((float) blade.distance()))
                && data.stream().anyMatch(v -> v.id() == yaw + 3 && v.value().equals(blade.stopped()))
                && data.stream().anyMatch(v -> v.id() == yaw + 4 && v.value().equals(blade.sparks())),
                "Missing pitch or Flame Slice tracking IDs shifted: " + data);
        blade.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void sliceStopsAtExactlyTwentyFourAndFades(GameTestHelper h) {
        var p = caster(h);
        var distant = target(h, 0, 0, 18);
        // A villager is 0.6 blocks wide. Its near face, not its centre, must be in range.
        var last = target(h, 0, 0, 24.25);
        var beyond = target(h, 0, 0, 24.301);
        var blade = launch(h, p);
        travel(h, blade, 18);
        h.assertTrue(blade.stopped() < 0 && blade.distance() == 23.75 && distant.getHealth() == 15
                && last.getHealth() == 20, "Expected 23.75 before last step, got " + blade.distance());
        travel(h, blade, 1);
        h.assertTrue(blade.stopped() >= 0 && blade.distance() == 24 && Math.abs(blade.getZ() - p.getZ() - 24) < .0001,
                "Final step exceeded 24 blocks: " + blade.distance());
        h.assertTrue(last.getHealth() == 15 && beyond.getHealth() == 20, "Wrong damage across 24-block plane");
        h.runAfterDelay(5, () -> h.assertTrue(!blade.isRemoved(), "Blade faded early"));
        h.runAfterDelay(7, () -> {
            h.assertTrue(blade.isRemoved(), "Expired blade survived");
            h.succeed();
        });
    }
}
