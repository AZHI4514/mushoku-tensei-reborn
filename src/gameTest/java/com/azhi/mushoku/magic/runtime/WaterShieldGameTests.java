package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class WaterShieldGameTests {
    private static final BlockPos FEET = new BlockPos(13, 5, 14);
    private static final BlockPos GROUND = FEET.south(2).below();

    private static Vec3 origin(GameTestHelper h) { return Vec3.atBottomCenterOf(h.absolutePos(FEET)); }

    private static ServerPlayer caster(GameTestHelper h, double z, float yaw) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "ShieldTest"));
        SpellTestContent.prepareCaster(player);
        player.setPos(origin(h).add(0, 0, z));
        player.setYRot(yaw);
        player.setXRot(0);
        return player;
    }

    private static LivingEntity target(GameTestHelper h, double x, double z) {
        var mob = h.spawn(EntityType.VILLAGER, FEET);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPos(origin(h).add(x, 0, z));
        return mob;
    }

    private static <T extends Entity> List<T> near(GameTestHelper h, Class<T> type) {
        return h.getLevel().getEntitiesOfClass(type, new AABB(origin(h), origin(h)).inflate(13));
    }

    private static void advance(GameTestHelper h, Entity entity, int ticks) {
        for (int i = 0; i < ticks && !entity.isRemoved(); i++) h.getLevel().tickNonPassenger(entity);
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static WaterShieldEntity raise(GameTestHelper h) {
        h.setBlock(GROUND, Blocks.STONE);
        h.assertTrue(WaterShieldEntity.raise(caster(h, 0, 0)), "Cannot raise shield");
        var wall = near(h, WaterShieldEntity.class).getFirst();
        h.assertTrue(wall.position().closerThan(origin(h).add(0, .5, -1.5), .001), "Wrong front or ground");
        return wall;
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldCostGroundCancelAndSwitch(GameTestHelper h) {
        var p = caster(h, 0, 0);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.WATER_SHIELD));
        PlayerMana.set(p, 10);
        chant(p, 100);
        h.assertTrue(near(h, WaterShieldEntity.class).isEmpty() && p.getData(PlayerMana.MANA) == 10,
                "Created a floating wall or charged on missing ground");
        h.setBlock(GROUND, Blocks.STONE_SLAB);
        h.setBlock(FEET.above().south(), Blocks.STONE);
        chant(p, 100);
        h.assertTrue(near(h, WaterShieldEntity.class).isEmpty(), "Raised through stone");
        h.setBlock(FEET.above().south(), Blocks.AIR);
        chant(p, 98);
        PlayerChants.interrupt(p);
        h.assertTrue(near(h, WaterShieldEntity.class).isEmpty() && p.getData(PlayerMana.MANA) == 10
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Charged on cancel or failed ground");
        chant(p, 100);
        var wall = near(h, WaterShieldEntity.class).getFirst();
        h.assertTrue(p.getData(PlayerMana.MANA) == 6 && PlayerSpells.current(p).practice(Spell.School.WATER) == 1
                && wall.position().closerThan(origin(h).add(0, 0, -1.5), .001), "Price, practice or slab height");
        SpellCommands.grant(p, SpellData.catalog().find(Spell.FIREBALL));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.FIREBALL), true);
        PlayerSpells.select(p, Optional.empty());
        chant(p, 100);
        var shot = near(h, FireballEntity.class).getFirst();
        advance(h, shot, 6);
        h.assertTrue(shot.isRemoved() && wall.lastHit() >= 0 && p.getData(PlayerMana.MANA) == 1,
                "Caster fired through own shield or paid twice");
        h.assertTrue(h.getBlockState(GROUND).is(Blocks.STONE_SLAB) && h.getBlockState(GROUND.above()).isAir(),
                "Shield replaced blocks or laid vanilla water");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 260)
    public static void waterShieldFixedAndExpires(GameTestHelper h) {
        var wall = raise(h);
        var from = origin(h).add(0, 1, 0);
        var to = from.add(0, 0, 6);
        h.runAfterDelay(239, () -> {
            h.assertTrue(WaterShieldEntity.blocks(h.getLevel(), from, to), "Expired early");
            h.assertTrue(!WaterShieldEntity.blocks(h.getLevel(), from, from.add(0, 0, -8)), "Closed rear");
            h.assertTrue(WaterShieldEntity.raise(caster(h, 0, 0)), "Second cast rejected");
        });
        h.runAfterDelay(241, () -> {
            h.assertTrue(wall.isRemoved() && near(h, WaterShieldEntity.class).size() == 1
                    && WaterShieldEntity.blocks(h.getLevel(), from, to), "First cast leaked or cleared both");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldFireballAndOpenBack(GameTestHelper h) {
        var wall = raise(h);
        var mob = target(h, 0, 0);
        var front = caster(h, 9, 180);
        FireballEntity.launch(front);
        var ball = near(h, FireballEntity.class).getFirst();
        advance(h, ball, 12);
        h.assertTrue(ball.isRemoved() && wall.lastHit() >= 0 && mob.getHealth() == mob.getMaxHealth()
                && !mob.isOnFire(), "Fireball crossed front");
        FireballEntity.launch(caster(h, -7, 0));
        advance(h, near(h, FireballEntity.class).getFirst(), 9);
        h.assertTrue(mob.getHealth() < mob.getMaxHealth() && mob.isOnFire(), "Rear wrongly grants immunity");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldExFlameNoBlast(GameTestHelper h) {
        var wall = raise(h);
        var mob = target(h, 0, 0);
        h.setBlock(FEET.above().south(), Blocks.GLASS);
        try (var probe = new FlameExplosionProbe(h)) {
            ExFlameEntity.launch(caster(h, 10, 180));
            var ball = near(h, ExFlameEntity.class).getFirst();
            advance(h, ball, 9);
            probe.expectNone("Ex-Flame vs Water Shield");
            h.assertTrue(wall.lastHit() >= 0 && ball.isRemoved() && ball.impactTime() < 0
                    && mob.getHealth() == mob.getMaxHealth() && !mob.isOnFire()
                    && h.getBlockState(FEET.above().south()).is(Blocks.GLASS)
                    && h.getBlockState(GROUND.above()).isAir(), "Ex-Flame impact behind shield");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldExodusStopsBeforeCarve(GameTestHelper h) {
        var wall = raise(h);
        var p = caster(h, 12, 180);
        p.setPos(p.position().add(0, .9, 0));
        var mob = target(h, 0, 0);
        var outside = FEET.above(2).south(6);
        var inside = FEET.above(2).south();
        h.setBlock(outside, Blocks.DIRT);
        h.setBlock(inside, Blocks.DIRT);
        try (var probe = new FlameExplosionProbe(h)) {
            ExodusFlameEntity.launch(p);
            var ball = near(h, ExodusFlameEntity.class).getFirst();
            advance(h, ball, 14);
            probe.expectNone("Exodus vs Water Shield");
            h.assertTrue(wall.lastHit() >= 0 && ball.isRemoved() && ball.stopped() < 0
                    && h.getBlockState(outside).isAir() && h.getBlockState(inside).is(Blocks.DIRT)
                    && h.getBlockState(GROUND.above()).isAir() && mob.getHealth() == mob.getMaxHealth(),
                    "Exodus lost the earlier melt or carved, struck or spread past water");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldSliceOnlyHitsBeforeWater(GameTestHelper h) {
        var wall = raise(h);
        var near = target(h, 0, 4);
        var far = target(h, 0, 0);
        FlameSliceEntity.launch(caster(h, 9, 180));
        var blade = near(h, FlameSliceEntity.class).getFirst();
        advance(h, blade, 12);
        h.assertTrue(wall.lastHit() >= 0 && blade.isRemoved() && near.getHealth() < near.getMaxHealth()
                && far.getHealth() == far.getMaxHealth(), "Fire blade hit order at water");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldFanPartialCover(GameTestHelper h) {
        raise(h);
        var covered = target(h, 0, 0);
        var side = target(h, 5, 0);
        FlamethrowerEntity.launch(caster(h, 11, 180));
        advance(h, near(h, FlamethrowerEntity.class).getFirst(), 30);
        h.assertTrue(covered.getHealth() == covered.getMaxHealth() && side.getHealth() < side.getMaxHealth(),
                "Wide flame should reach only the exposed flank");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldBlocksOnlyExposedRingAndHeatRays(GameTestHelper h) {
        raise(h);
        var covered = target(h, 0, 1);
        var exposed = target(h, 1, 4);
        var p = caster(h, 3, 180);
        BurningPlace.ignite(p);
        h.assertTrue(!covered.isOnFire() && covered.getHealth() == covered.getMaxHealth() && exposed.isOnFire(),
                "Ring ignored water or suppressed uncovered fire");
        h.setBlock(FEET.above(), Blocks.SNOW_BLOCK);
        h.assertTrue(HeatHandCast.melt(p).isEmpty() && h.getBlockState(FEET.above()).is(Blocks.SNOW_BLOCK),
                "Heat Hand reached through water");
        h.setBlock(FEET.above().south(3).east(), Blocks.SNOW_BLOCK);
        p.setYRot(-90);
        h.assertTrue(HeatHandCast.melt(p).isPresent() && h.getBlockState(FEET.above()).is(Blocks.SNOW_BLOCK),
                "Same-side melt or individual snow cover incorrect");
        BurningPlace.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldDoesNotBlockIce(GameTestHelper h) {
        var wall = raise(h);
        var mob = target(h, 0, 0);
        IceSmashEntity.launch(caster(h, 8, 180));
        var ice = near(h, IceSmashEntity.class).getFirst();
        advance(h, ice, 10);
        h.assertTrue(wall.lastHit() < 0 && ice.impactTime() >= 0 && mob.getHealth() < mob.getMaxHealth(),
                "Water shield caught a non-fire attack");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldGrazingShotAndNarrowMiss(GameTestHelper h) {
        var wall = raise(h);
        var p = caster(h, -6, 0);
        for (double x : new double[]{3.751, 3.75}) {
            p.setPos(wall.position().add(x, -p.getEyeHeight(), -4.5));
            h.assertTrue(FireballEntity.launch(p), "Fireball failed to launch");
            var shot = near(h, FireballEntity.class).getFirst();
            advance(h, shot, 6);
            if (x > 3.75) {
                h.assertTrue(!shot.isRemoved() && wall.lastHit() < 0, "Blocked a clear shot outside the rim");
                shot.discard();
            } else {
                h.assertTrue(shot.isRemoved() && wall.lastHit() >= 0, "Tangent fireball escaped the rim");
            }
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldSplashAfterEarlierGroundImpact(GameTestHelper h) {
        var wall = raise(h);
        for (var pos : BlockPos.betweenClosed(FEET.offset(-5, -1, -2), FEET.offset(5, -1, 10)))
            h.setBlock(pos.immutable(), Blocks.OBSIDIAN);
        var p = caster(h, 4, 0);
        p.setXRot(90);
        var sheltered = target(h, 0, 0);
        var exposed = target(h, 2, 4);
        var fire = h.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean saved = fire.get();
        try {
            fire.set(true, null);
            ExFlameEntity.launch(p);
            var ball = near(h, ExFlameEntity.class).getFirst();
            h.assertTrue(ball.impactTime() >= 0 && wall.lastHit() < 0, "Ground impact not resolved before splash");
            h.assertTrue(!sheltered.isOnFire() && sheltered.getHealth() == sheltered.getMaxHealth()
                    && exposed.isOnFire() && exposed.getHealth() < exposed.getMaxHealth(),
                    "Ex-Flame must hurt only the exposed target");
            h.assertTrue(h.getBlockState(FEET.south()).isAir() && h.getBlockState(FEET.south(6)).is(Blocks.FIRE),
                    "Ex-Flame fire crossed water or was blocked everywhere");
        } finally {
            fire.set(saved, null);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterShieldGroundFireShadow(GameTestHelper h) {
        raise(h);
        var p = caster(h, 5, 0);
        h.setBlock(FEET.below(), Blocks.OBSIDIAN);
        h.setBlock(FEET.south(10).below(), Blocks.OBSIDIAN);
        var fire = h.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean saved = fire.get();
        try {
            fire.set(true, null);
            for (int tick = 0; tick <= 12; tick++) ExodusTerrain.spread(p, p.getEyePosition(), tick);
            h.assertTrue(h.getBlockState(FEET).isAir() && h.getBlockState(FEET.south(10)).is(Blocks.FIRE),
                    "Exodus fire spread through the shield or lost the exposed side");
        } finally {
            fire.set(saved, null);
        }
        h.succeed();
    }
}
