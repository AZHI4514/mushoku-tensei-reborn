package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.IcePillar;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public final class IcePillarGameTests {
    private static final BlockPos CENTRE = new BlockPos(12, 4, 15);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "IcePillarCaster"));
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.ICE_PILLAR));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTRE.north(6))));
        p.setYRot(0);
        p.setXRot((float) Math.toDegrees(Math.atan2(p.getEyeHeight(), 6)));
        for (int x = -2; x <= 3; x++) for (int z = -2; z <= 3; z++)
            h.setBlock(CENTRE.offset(x, -1, z), Blocks.STONE);
        return p;
    }

    private static final BlockPos BASE = CENTRE.west().north();

    private static void chant(ServerPlayer player, int ticks) {
        PlayerChants.start(player);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    private static void checkLayers(GameTestHelper h, int height) {
        for (int y = 0; y < 5; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            var pos = BASE.offset(x, y, z);
            h.assertTrue(ice(h, pos) == (y < height), "Wrong ice layer " + y + " at " + pos + " expected height " + height);
        }
    }

    private static boolean ice(GameTestHelper h, BlockPos pos) { return h.getBlockState(pos).is(ModBlocks.PILLAR_ICE.get()); }

    @GameTest(template = "gametest_exodus", timeoutTicks = 520)
    public static void pillarGrowsFourLayersAndCleansOnlyItsIce(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var base = h.absolutePos(BASE);
        var data = IcePillarData.get(level);
        h.setBlock(BASE.west(), Blocks.ICE);
        chant(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(!ice(h, BASE) && p.getData(PlayerMana.MANA) == 100, "Cancelled pillar placed or charged");
        chant(p, 160);
        checkLayers(h, 1);
        h.assertTrue(p.getData(PlayerMana.MANA) == 88 && PlayerSpells.current(p).practice(Spell.School.WATER) == 1,
                "Pillar must cost 12 once, train water once");
        p.setYRot(180);
        var mined = base.above();
        var replacement = base.east();
        var sameType = base.south();
        h.runAfterDelay(4, () -> {
            checkLayers(h, 4);
            h.assertTrue(level.destroyBlock(mined, false) && !data.owns(mined), "Mined cell not released");
            level.setBlockAndUpdate(replacement, Blocks.GOLD_BLOCK.defaultBlockState());
            // Two writes without neighbor notifications in one tick. The new ice has no old lease.
            level.setBlock(sameType, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(sameType, ModBlocks.PILLAR_ICE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            h.assertTrue(!data.owns(sameType) && !data.owns(replacement), "Replacement retained old lease");
            var loaded = IcePillarData.load(data.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()));
            h.assertTrue(loaded.owns(base) && !loaded.owns(mined) && !loaded.owns(sameType)
                    && !loaded.owns(replacement), "Save round trip restored an invalid lease");
        });
        h.runAfterDelay(479, () -> h.assertTrue(ice(h, BASE) && ice(h, BASE.above(3)), "Expired before 480 ticks"));
        h.runAfterDelay(481, () -> {
            for (int y = 0; y < 4; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
                var pos = base.offset(x, y, z);
                var state = level.getBlockState(pos);
                h.assertTrue(!data.owns(pos) && (pos.equals(sameType) ? state.is(ModBlocks.PILLAR_ICE.get())
                        : pos.equals(replacement) ? state.is(Blocks.GOLD_BLOCK) : state.isAir()),
                        "Wrong block or lease after 480 ticks at " + pos);
            }
            h.assertTrue(h.getBlockState(BASE.west()).is(Blocks.ICE) && h.getBlockState(BASE.below()).is(Blocks.STONE),
                    "Changed vanilla ice or original floor");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void pillarStopsAsOneFlatLayerBeforeRoof(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(BASE.east().above(2), Blocks.GLASS);
        h.assertTrue(IcePillarData.activate(p), "Pillar rejected a low roof");
        h.runAfterDelay(5, () -> {
            checkLayers(h, 2);
            h.assertTrue(h.getBlockState(BASE.east().above(2)).is(Blocks.GLASS), "Pierced roof");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void pillarPushesCreatureAndStopsArrow(GameTestHelper h) {
        var p = caster(h);
        var mob = h.spawn(EntityType.VILLAGER, BASE);
        mob.setNoAi(true);
        var absolute = h.absolutePos(BASE);
        mob.setPos(Vec3.atBottomCenterOf(absolute));
        h.assertTrue(IcePillarData.activate(p), "Pillar did not start under creature");
        h.assertTrue(Math.abs(mob.getY() - absolute.getY() - 1) < 1e-6, "Feet missed first top face");
        var start = Vec3.atBottomCenterOf(absolute).add(-2, 1.2, 0);
        var ray = new ClipContext(start, start.add(5, 0, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p);
        h.assertTrue(h.getLevel().clip(ray).getType() == HitResult.Type.MISS, "Unraised layer already blocks attacks");
        h.runAfterDelay(5, () -> {
            h.assertTrue(Math.abs(mob.getY() - absolute.getY() - IcePillar.HEIGHT) < 1e-6, "Creature missed final top face");
            h.assertTrue(h.getLevel().clip(ray).getBlockPos().equals(absolute.above()), "Missing collision at layer two");
            var arrow = EntityType.ARROW.create(h.getLevel());
            arrow.setPos(start);
            arrow.setDeltaMovement(1, 0, 0);
            arrow.setNoGravity(true);
            h.getLevel().addFreshEntity(arrow);
            h.runAfterDelay(8, () -> {
                h.assertTrue(arrow.tickCount >= 4 && Math.abs(arrow.getX() - absolute.getX()) < .1,
                        "Arrow did not actually reach and stop at pillar");
                h.assertTrue(mob.getHealth() == mob.getMaxHealth() && mob.getTicksFrozen() == 0, "Pillar hurt or froze rider");
                h.succeed();
            });
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void pillarChecksHeadroomBeforeCharging(GameTestHelper h) {
        var p = caster(h);
        var mob = h.spawn(EntityType.VILLAGER, BASE);
        mob.setNoAi(true);
        var foot = h.absolutePos(BASE);
        mob.setPos(Vec3.atBottomCenterOf(foot));
        h.setBlock(BASE.above(2), Blocks.STONE);
        chant(p, 160);
        checkLayers(h, 0);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && PlayerSpells.current(p).practice(Spell.School.WATER) == 0
                && mob.getY() == foot.getY(), "Blocked first layer charged or displaced creature");
        h.setBlock(BASE.above(2), Blocks.AIR);
        h.setBlock(BASE.above(3), Blocks.STONE);
        chant(p, 160);
        h.runAfterDelay(6, () -> {
            checkLayers(h, 1);
            h.assertTrue(p.getData(PlayerMana.MANA) == 88 && mob.getY() == foot.getY() + 1
                    && mob.getHealth() == mob.getMaxHealth(), "Pillar crushed a rider under low ceiling");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void pillarVetoAndOccupiedBaseLeaveNoPartialLayer(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(BASE, Blocks.ICE);
        chant(p, 160);
        checkLayers(h, 0);
        h.assertTrue(h.getBlockState(BASE).is(Blocks.ICE), "Replaced natural ice");
        h.setBlock(BASE, Blocks.AIR);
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
        checkLayers(h, 0);
        h.assertTrue(seen[0] && p.getData(PlayerMana.MANA) == 100 && !IcePillarData.get(h.getLevel()).owns(h.absolutePos(BASE)),
                "Placement veto failed to restore blocks, mana or ownership");
        p.setXRot(-45);
        h.assertTrue(!IcePillarData.activate(p), "Accepted a sky target");
        h.succeed();
    }
}
