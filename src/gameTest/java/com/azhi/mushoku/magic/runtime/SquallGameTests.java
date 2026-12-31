package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SquallGameTests {
    private static ServerPlayer caster(GameTestHelper h, BlockPos pos) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "RainMaker"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(pos));
        player.setXRot(90);
        SpellTestContent.prepareCaster(player);
        return player;
    }

    private static void advance(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    @GameTest(template = "gametest_empty", batch = "squall_lock")
    public static void locksFirstSolidColumnOrRangeEndAndCancelsDry(GameTestHelper h) {
        var level = h.getLevel();
        var pos = StormRainGameTests.rainSite(h);
        var p = caster(h, pos);
        p.setXRot(0);
        p.setYRot(0);
        var near = pos.south(4).above();
        level.setBlockAndUpdate(near, Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(near.south(2), Blocks.STONE.defaultBlockState());
        var cloud = CumulonimbusEntity.beginSquall(p, 240);
        h.assertTrue(cloud != null && cloud.foot().equals(near.above()), "First collision must lock the column");
        level.removeBlock(near, false);
        level.removeBlock(near.south(2), false);
        p.setYRot(90);
        cloud.cancelFormation();
        h.assertTrue(cloud.foot().equals(near.above()) && cloud.cancelled() && !cloud.active()
                && !cloud.activate(p) && CumulonimbusEntity.exposure(p) == StormRain.Exposure.DRY, "Cancelled rain");
        var miss = CumulonimbusEntity.beginSquall(p, 8);
        h.assertTrue(miss != null && miss.foot().getX() == pos.getX() - 64 && miss.foot().getZ() == pos.getZ(),
                "Squall must use the 64 block ray end");
        miss.discard();
        h.runAfterDelay(61, () -> {
            h.assertTrue(cloud.isRemoved() && cloud.strikes().isEmpty(), "Cancelled cloud survived or struck");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty", batch = "squall_fire")
    public static void exposedFireOnlyAndProtectionRechecked(GameTestHelper h) {
        var level = h.getLevel();
        var pos = StormRainGameTests.rainSite(h);
        var p = caster(h, pos);
        for (int i = 0; i < 9; i++) {
            var at = pos.south(i);
            level.setBlockAndUpdate(at.below(), (i == 4 ? Blocks.SOUL_SAND : Blocks.NETHERRACK).defaultBlockState());
            level.setBlockAndUpdate(at, (i == 4 ? Blocks.SOUL_FIRE : i == 5 ? Blocks.CAMPFIRE : Blocks.FIRE).defaultBlockState());
        }
        level.setBlockAndUpdate(pos.south().above(3), Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(pos.south(6).above(3), Blocks.OAK_LEAVES.defaultBlockState());
        var suspended = pos.east(3).above(4);
        level.setBlockAndUpdate(suspended.east(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(suspended, Blocks.FIRE.defaultBlockState());
        var veto = pos.south(2);
        var replaced = pos.south(3);
        var edge = pos.east(48);
        for (var at : new BlockPos[]{edge, edge.west()}) {
            level.setBlockAndUpdate(at.below(), Blocks.NETHERRACK.defaultBlockState());
            level.setBlockAndUpdate(at, Blocks.FIRE.defaultBlockState());
        }
        var cloud = CumulonimbusEntity.beginSquall(p, 8);
        h.assertTrue(cloud != null && cloud.activate(p) && level.getBlockState(suspended).is(Blocks.FIRE)
                && level.getBlockState(edge.west()).is(Blocks.FIRE), "Fire samples not established");
        Consumer<BlockEvent.BreakEvent> protect = event -> {
            if (event.getPlayer() != p) return;
            if (event.getPos().equals(veto)) event.setCanceled(true);
            if (event.getPos().equals(replaced)) level.setBlockAndUpdate(replaced, Blocks.GOLD_BLOCK.defaultBlockState());
            if (event.getPos().equals(pos.south(7))) level.setBlockAndUpdate(pos.south(7).above(3), Blocks.STONE.defaultBlockState());
        };
        NeoForge.EVENT_BUS.addListener(protect);
        h.runAfterDelay(2, () -> {
            try {
                h.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.south(8)) && level.isEmptyBlock(suspended),
                        "Squall missed exposed ordinary fire");
                h.assertTrue(level.isEmptyBlock(edge.west()) && level.getBlockState(edge).is(Blocks.FIRE),
                        "Squall fire footprint must exclude the exact rim");
                h.assertTrue(level.getBlockState(pos.south()).is(Blocks.FIRE) && level.getBlockState(pos.south(6)).is(Blocks.FIRE)
                        && level.getBlockState(pos.south(7)).is(Blocks.FIRE), "Squall extinguished fire through cover");
                h.assertTrue(level.getBlockState(veto).is(Blocks.FIRE), "Squall ignored fire protection");
                h.assertTrue(level.getBlockState(replaced).is(Blocks.GOLD_BLOCK), "Squall removed event replacement");
                h.assertTrue(level.getBlockState(pos.south(4)).is(Blocks.SOUL_FIRE)
                        && level.getBlockState(pos.south(5)).equals(Blocks.CAMPFIRE.defaultBlockState()), "Special fire changed");
            } finally {
                NeoForge.EVENT_BUS.unregister(protect);
                cloud.discard();
                for (int i = 0; i < 9; i++) for (int y : new int[]{3, 0, -1}) level.removeBlock(pos.south(i).above(y), false);
                for (var at : new BlockPos[]{edge, edge.west(), suspended, suspended.east()}) {
                    level.removeBlock(at, false);
                    level.removeBlock(at.below(), false);
                }
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty", batch = "squall_exposure")
    public static void shelterEdgeBodyAndCreative(GameTestHelper h) {
        var level = h.getLevel();
        var pos = StormRainGameTests.rainSite(h);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var player = caster(h, pos);
        level.addNewPlayer(player);
        var cloud = CumulonimbusEntity.beginSquall(player, 8);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var at = Vec3.atBottomCenterOf(pos);
        var pig = EntityType.PIG.create(level);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.setPos(at.add(2, 0, 0));
        level.addFreshEntity(pig);
        var roof = pig.blockPosition().above(3);
        level.setBlockAndUpdate(roof, Blocks.GLASS.defaultBlockState());
        h.assertTrue(cloud != null && cloud.activate(player), "No Squall");
        h.assertTrue(cloud.base() > player.getY(), "Inner rim must be wet: sample above cloud " + cloud.base());
        var boundary = caster(h, pos);
        boundary.setPos(at.add(48, 0, 0));
        level.getChunkAt(boundary.blockPosition());
        h.assertTrue(CumulonimbusEntity.exposure(boundary) == StormRain.Exposure.DRY, "Circle edge is dry");
        boundary.setPos(at.add(47.999, 0, 0));
        h.assertTrue(CumulonimbusEntity.exposure(boundary) == StormRain.Exposure.SQUALL, "Inner rim must be wet");
        boundary.setPos(at.x, cloud.base(), at.z);
        h.assertTrue(CumulonimbusEntity.exposure(boundary) == StormRain.Exposure.DRY, "Above cloud base");
        var water = pos.west(2);
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        boundary.setPos(Vec3.atBottomCenterOf(water));
        h.assertTrue(CumulonimbusEntity.exposure(boundary) == StormRain.Exposure.SQUALL, "Head above water");
        level.setBlockAndUpdate(water.above(), Blocks.WATER.defaultBlockState());
        h.assertTrue(CumulonimbusEntity.exposure(boundary) == StormRain.Exposure.DRY, "Submerged");
        level.removeBlock(water.above(), false);
        level.removeBlock(water, false);
        pig.setRemainingFireTicks(99);
        player.setRemainingFireTicks(99);
        h.runAfterDelay(3, () -> {
            h.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed * .5 && !player.isOnFire(),
                    "Caster must be wet and extinguished");
            h.assertTrue(pig.isOnFire() && CumulonimbusEntity.exposure(pig) == StormRain.Exposure.DRY, "Roof leaked");
            level.removeBlock(roof, false);
            player.setGameMode(GameType.CREATIVE);
        });
        h.runAfterDelay(5, () -> {
            h.assertTrue(!pig.isOnFire() && CumulonimbusEntity.exposure(pig) == StormRain.Exposure.SQUALL,
                    "No extinguishing after roof removal");
            h.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "Creative slowed");
            player.setGameMode(GameType.SPECTATOR);
        });
        h.runAfterDelay(7, () -> {
            h.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "Spectator slowed");
            pig.discard();
            cloud.discard();
            level.removeBlock(pos.below(), false);
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty", batch = "squall_reverse", timeoutTicks = 132)
    public static void olderThunderstormCannotMaskSquallExtinguishing(GameTestHelper h) {
        var level = h.getLevel();
        var pos = StormRainGameTests.rainSite(h);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var p = caster(h, pos);
        level.addNewPlayer(p);
        var thunder = CumulonimbusEntity.summon(p, p.position(), 4514);
        double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.runAfterDelay(85, () -> {
            h.assertTrue(CumulonimbusEntity.exposure(p) == StormRain.Exposure.THUNDERSTORM, "No prior thunderstorm");
            var squall = CumulonimbusEntity.beginSquall(p, 8);
            h.assertTrue(squall != null && squall.activate(p), "No overlapping rain");
            p.setRemainingFireTicks(99);
            h.runAfterDelay(3, () -> {
                h.assertTrue(!p.isOnFire() && p.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed / 2,
                        "Older storm masked Squall or double slowed");
                squall.discard();
                h.assertTrue(CumulonimbusEntity.exposure(p) == StormRain.Exposure.THUNDERSTORM,
                        "Removal affected the older storm");
                thunder.discard();
                level.removeBlock(pos.below(), false);
                level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
                h.succeed();
            });
        });
    }

    @GameTest(template = "gametest_empty", batch = "squall_pair", timeoutTicks = 1260)
    public static void sameCasterSwitchesAndOnlyTheLaterStormStrikes(GameTestHelper h) {
        var level = h.getLevel();
        var pos = StormRainGameTests.rainSite(h);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var p = caster(h, pos);
        var at = Vec3.atBottomCenterOf(pos);
        var pig = EntityType.PIG.create(level);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.setPos(at);
        level.addFreshEntity(pig);
        var normal = pig.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var catalog = SpellData.catalog();
        SpellCommands.grant(p, catalog.find(Spell.SQUALL));
        SpellCommands.grant(p, catalog.find(Spell.STORM));
        PlayerSpells.editBar(p, ResourceLocation.parse(Spell.STORM), true);
        var goal = (int) ChantMastery.THRESHOLD;
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER, new ChantMastery(goal, goal, goal)));
        var column = new AABB(pos).inflate(12, 380, 12);
        PlayerChants.start(p);
        p.setYRot(90);
        p.setXRot(0);
        advance(p, 8);
        var rain = level.getEntitiesOfClass(CumulonimbusEntity.class, column, c -> c.owner().equals(p.getUUID())).getFirst();
        h.assertTrue(rain.base() > pig.getY(), "No first wet tick at activation: sample above cloud " + rain.base());
        h.assertTrue(rain.plan().params() == StormParams.SQUALL && rain.ageTicks() == 0
                && CumulonimbusEntity.exposure(pig) == StormRain.Exposure.SQUALL, "No first wet tick at activation");
        PlayerSpells.select(p, Optional.empty());
        p.setPos(at.add(0, 0, 9));
        p.setXRot(90);
        CumulonimbusEntity[] other = new CumulonimbusEntity[1];
        h.runAfterDelay(260, () -> {
            PlayerChants.start(p);
            advance(p, 10);
            other[0] = level.getEntitiesOfClass(CumulonimbusEntity.class, column,
                    c -> c != rain && c.owner().equals(p.getUUID())).getFirst();
            h.assertTrue(other[0].plan().params() == StormParams.DEFAULT && p.getData(PlayerMana.MANA) == 12,
                    "Wrong cost after switching from Squall to Cumulonimbus");
        });
        h.onEachTick(() -> {
            int age = rain.ageTicks();
            if (age < 1) return;
            var thunder = other[0];
            var wet = age < 720 ? StormRain.Exposure.SQUALL
                    : thunder.ageTicks() < 960 ? StormRain.Exposure.THUNDERSTORM : StormRain.Exposure.DRY;
            h.assertTrue(CumulonimbusEntity.exposure(pig) == wet, "Wrong rain owner at " + age);
            h.assertTrue(pig.getAttributeValue(Attributes.MOVEMENT_SPEED) == (wet == StormRain.Exposure.DRY ? normal : normal / 2),
                    "Rain stopped early or stacked at " + age);
            h.assertTrue(rain.strikes().isEmpty() && rain.boltsSpawned() == 0 && pig.getHealth() == pig.getMaxHealth(),
                    "Squall struck or damaged its target");
            h.assertTrue(rain.isRemoved() == (age >= 780), "Wrong Squall dispersal at " + age);
            if (age == 721) pig.setRemainingFireTicks(99);
            if (age == 724) {
                h.assertTrue(pig.isOnFire(), "Thunderstorm inherited Squall extinguishing");
                pig.clearFire();
            }
            if (thunder == null || thunder.ageTicks() < 560) return;
            h.assertTrue(thunder.boltsSpawned() == 1 && thunder.strikes().size() == 1,
                    "Squall cleanup lost the other cloud's finale");
            if (thunder.ageTicks() >= 961) {
                h.assertTrue(thunder.isRemoved(), "Cumulonimbus survived its own expiry");
                pig.discard();
                level.removeBlock(pos.below(), false);
                h.succeed();
            }
        });
    }
}
