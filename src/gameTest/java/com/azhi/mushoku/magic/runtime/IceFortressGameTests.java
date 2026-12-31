package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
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
public class IceFortressGameTests {
    private static final BlockPos CENTER = new BlockPos(12, 4, 15);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "WallCaster"));
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.ICE_FORTRESS));
        aim(p, h.absolutePos(CENTER));
        return p;
    }

    private static void aim(ServerPlayer p, BlockPos foot) {
        p.serverLevel().setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
        p.setPos(Vec3.atBottomCenterOf(foot.north(10)));
        p.setYRot(0);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 10)));
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    @GameTest(template = "gametest_exodus")
    public static void iceWallThreeTimesAndCooldowns(GameTestHelper h) {
        var p = caster(h);
        var foot = h.absolutePos(CENTER);
        chant(p, 159);
        h.assertTrue(h.getBlockState(CENTER).isAir() && p.getData(PlayerMana.MANA) == 100, "Early full charge");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(h.getBlockState(CENTER).is(Blocks.ICE) && p.getData(PlayerMana.MANA) == 88, "Full cast");
        for (int x = -4; x <= 4; x++) for (int y = 0; y <= 4; y++) for (int z = -1; z <= 1; z++) {
            var pos = foot.offset(x, y, z);
            boolean wall = Math.abs(x) <= 3 && y < 4 && z == 0;
            h.assertTrue(h.getLevel().getBlockState(pos).is(Blocks.ICE) == wall
                    && IceFortressData.get(h.getLevel()).owns(pos) == wall, "Wrong 7x4x1 footprint " + pos);
        }
        for (int delay : new int[]{9, 19, 39}) h.runAfterDelay(delay, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Recovery too short at " + delay);
        });
        h.runAfterDelay(10, () -> {
            aim(p, foot.west(8));
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                    new ChantMastery(THRESHOLD, THRESHOLD, 0)));
            chant(p, 59);
            h.assertTrue(PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 88, "Early shortened cast");
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(p.getData(PlayerMana.MANA) == 76, "Shortened time or recovery");
        });
        h.runAfterDelay(20, () -> {
            aim(p, foot.east(8));
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                    new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
            chant(p, 5);
            h.assertTrue(PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 76, "Early silent cast");
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(p.getData(PlayerMana.MANA) == 64, "Silent cast or recovery");
        });
        h.runAfterDelay(40, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Silent cooldown exceeded 20");
            PlayerChants.interrupt(p);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void iceWallSkipsCasterEvenLookingStraightDown(GameTestHelper h) {
        var p = caster(h);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER)));
        p.setYRot(45);
        p.setXRot(90);
        h.assertTrue(IceFortressCast.activate(p), "Self cast failed");
        h.assertTrue(h.getBlockState(CENTER).isAir() && h.getBlockState(CENTER.above()).isAir(),
                "Ice wall filled the caster hitbox");
        for (int i = -3; i <= 3; i++)
            h.assertTrue(h.getBlockState(CENTER.offset(i, 2, i)).is(Blocks.ICE), "Diagonal wall lost yaw");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void iceWallVetoAndRange(GameTestHelper h) {
        var p = caster(h);
        var foot = h.absolutePos(CENTER);
        p.setXRot(0);
        p.setPos(foot.getX() + .5, foot.getY(), foot.getZ() - 9);
        var face = foot.above().south(15);
        h.getLevel().setBlockAndUpdate(face, Blocks.STONE.defaultBlockState());
        h.assertTrue(face.north().equals(IceFortressCast.aim(p)), "Lost inclusive 24-block endpoint");
        p.setPos(p.position().add(0, 0, -.001));
        h.assertTrue(IceFortressCast.aim(p) == null, "Accepted a target beyond 24 blocks");
        chant(p, 160);
        aim(p, foot);
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = e -> {
            if (e.getEntity() == p) {
                seen[0] = true;
                e.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try { chant(p, 160); }
        finally { NeoForge.EVENT_BUS.unregister(deny); }
        h.assertTrue(seen[0] && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Miss or veto charged");
        for (int x = -3; x <= 3; x++) for (int y = 0; y < 4; y++) {
            var pos = foot.offset(x, y, 0);
            h.assertTrue(h.getLevel().isEmptyBlock(pos) && !IceFortressData.get(h.getLevel()).owns(pos),
                    "Veto leaked ice or a lease");
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void iceWallLiveGapStopsNeitherProjectile(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var foot = h.absolutePos(CENTER);
        var mob = h.spawn(EntityType.VILLAGER, CENTER.east(2));
        mob.setNoAi(true);
        mob.setPos(Vec3.atBottomCenterOf(foot.east(2)));
        h.setBlock(CENTER.east(2).below(), Blocks.STONE);
        h.assertTrue(IceFortressCast.activate(p) && level.isEmptyBlock(foot.east(2))
                && level.isEmptyBlock(foot.east(2).above()) && level.getBlockState(foot.east(2).above(2)).is(Blocks.ICE),
                "Occupied cells must leave a real gap with a lintel");
        h.runAfterDelay(22, () -> {
            h.assertTrue(!FieldFreeze.trapped(mob) && mob.getHealth() == mob.getMaxHealth()
                    && mob.getTicksFrozen() == 0, "Wall trapped or hurt a bystander");
            mob.discard();
            for (int x : new int[]{0, -3, 2}) {
                var wall = foot.east(x).above();
                var stop = x == 2 ? wall.south(3) : wall;
                level.setBlockAndUpdate(wall.south(3), Blocks.STONE.defaultBlockState());
                var origin = Vec3.atCenterOf(wall.north(2));
                var arrow = EntityType.ARROW.create(level);
                arrow.setPos(origin);
                arrow.setDeltaMovement(0, 0, 6);
                level.addFreshEntity(arrow);
                arrow.tick();
                h.assertTrue(arrow.shakeTime > 0 && Math.abs(arrow.getZ() - stop.getZ()) < .1, "Arrow lane " + x);
                arrow.discard();
                var ball = ModEntities.WATER_BALL.get().create(level);
                ball.setPos(origin);
                ball.setDeltaMovement(0, 0, .9);
                level.addFreshEntity(ball);
                var hits = new ArrayList<WaterImpact>();
                Consumer<WaterImpact.Hit> hit = e -> {
                    if (e.impact.id().equals(ball.getUUID())) hits.add(e.impact);
                };
                NeoForge.EVENT_BUS.addListener(hit);
                try {
                    for (int i = 0; i < 8 && !ball.isRemoved(); i++) ball.tick();
                } finally { NeoForge.EVENT_BUS.unregister(hit); }
                h.assertTrue(ball.isRemoved() && hits.size() == 1 && stop.equals(hits.getFirst().block())
                        && hits.getFirst().face() == Direction.NORTH, "Water ball lane " + x);
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void iceWallSurvivalIceDrops(GameTestHelper h) {
        var p = caster(h);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var foot = h.absolutePos(CENTER);
        var level = h.getLevel();
        h.assertTrue(IceFortressCast.activate(p), "Missing mining sample");
        h.assertTrue(p.gameMode.destroyBlock(foot) && level.getBlockState(foot).is(Blocks.WATER)
                && level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(2)).isEmpty(),
                "Bare hands should leave water on stone without ice loot");
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        p.setItemInHand(InteractionHand.MAIN_HAND, pick);
        var other = foot.east(2).above();
        h.assertTrue(p.gameMode.destroyBlock(other) && level.isEmptyBlock(other)
                && !IceFortressData.get(level).owns(other), "Silk Touch failed to release the cell");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(other).inflate(2));
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(Items.ICE), "Missing vanilla ice drop");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void iceWallSwitchToWaterBallAndHeatDuringRecovery(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var foot = h.absolutePos(CENTER);
        for (String id : new String[]{Spell.WATER, Spell.HEAT_HAND}) {
            SpellCommands.grant(p, SpellData.catalog().find(id));
            PlayerSpells.editBar(p, ResourceLocation.parse(id), true);
        }
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.ICE_FORTRESS)));
        chant(p, 160);
        p.setXRot(0);
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.WATER)));
        chant(p, 100);
        var shots = level.getEntitiesOfClass(WaterBallEntity.class, p.getBoundingBox().inflate(3), b -> b.getOwner() == p);
        h.assertTrue(shots.size() == 1 && p.getData(PlayerMana.MANA) == 84, "Could not switch to Water Ball");
        var shot = shots.getFirst();
        var hits = new ArrayList<WaterImpact>();
        Consumer<WaterImpact.Hit> hit = e -> {
            if (e.impact.id().equals(shot.getUUID())) hits.add(e.impact);
        };
        NeoForge.EVENT_BUS.addListener(hit);
        try {
            for (int i = 0; i < 16 && !shot.isRemoved(); i++) shot.tick();
        } finally { NeoForge.EVENT_BUS.unregister(hit); }
        h.assertTrue(hits.size() == 1 && foot.above().equals(hits.getFirst().block())
                && IceFortressData.get(level).owns(foot.above()), "Palm shot missed the intact wall");
        p.setPos(Vec3.atBottomCenterOf(foot.north(3)));
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.HEAT_HAND)));
        chant(p, 100);
        h.assertTrue(p.getData(PlayerMana.MANA) == 80 && level.getBlockState(foot.above()).is(Blocks.WATER)
                && !IceFortressData.get(level).owns(foot.above()), "Heat Hand must melt the same cell during wall cooldown");
        PlayerSpells.select(p, Optional.of(ResourceLocation.parse(Spell.ICE_FORTRESS)));
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Switching bypassed wall cooldown");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void iceWallHeatAndProtectedCells(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var foot = h.absolutePos(CENTER);
        h.assertTrue(IceFortressCast.activate(p), "Missing heat sample");
        p.setXRot(0);
        p.setPos(Vec3.atBottomCenterOf(foot.west(3).north(3)));
        var protectedCell = foot.west(2).above();
        Consumer<BlockEvent.BreakEvent> deny = e -> {
            if (e.getPlayer() == p && protectedCell.equals(e.getPos())) e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try { h.assertTrue(HeatHandCast.melt(p).isPresent(), "Heat Hand missed ice"); }
        finally { NeoForge.EVENT_BUS.unregister(deny); }
        for (int x = -3; x <= 3; x++) for (int y = 0; y <= 3; y++) {
            var pos = foot.offset(x, y, 0);
            boolean melt = (x + 3) * (x + 3) + (y - 1) * (y - 1) <= 25 && !pos.equals(protectedCell);
            h.assertTrue(level.getBlockState(pos).is(melt ? Blocks.WATER : Blocks.ICE)
                    && IceFortressData.get(level).owns(pos) != melt, "Heat or veto lost the wrong cell " + pos);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 540)
    public static void iceWallSeparateExpiryAndQuietReplacement(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var first = h.absolutePos(CENTER);
        var second = first.east(8);
        var natural = first.east(3);
        var building = first.west(2).above();
        var patch = first.above(2);
        var data = IceFortressData.get(level);
        level.setBlockAndUpdate(natural, Blocks.ICE.defaultBlockState());
        level.setBlockAndUpdate(building, Blocks.BRICKS.defaultBlockState());
        h.assertTrue(IceFortressCast.activate(p) && !data.owns(natural) && !data.owns(building), "Claimed existing cells");
        level.setBlock(patch, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(patch, Blocks.ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
        h.assertTrue(!data.owns(patch), "Quiet replacement inherited the old ice lease");
        level.setBlockAndUpdate(first.west(1), Blocks.OAK_PLANKS.defaultBlockState());
        h.runAfterDelay(32, () -> {
            aim(p, second);
            h.assertTrue(IceFortressCast.activate(p), "Missing second wall");
            var copy = IceFortressData.load(data.save(new CompoundTag(), level.registryAccess()));
            h.assertTrue(copy.owns(first) && copy.owns(second) && !copy.owns(patch) && !copy.owns(natural),
                    "Save round-trip changed wall ownership");
        });
        h.runAfterDelay(479, () -> h.assertTrue(data.owns(first) && data.owns(second), "Early wall expiry"));
        h.runAfterDelay(480, () -> h.assertTrue(level.isEmptyBlock(first) && !data.owns(first) && data.owns(second)
                && level.getBlockState(second).is(Blocks.ICE), "Walls expired together or missed tick 480"));
        h.runAfterDelay(512, () -> {
            h.assertTrue(level.isEmptyBlock(second) && !data.owns(second) && level.getBlockState(patch).is(Blocks.ICE)
                    && level.getBlockState(natural).is(Blocks.ICE) && level.getBlockState(building).is(Blocks.BRICKS)
                    && level.getBlockState(first.west(1)).is(Blocks.OAK_PLANKS), "Later wall or non-owned cells changed");
            h.succeed();
        });
    }
}
