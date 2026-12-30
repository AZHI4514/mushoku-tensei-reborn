package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class IcicleFieldGameTests {
    private static final BlockPos CENTER = new BlockPos(12, 4, 15);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "FieldCaster"));
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.ICICLE_FIELD));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER.north(10))));
        p.setYRot(0);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 10)));
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
            h.setBlock(CENTER.offset(x, -1, z), Blocks.STONE);
        return p;
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static boolean ice(GameTestHelper h, BlockPos pos) {
        return h.getBlockState(pos).is(ModBlocks.FIELD_ICE.get());
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 510)
    public static void fieldOpensOutwardsThenThawsOnce(GameTestHelper h) {
        var p = caster(h);
        chant(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(!ice(h, CENTER) && p.getData(PlayerMana.MANA) == 100, "Cancelled field started");
        chant(p, 160);
        h.assertTrue(ice(h, CENTER) && !ice(h, CENTER.east()) && p.getData(PlayerMana.MANA) == 88
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Wrong first ring or cost");
        p.setYRot(180);
        h.runAfterDelay(5, () -> h.assertTrue(ice(h, CENTER.east(2)) && !ice(h, CENTER.east(5)), "Front jumped"));
        h.runAfterDelay(15, () -> {
            int columns = 0;
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
                var foot = CENTER.offset(x, 0, z);
                boolean inside = x * x + z * z <= 36;
                h.assertTrue(ice(h, foot) == inside && ice(h, foot.above()) == inside && !ice(h, foot.above(5)),
                        "Footprint mismatch at " + foot);
                if (inside) columns++;
            }
            h.assertTrue(columns == 113 && ice(h, CENTER.above(4)), "Incomplete cap");
            h.setBlock(CENTER.east(), Blocks.GOLD_BLOCK);
        });
        h.runAfterDelay(479, () -> h.assertTrue(ice(h, CENTER.south(6)), "Thawed before 24 seconds"));
        h.runAfterDelay(482, () -> {
            for (var pos : BlockPos.betweenClosed(CENTER.offset(-6, 0, -6), CENTER.offset(6, 4, 6)))
                h.assertTrue(!ice(h, pos), "Stranded ice " + pos);
            h.assertTrue(h.getBlockState(CENTER.east()).is(Blocks.GOLD_BLOCK)
                    && h.getBlockState(CENTER.below()).is(Blocks.STONE), "Thaw damaged terrain");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void fieldPinsMobArrowAndDropUntilDugOut(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(0);
        var mob = h.spawn(EntityType.VILLAGER, CENTER);
        mob.setNoAi(true);
        var level = h.getLevel();
        var foot = Vec3.atBottomCenterOf(h.absolutePos(CENTER));
        mob.setPos(foot);
        var arrow = EntityType.ARROW.create(level);
        arrow.setPos(foot.add(1, .4, 0));
        arrow.setNoGravity(true);
        level.addFreshEntity(arrow);
        var item = new ItemEntity(level, foot.x - 1, foot.y + .25, foot.z, new ItemStack(Items.DIAMOND));
        item.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(item);
        h.assertTrue(IcicleFieldCast.activate(p) && ice(h, CENTER), "Did not lock on a mob");
        h.runAfterDelay(16, () -> {
            for (var e : java.util.List.of(mob, arrow, item)) {
                var start = e.position();
                h.assertTrue(FieldFreeze.trapped(e), "Not encased: " + e);
                e.setDeltaMovement(0, .18, 0);
                level.tickNonPassenger(e);
                h.assertTrue(start.equals(e.position()), "Frozen entity moved: " + e);
            }
            h.assertTrue(mob.getHealth() == mob.getMaxHealth() && !mob.isInWall(), "Freeze caused suffocation");
            for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++)
                level.destroyBlock(h.absolutePos(CENTER.offset(x, y, 0)), false);
            h.assertTrue(!FieldFreeze.trapped(mob) && !FieldFreeze.trapped(arrow) && !FieldFreeze.trapped(item),
                    "Mining left a hidden restraint");
            var at = arrow.position();
            level.tickNonPassenger(arrow);
            h.assertTrue(arrow.getY() > at.y, "Freed arrow did not resume");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void fieldMissAndDeniedPlacementDoNotCharge(GameTestHelper h) {
        var p = caster(h);
        p.setXRot(-90);
        h.setBlock(CENTER.north(10).above(5), Blocks.STONE);
        h.assertTrue(IcicleFieldCast.aim(p) == null, "Ceiling counted as ground");
        chant(p, 160);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100, "Charged for sky");
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 10)));
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
            if (event.getEntity() == p) {
                seen[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            chant(p, 160);
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
        }
        h.assertTrue(seen[0] && !ice(h, CENTER) && !FieldIceData.get(h.getLevel()).owns(h.absolutePos(CENTER))
                && p.getData(PlayerMana.MANA) == 100 && PlayerSpells.current(p).practice(Spell.School.WATER) == 0,
                "Veto did not roll back field, charge and practice");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void fieldAvoidsCasterAndWalls(GameTestHelper h) {
        var p = caster(h);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER.north(4))));
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 4)));
        for (int z = -6; z <= 6; z++) for (int y = 0; y < 5; y++)
            h.setBlock(CENTER.offset(2, y, z), Blocks.OBSIDIAN);
        h.assertTrue(p.getEyePosition().add(p.getLookAngle().scale(32)).y < h.getLevel().getMinBuildHeight(),
                "Invalid regression setup: end above minimum build height");
        h.assertTrue(h.absolutePos(CENTER).equals(IcicleFieldCast.aim(p)), "Near ground rejected by distant endpoint");
        h.assertTrue(IcicleFieldCast.activate(p), "No centre");
        h.runAfterDelay(15, () -> {
            h.assertTrue(!FieldFreeze.trapped(p) && !ice(h, CENTER.north(4).above())
                    && ice(h, CENTER.north(4).east()), "Caster caught or neighbouring ice missing");
            h.assertTrue(ice(h, CENTER.east()) && !ice(h, CENTER.east(3))
                    && h.getBlockState(CENTER.east(2)).is(Blocks.OBSIDIAN), "Spread through wall");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void fieldHeatHandFreesPlayerWithoutFlooding(GameTestHelper h) {
        var p = caster(h);
        var at = h.absolutePos(CENTER);
        var trapped = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Iced"));
        trapped.setPos(Vec3.atBottomCenterOf(at));
        h.assertTrue(IcicleFieldCast.activate(p), "No ice");
        trapped.setDeltaMovement(.1, .2, .3);
        FieldFreeze.before(new PlayerTickEvent.Pre(trapped));
        h.assertTrue(FieldFreeze.trapped(trapped) && trapped.getDeltaMovement().equals(Vec3.ZERO),
                "Player movement not stopped");
        p.setPos(Vec3.atBottomCenterOf(at.north(3)));
        p.setXRot(0);
        h.assertTrue(HeatHandCast.melt(p).isPresent() && !FieldFreeze.trapped(trapped), "Heat did not rescue");
        h.assertTrue(h.getBlockState(CENTER).isAir() && h.getBlockState(CENTER.above()).isAir(),
                "Heat left water in former air");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", batch = "field_heat")
    public static void oneHeatCastRestoresOnlyPermanentWaterAndVaporizesSnow(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var at = h.absolutePos(CENTER);
        var temporary = CENTER.east(2);
        h.setBlock(CENTER, Blocks.WATER);
        h.setBlock(temporary, Blocks.WATER);
        FloodWater.get(level).hold(h.absolutePos(temporary), level.getGameTime());
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight() - .85, 10)));
        h.assertTrue(IcicleFieldCast.activate(p), "Field did not start on the natural source");
        h.runAfterDelay(24, () -> {
            var data = FieldIceData.get(level);
            h.assertTrue(ice(h, CENTER) && ice(h, CENTER.above()) && ice(h, temporary)
                    && data.owns(at) && data.owns(h.absolutePos(temporary)), "Both sources and air must first freeze");
            // Aim at the field from inside it. Put ordinary ice and snow in the same thaw sphere.
            p.setPos(Vec3.atBottomCenterOf(at.north(1)));
            p.setXRot(0);
            var snow = CENTER.west(2);
            var ordinary = CENTER.west(3);
            h.setBlock(snow, Blocks.SNOW_BLOCK);
            h.setBlock(snow.above(), Blocks.SNOW);
            h.setBlock(snow.south(), Blocks.POWDER_SNOW);
            h.setBlock(ordinary, Blocks.BLUE_ICE);
            h.assertTrue(FieldFreeze.trapped(p), "Rescue needs a trapped player");
            p.setTicksFrozen(40);
            h.assertTrue(HeatHandCast.activate(p) && !FieldFreeze.trapped(p) && p.getTicksFrozen() == 0,
                    "Heat did not free the player");
            h.assertTrue(h.getBlockState(CENTER).getFluidState().isSource()
                    && h.getBlockState(ordinary).getFluidState().isSource(), "Lost natural water or melted blue ice");
            h.assertTrue(h.getBlockState(CENTER.above()).isAir() && h.getBlockState(temporary).isAir(),
                    "Field ice turned air or temporary flood water into permanent water");
            h.assertTrue(h.getBlockState(snow).isAir() && h.getBlockState(snow.above()).isAir()
                    && h.getBlockState(snow.south()).isAir(), "Snow survived or made water during a field rescue");
            h.assertTrue(!data.owns(at) && !data.owns(h.absolutePos(temporary)) && ice(h, CENTER.south(5)),
                    "Thaw retained ownership or erased the far edge of the field");
            HeatHandCast.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", batch = "field_reload")
    public static void fieldSourceAndOverlapsSurviveSave(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var source = h.absolutePos(CENTER);
        h.setBlock(CENTER, Blocks.WATER);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight() - .85, 10)));
        h.assertTrue(IcicleFieldCast.activate(p) && ice(h, CENTER), "Source did not freeze");
        var data = FieldIceData.get(level);
        long now = level.getGameTime();
        data.extend(source, now + 510);
        var copy = FieldIceData.load(data.save(new CompoundTag(), level.registryAccess()));
        h.assertTrue(copy.owns(source) && copy.thawed(source, false).is(Blocks.WATER)
                && copy.thawed(source.above(), false).isAir() && copy.thawed(source, true).isAir(),
                "Saved field lost the source/air distinction");
        copy.thaw(level, now + 480);
        h.assertTrue(ice(h, CENTER) && h.getBlockState(CENTER.above()).isAir(), "First expiry erased renewal");
        copy.thaw(level, now + 510);
        h.assertTrue(h.getBlockState(CENTER).is(Blocks.WATER) && !copy.owns(source), "Source not restored");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", batch = "field_range")
    public static void fieldGroundRangeAndSky(GameTestHelper h) {
        var p = caster(h);
        var ground = h.absolutePos(CENTER);
        p.setPos(Vec3.atBottomCenterOf(ground));
        p.setXRot(-90);
        h.assertTrue(IcicleFieldCast.aim(p) == null, "Empty sky created field");
        p.setXRot(90);
        p.setPos(p.position().add(0, 32 - (double) p.getEyeHeight(), 0));
        h.assertTrue(p.getEyeY() - ground.getY() == 32 && ground.equals(IcicleFieldCast.aim(p)),
                "Missed exact 32-block ground endpoint");
        p.setPos(p.position().add(0, .001, 0));
        h.assertTrue(IcicleFieldCast.aim(p) == null, "Accepted ground beyond 32");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void fieldShortAndSilentTiming(GameTestHelper h) {
        var p = caster(h);
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        chant(p, 5);
        h.assertTrue(!ice(h, CENTER), "Early silent field");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(ice(h, CENTER) && p.getData(PlayerMana.MANA) == 88, "Bad silent timing");
        h.runAfterDelay(19, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Silent cooldown too short");
        });
        h.runAfterDelay(20, () -> {
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                    new ChantMastery(THRESHOLD, THRESHOLD, 0)));
            chant(p, 59);
            h.assertTrue(PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 88, "Early shortened field");
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(p.getData(PlayerMana.MANA) == 76, "Bad shortened timing or overlapping target");
            h.succeed();
        });
    }
}
