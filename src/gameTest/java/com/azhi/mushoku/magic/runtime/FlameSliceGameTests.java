package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.azhi.mushoku.registry.ModItems;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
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
    public static void sliceBookBarCancelCostAndFirePractice(GameTestHelper h) {
        var p = caster(h);
        var hand = InteractionHand.MAIN_HAND;
        p.setItemInHand(hand, ModItems.WATER_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, ID) == SpellUiPackets.Outcome.WRONG_BOOK, "Wrong element");
        p.setItemInHand(hand, ModItems.FIRE_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, ResourceLocation.parse(Spell.BURNING_PLACE))
                == SpellUiPackets.Outcome.LEARNED, "Missing existing beginner");
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, ID) == SpellUiPackets.Outcome.LEARNED, "Requires practice");
        PlayerSpells.editBar(p, ID, true);
        PlayerSpells.select(p, Optional.empty());
        h.assertTrue(Spell.FLAME_SLICE.equals(PlayerSpells.current(p).selected()), "V missed the second beginner");
        PlayerMana.set(p, 7);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p) && blades(p).isEmpty(), "Seven mana launched a blade");
        PlayerMana.fill(p);
        chant(p, 99);
        PlayerChants.interrupt(p);
        h.assertTrue(blades(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 0, "Cancelled blade settled");
        chant(p, 100);
        h.assertTrue(blades(p).size() == 1 && p.getData(PlayerMana.MANA) == 92
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 1, "Full chant cost or practice");
        chant(p, 100);
        h.assertTrue(blades(p).size() == 2 && p.getData(PlayerMana.MANA) == 84
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 2, "Recast replaced the first blade");
        blades(p).forEach(FlameSliceEntity::discard);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void slicePracticeWindowsUseTheirOwnCooldowns(GameTestHelper h) {
        var shorter = caster(h);
        var silent = caster(h);
        for (var p : List.of(shorter, silent)) {
            p.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FIRE_BOOK.toStack());
            h.assertTrue(PlayerSpells.learnFromBook(p, InteractionHand.MAIN_HAND, ID)
                    == SpellUiPackets.Outcome.LEARNED, "Cannot learn Flame Slice first");
            var before = p == shorter ? new ChantMastery(THRESHOLD, 0, 0) : new ChantMastery(THRESHOLD, THRESHOLD, 0);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE, before));
            chant(p, p == shorter ? 40 : 5);
            PlayerChants.interrupt(p, true);
            var after = p == shorter ? new ChantMastery(THRESHOLD, 1, 0) : new ChantMastery(THRESHOLD, THRESHOLD, 1);
            h.assertTrue(blades(p).size() == 1 && p.getData(PlayerMana.MANA) == 92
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
    public static void slicePiercesOnlyTheTiltedEdgeOnce(GameTestHelper h) {
        var p = caster(h);
        var direct = target(h, 0, 0, 2.6);
        var low = target(h, 1.65, 0, 4);
        var high = target(h, -1.65, 1, 5);
        var behind = target(h, 0, 0, 8.5);
        var under = target(h, -1.65, 0, 4);
        var over = target(h, 1.65, 1.5, 5);
        var outside = target(h, 2.5, 0, 7);
        var resistant = target(h, 0, 0, 6);
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        var blade = launch(h, p);
        p.setYRot(90);
        int flashes = 0;
        for (int i = 0; i < 9; i++) {
            blade.tick();
            flashes += Integer.bitCount(blade.sparks());
            // Do not let vanilla immunity hide an extra hit on a straddling target.
            for (var target : List.of(direct, low, high, behind)) target.invulnerableTime = 0;
        }
        for (var target : List.of(direct, low, high, behind))
            h.assertTrue(target.getHealth() == 10 && !target.isOnFire(), "Wrong sweep hit at "
                    + target.position() + " health " + target.getHealth());
        for (var target : List.of(p, under, over, outside, resistant))
            h.assertTrue(target.getHealth() == target.getMaxHealth(), "Damage outside blade or through immunity");
        h.assertTrue(flashes == 4 && blade.stopped() >= 0 && blade.distance() == 10, "Missing sparks or range");
        blade.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void sliceTipOnThinPaneCutsOffTheWholeEdge(GameTestHelper h) {
        var p = caster(h);
        var pane = FEET.east().above().south(4);
        h.setBlock(pane, Blocks.GLASS_PANE);
        var before = target(h, 0, 0, 3.5);
        var after = target(h, 0, 0, 5);
        var blade = launch(h, p);
        for (int i = 0; i < 8; i++) blade.tick();
        h.assertTrue(blade.stopped() >= 0 && blade.distance() > 3.8 && blade.distance() < 4.4,
                "Off-axis pane failed to stop Flame Slice, distance=" + blade.distance());
        h.assertTrue(before.getHealth() == 10 && after.getHealth() == 20, "Incorrect order at pane");
        h.assertTrue(h.getBlockState(pane).is(Blocks.GLASS_PANE), "Pane destroyed");
        for (var pos : BlockPos.betweenClosed(FEET.west(2), FEET.east(2).south(10).above(3)))
            h.assertTrue(!h.getBlockState(pos).is(Blocks.FIRE), "Flame Slice placed fire");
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
            for (int i = 0; i < 8; i++) blade.tick();
            h.assertTrue(h.getBlockState(base.above()).isAir() && blade.distance() < 5
                    && shielded.getHealth() == 20, "Rising earth failed to block the blade");
            blade.discard();
        } finally {
            wall.close();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void sliceAimsVerticallyAndFadesAtTenBlocks(GameTestHelper h) {
        var p = caster(h);
        // Ten blocks from eye height plus the witness above must fit inside the template.
        for (int i = 1; i <= 12; i++) {
            var pos = FEET.above(i);
            h.assertTrue(h.getBlockState(pos).isAir(), "Vertical test lane blocked at " + pos
                    + " by " + h.getBlockState(pos));
        }
        p.setYRot(71);
        p.setXRot(-90);
        var above = target(h, 0, 5, 0);
        var beyond = target(h, 0, 12, 0);
        var blade = launch(h, p);
        for (int i = 0; i < 7; i++) blade.tick();
        h.assertTrue(above.getHealth() == 10 && beyond.getHealth() == 20 && blade.stopped() >= 0
                && Math.abs(blade.getY() - p.getEyeY() - 10) < .001, "Vertical cut did not stop at ten blocks, distance="
                        + blade.distance() + " hits=" + above.getHealth() + "/" + beyond.getHealth());
        h.runAfterDelay(7, () -> {
            h.assertTrue(blade.isRemoved(), "Expired blade survived");
            h.succeed();
        });
    }
}
