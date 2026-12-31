package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class WaterfallGameTests {
    @GameTest(template = "gametest_exodus")
    public static void waterfallClocksAndViewRoundTrip(GameTestHelper h) {
        var level = h.getLevel();
        var first = new BlockPos(-19, 85, 12);
        var second = first.east(4);
        long start = 5_000_000_012L;
        var data = new Waterfalls();
        data.open(first, start, UUID.randomUUID());
        data.open(second, start + 40, UUID.randomUUID());
        var saved = data.save(new CompoundTag(), level.registryAccess());
        var restored = Waterfalls.load(saved);
        h.assertTrue(restored.supplying(first, start + 479) && !restored.supplying(first, start + 480),
                "Save reset the first outlet clock");
        h.assertTrue(restored.supplying(second, start + 480) && !restored.supplying(second, start + 520),
                "Save merged the second outlet clock");
        h.assertTrue(!restored.supplying(first.east(), start + 60), "Claimed a neighbouring cell");
        var view = new WaterfallView(level.dimension().location(), first, start, start + 475);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            WaterfallView.CODEC.encode(buf, view);
            var copy = WaterfallView.CODEC.decode(buf);
            h.assertTrue(copy.equals(view) && !buf.isReadable(), "Corrupt waterfall packet");
            h.assertTrue(!copy.expired(start + 479) && copy.expired(start + 487),
                    "Late view restarted waterfall");
        } finally {
            buf.release();
        }
        h.succeed();
    }

    private static final BlockPos GROUND = new BlockPos(13, 3, 17);

    private static BlockPos floor(GameTestHelper h) {
        for (int x = -10; x <= 10; x++) for (int z = -12; z <= 13; z++)
            h.setBlock(GROUND.offset(x, -1, z), Blocks.STONE);
        return h.absolutePos(GROUND);
    }

    private static ServerPlayer caster(GameTestHelper h, BlockPos feet) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Waterfall"));
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.WATERFALL));
        p.setPos(Vec3.atBottomCenterOf(feet));
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        ConfinementGameTests.advance(p, ticks);
    }

    @GameTest(template = "gametest_exodus", skyAccess = true, timeoutTicks = 46)
    public static void waterfallAimCostAndCooldown(GameTestHelper h) {
        var center = floor(h);
        var p = caster(h, center.north(8).above(4));
        var data = Waterfalls.get(h.getLevel());
        var mouth = center.above(5);
        // Without skyAccess the template adds a real, invisible barrier above the caster.
        p.setXRot(-75);
        var obstruction = Waterfalls.aim(p);
        h.assertTrue(obstruction == null, "Empty sky probe hit " + (obstruction == null ? ""
                : h.getLevel().getBlockState(obstruction.above())));
        chant(p, 160);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && PlayerSpells.current(p).practice(Spell.School.WATER) == 0,
                "Empty aim settled Waterfall");
        h.setBlock(GROUND.above(5).south(), Blocks.STONE);
        p.setXRot(0);
        chant(p, 159);
        h.assertTrue(PlayerChants.active(p) && !data.supplying(mouth, h.getLevel().getGameTime()), "Early cast");
        PlayerChants.interrupt(p);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100, "Cancelled cast charged");
        chant(p, 160);
        h.assertTrue(data.supplying(mouth, h.getLevel().getGameTime()) && p.getData(PlayerMana.MANA) == 88
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Wrong face, mana or practice");
        p.setYRot(180);
        h.runAfterDelay(9, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Full cooldown too short");
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(data.wet(mouth, h.getLevel().getGameTime()) && data.wet(center, h.getLevel().getGameTime())
                    && h.getLevel().isEmptyBlock(mouth), "Moving caster moved the water or wrote a source");
            p.setYRot(0);
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                    new ChantMastery(ChantMastery.THRESHOLD, ChantMastery.THRESHOLD, 0)));
            chant(p, 60);
            h.assertTrue(p.getData(PlayerMana.MANA) == 76, "Shortened recast at tick 10 failed");
        });
        h.runAfterDelay(20, () -> {
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER, ConfinementGameTests.SILENT));
            chant(p, 6);
            h.assertTrue(p.getData(PlayerMana.MANA) == 64, "Silent recast failed");
        });
        h.runAfterDelay(39, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Silent cooldown too short");
        });
        h.runAfterDelay(40, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Silent cooldown exceeded 20 ticks");
            PlayerChants.interrupt(p);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void waterfallRangeAndUltraWarm(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(13, 4, 2));
        var p = caster(h, origin);
        h.setBlock(new BlockPos(13, 5, 34), Blocks.STONE);
        p.setPos(p.getX(), p.getY(), origin.getZ());
        h.assertTrue(origin.above().south(31).equals(Waterfalls.aim(p)), "Waterfall missed exact reach");
        p.setPos(p.getX(), p.getY(), origin.getZ() - .01);
        h.assertTrue(Waterfalls.aim(p) == null, "Waterfall exceeded 32 blocks");
        var nether = level.getServer().getLevel(Level.NETHER);
        h.assertTrue(nether != null && nether.dimensionType().ultraWarm(), "No real ultra-warm fixture");
        var hot = new FakePlayer(nether, new GameProfile(UUID.randomUUID(), "HotWater"));
        SpellTestContent.prepareCaster(hot);
        SpellCommands.grant(hot, SpellData.catalog().find(Spell.WATERFALL));
        hot.setPos(5.5, 80, 5.5);
        hot.setYRot(0);
        var target = hot.blockPosition().south(4).above();
        var before = nether.getBlockState(target);
        var air = nether.getBlockState(target.north());
        try {
            nether.setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
            nether.setBlockAndUpdate(target.north(), Blocks.AIR.defaultBlockState());
            hot.setPos(Vec3.atBottomCenterOf(target.north(2).below()));
            h.assertTrue(target.north().equals(Waterfalls.aim(hot)), "Hot dimension aim must otherwise be valid");
            chant(hot, 160);
            h.assertTrue(hot.getData(PlayerMana.MANA) == 100 && PlayerSpells.current(hot).practice(Spell.School.WATER) == 0
                    && !Waterfalls.get(nether).supplying(target.north(), nether.getGameTime()), "Nether cast settled");
            PlayerChants.start(hot);
            h.assertTrue(PlayerChants.active(hot), "Nether rejection started cooldown");
            PlayerChants.interrupt(hot);
        } finally {
            nether.setBlockAndUpdate(target.north(), air);
            nether.setBlockAndUpdate(target, before);
        }
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterfallStepsRunoutAndWalls(GameTestHelper h) {
        var center = floor(h);
        var level = h.getLevel();
        for (int z = -1; z <= 3; z++)
            h.setBlock(GROUND.south(z), Blocks.STONE);
        var top = center.above();
        var flow = WaterfallFlow.trace(level, top, 100);
        h.assertTrue(flow.at(center.east()) != null && flow.at(center.east()).run() == 0,
                "First drop did not reset the horizontal budget");
        h.assertTrue(flow.at(center.east(8)) != null && flow.at(center.east(9)) == null,
                "Waterfall flat run must stop at seven after landing");
        h.assertTrue(flow.at(center) == null && flow.at(center.south(2)) == null
                && flow.at(center.south(4)) != null, "Crossed solid stone or failed to round it");
        var lip = flow.at(top.east());
        h.assertTrue(lip.falling() && !lip.wet(2) && lip.wet(3) && lip.wet(482) && !lip.wet(483),
                "Waterfall did not advance and retreat in upstream order");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterfallStaggeredDrainKeepsPoolAndLava(GameTestHelper h) {
        var center = floor(h);
        var level = h.getLevel();
        var first = center.west(2).above(4);
        var second = center.east(2).above(4);
        var pool = center.south(2).below();
        var lava = center.north(2).below();
        level.setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(lava, Blocks.LAVA.defaultBlockState());
        var data = new Waterfalls();
        data.open(first, 0, UUID.randomUUID());
        data.open(second, 70, UUID.randomUUID());
        var saved = Waterfalls.load(data.save(new CompoundTag(), level.registryAccess()));
        saved.advance(level, 479);
        h.assertTrue(saved.wet(first, 479) && saved.wet(second, 479) && saved.wet(center, 479),
                "No overlap before first deadline");
        saved.advance(level, 480);
        h.assertTrue(!saved.wet(first, 480) && saved.wet(first.below(), 480) && saved.wet(second, 480),
                "Wrong outlet or instant downstream drain at 480");
        saved.advance(level, 540);
        h.assertTrue(!saved.wet(first, 540) && saved.wet(second, 540) && saved.wet(center, 540),
                "First expiry stole shared water");
        saved.advance(level, 550);
        h.assertTrue(!saved.wet(second, 550) && saved.wet(center, 550), "Second outlet deadline");
        saved.advance(level, 590);
        h.assertTrue(saved.empty() && level.getFluidState(pool).isSource() && level.getBlockState(pool).is(Blocks.WATER)
                && level.getBlockState(lava).is(Blocks.LAVA) && level.getFluidState(lava).isSource()
                && level.isEmptyBlock(first) && level.isEmptyBlock(second), "Damaged pool, lava or left an outlet");
        var water = WaterfallFlow.trace(level, pool.above(4), 30);
        var steam = WaterfallFlow.trace(level, lava.above(4), 30);
        h.assertTrue(water.at(pool.above()).bed() == WaterfallFlow.Bed.POOL && water.at(pool) == null
                && steam.at(lava.above()).bed() == WaterfallFlow.Bed.LAVA && steam.at(lava) == null,
                "Waterfall entered a natural pool or lava");
        var bank = WaterfallFlow.trace(level, pool.north().above(), 30);
        h.assertTrue(water.at(pool.above()).sheet() && steam.at(lava.above()).sheet()
                && bank.at(pool.above()) != null && bank.at(pool.above()).sheet() && bank.at(pool.above()).impact(),
                "Missing final waterfall sheet over pool or lava");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus")
    public static void waterfallGentleContactAndProtectedFire(GameTestHelper h) {
        var center = floor(h);
        var level = h.getLevel();
        var p = caster(h, center.north(5));
        var mob = ConfinementGameTests.pig(h, Vec3.atBottomCenterOf(center.east(2)));
        mob.igniteForSeconds(15);
        var fire = center.west(2);
        var kept = center.west(3);
        level.setBlockAndUpdate(fire, Blocks.FIRE.defaultBlockState());
        level.setBlockAndUpdate(kept, Blocks.FIRE.defaultBlockState());
        boolean[] denied = {false};
        Consumer<BlockEvent.BreakEvent> veto = event -> {
            if (event.getPos().equals(kept)) {
                event.setCanceled(true);
                denied[0] = true;
            }
        };
        var flow = WaterfallFlow.trace(level, center, 40);
        NeoForge.EVENT_BUS.addListener(veto);
        try {
            Waterfalls.extinguish(level, p, flow, 40);
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }
        h.assertTrue(denied[0] && level.isEmptyBlock(fire) && level.getBlockState(kept).is(Blocks.FIRE),
                "Missed fire or ignored cancellation");
        var data = new Waterfalls();
        data.open(center, 0, p.getUUID());
        float health = mob.getHealth();
        data.advance(level, 40);
        double first = mob.getDeltaMovement().x;
        data.advance(level, 41);
        h.assertTrue(!mob.isOnFire() && mob.getHealth() == health && first > 0
                && mob.getDeltaMovement().x > first && mob.getDeltaMovement().x < .2,
                "Waterfall missed gentle continuous push, extinguish or caused direct damage");
        h.succeed();
    }
}
