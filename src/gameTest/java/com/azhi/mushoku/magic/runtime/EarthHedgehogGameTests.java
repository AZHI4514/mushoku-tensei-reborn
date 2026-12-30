package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class EarthHedgehogGameTests {
    private static final BlockPos FEET = new BlockPos(13, 5, 5);
    private static final BlockPos CENTRE = FEET.south(9);
    private static final ResourceLocation ID = ResourceLocation.parse(Spell.HEDGEHOG);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ThornCaster"));
        SpellTestContent.prepareCaster(p);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FEET)));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static EarthHedgehogEntity single(GameTestHelper h, ServerPlayer p) {
        var shots = h.getLevel().getEntitiesOfClass(EarthHedgehogEntity.class,
                p.getBoundingBox().inflate(4), f -> f.getOwner() == p);
        h.assertTrue(shots.size() == 1, "Expected one stone, got " + shots.size());
        return shots.getFirst();
    }

    private static void tick(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    @GameTest(template = "gametest_exodus")
    public static void hedgehogGrantAndFullCast(GameTestHelper h) {
        var p = caster(h);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.HEDGEHOG));
        var entry = SpellView.of(SpellData.catalog(), PlayerSpells.current(p)).find(Spell.HEDGEHOG).orElseThrow();
        h.assertTrue(entry.school() == Spell.School.EARTH && entry.rank() == Spell.Rank.ADVANCED && entry.learned()
                && entry.mana() == 25 && entry.chantTicks() == 240 && entry.recoveryTicks() == 20, "Wrong panel entry");
        PlayerSpells.editBar(p, ID, false);
        PlayerSpells.editBar(p, ID, true);
        PlayerSpells.select(p, Optional.of(ID));
        PlayerChants.start(p);
        tick(p, 239);
        h.assertTrue(PlayerChants.active(p), "Full cast ended early");
        PlayerChants.interrupt(p);
        h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0
                && h.getLevel().getEntitiesOfClass(EarthHedgehogEntity.class, p.getBoundingBox().inflate(4)).isEmpty(),
                "Cancel launched a stone or charged the caster");
        PlayerChants.start(p);
        tick(p, 240);
        h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 75
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 1, "Payment or practice");
        single(h, p).discard();
        h.runAfterDelay(19, () -> checkRecovery(h, p, false));
        h.runAfterDelay(20, () -> {
            checkRecovery(h, p, true);
            h.succeed();
        });
    }

    private static void checkRecovery(GameTestHelper h, ServerPlayer p, boolean ready) {
        PlayerChants.start(p);
        h.assertTrue(PlayerChants.active(p) == ready, "Wrong cooldown for " + PlayerSpells.current(p).mastery(Spell.School.EARTH));
        if (ready) PlayerChants.interrupt(p, false);
    }

    @GameTest(template = "gametest_exodus_sky")
    public static void hedgehogMasteryAndExactMiss(GameTestHelper h) {
        for (int time : new int[]{100, 8}) {
            var p = caster(h);
            p.setXRot(-90);
            SpellCommands.grant(p, SpellData.catalog().find(Spell.HEDGEHOG));
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH,
                    new ChantMastery(THRESHOLD, THRESHOLD, time == 8 ? THRESHOLD : 0)));
            PlayerChants.start(p);
            tick(p, time - 1);
            h.assertTrue(PlayerChants.active(p), "Early release for " + time);
            tick(p, 1);
            var shot = single(h, p);
            h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 75, "Wrong timing or cost");
            for (int i = 1; i < 31; i++) shot.tick();
            h.assertTrue(!shot.isRemoved() && shot.field() == null, "Shot disappeared before 48 blocks");
            shot.tick();
            h.assertTrue(shot.isRemoved() && shot.field() == null
                    && Math.abs(shot.getBoundingBox().getCenter().distanceTo(p.getEyePosition()) - 48) < .001,
                    "Miss must expire at 48 without spikes");
            int cd = time == 8 ? 40 : 20;
            h.runAfterDelay(cd - 1, () -> checkRecovery(h, p, false));
            h.runAfterDelay(cd, () -> checkRecovery(h, p, true));
        }
        h.runAfterDelay(41, h::succeed);
    }

    private static void floor(GameTestHelper h) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
            h.setBlock(CENTRE.offset(x, -1, z), Blocks.STONE);
    }

    private static LivingEntity pig(GameTestHelper h, BlockPos at) {
        var pig = h.spawn(EntityType.PIG, at);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.setHealth(100);
        return pig;
    }

    @GameTest(template = "gametest_exodus")
    public static void hedgehogEruptsUnderThePrisonerInsteadOfAtTheWall(GameTestHelper h) {
        floor(h);
        var p = caster(h);
        p.setXRot(6);
        var target = pig(h, CENTRE);
        var seal = ConfinementGameTests.seal(h, target.position(), UUID.randomUUID());
        h.assertTrue(EarthHedgehogEntity.launch(p), "No stone");
        var shot = single(h, p);
        h.onEachTick(() -> target.invulnerableTime = 0);
        h.runAfterDelay(22, () -> {
            try {
                var field = shot.field();
                h.assertTrue(field != null && !field.spikes().isEmpty()
                        && field.origin().closerThan(target.position(), 1),
                        "Hedgehog did not erupt under prisoner, stone offset " + (shot.getZ() - target.getZ()));
                h.assertTrue(target.getHealth() == 80 && seal.equals(ConfinementData.inside(target)),
                        "Expected one 20-point hit in intact seal, health " + target.getHealth());
            } finally {
                ConfinementGameTests.remove(h, seal);
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void hedgehogPiercesGroupOnceAndLeavesGroundIntact(GameTestHelper h) {
        floor(h);
        var p = caster(h);
        p.setXRot(6);
        var direct = pig(h, CENTRE);
        var nearby = pig(h, CENTRE.east(3));
        var outside = pig(h, CENTRE.west(6));
        var behind = pig(h, CENTRE.south(3));
        var overhead = pig(h, CENTRE.above(5));
        for (int x = -4; x <= 4; x++) for (int y = 0; y <= 4; y++)
            h.setBlock(CENTRE.offset(x, y, 2), Blocks.GLASS);
        h.assertTrue(EarthHedgehogEntity.launch(p), "No stone");
        var shot = single(h, p);
        h.assertTrue(shot.field() == null && direct.getHealth() == 100, "Premature eruption");
        h.runAfterDelay(8, () -> {
            var field = shot.field();
            h.assertTrue(field != null && field.spikes().size() >= 60, "Missing dense burst");
            h.assertTrue(shot.getZ() < direct.getZ() && shot.getZ() > direct.getZ() - 1, "Ignored first mob");
            h.assertTrue(field.equals(HedgehogField.decode(field.encode())), "Late viewer sees a different field");
        });
        h.onEachTick(() -> {
            // Do not let vanilla invulnerability mask multiple needles or successive ticks.
            direct.invulnerableTime = nearby.invulnerableTime = 0;
        });
        h.runAfterDelay(22, () -> {
            h.assertTrue(direct.getHealth() == 80 && nearby.getHealth() == 80,
                    "Expected one 20-point hit per mob, got " + direct.getHealth() + " and " + nearby.getHealth());
            h.assertTrue(behind.getHealth() == 100 && outside.getHealth() == 100 && overhead.getHealth() == 100,
                    "Pierced cover, range limit or air above the tips");
            h.assertTrue(h.getBlockState(CENTRE.below()).is(Blocks.STONE) && h.getBlockState(CENTRE.south(2)).is(Blocks.GLASS)
                    && h.getBlockState(CENTRE).isAir(), "Changed terrain");
        });
        h.runAfterDelay(46, () -> {
            h.assertTrue(shot.isRemoved(), "Expired field remains");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void hedgehogStopsAtPaneAndRespectsBothSides(GameTestHelper h) {
        floor(h);
        var p = caster(h);
        for (int x = -5; x <= 5; x++) for (int y = 0; y < 5; y++)
            h.setBlock(CENTRE.offset(x, y, 0), Blocks.GLASS_PANE);
        var near = pig(h, CENTRE.north(2).west(2));
        var far = pig(h, CENTRE.south(2));
        EarthHedgehogEntity.launch(p);
        var shot = single(h, p);
        h.runAfterDelay(20, () -> {
            double z = h.absolutePos(CENTRE).getZ();
            h.assertTrue(shot.field() != null && shot.getZ() > z && shot.getZ() < z + .5, "Skipped thin collision");
            h.assertTrue(near.getHealth() == 80 && far.getHealth() == 100, "Spikes crossed pane or missed near side");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void hedgehogUsesRealFloorAndClipsCeilings(GameTestHelper h) {
        floor(h);
        var pos = Vec3.atBottomCenterOf(h.absolutePos(CENTRE));
        var open = HedgehogField.place(h.getLevel(), pos.add(0, .1, 0), 17);
        h.assertTrue(open.spikes().size() >= 97, "Lost spikes on an open floor");
        var high = HedgehogField.place(h.getLevel(), pos.add(0, 6, 0), 17);
        h.assertTrue(high.spikes().isEmpty(), "Floating spikes in midair");
        h.setBlock(CENTRE.above(2), Blocks.GLASS);
        h.setBlock(CENTRE.east(2), Blocks.STONE);
        h.setBlock(CENTRE.west(2).below(), Blocks.AIR);
        var terrain = HedgehogField.place(h.getLevel(), pos.add(0, .1, 0), 17);
        h.assertTrue(Math.abs(terrain.spikes().getFirst().axis().y - 2) < .001, "Central spike pierced ceiling");
        h.assertTrue(terrain.spikes().stream().noneMatch(s -> BlockPos.containing(s.foot()).equals(h.absolutePos(CENTRE.west(2)))),
                "Spawned over a gap");
        h.assertTrue(terrain.spikes().stream().anyMatch(s -> s.foot().y == pos.y + 1), "Did not climb step");
        h.succeed();
    }
}
