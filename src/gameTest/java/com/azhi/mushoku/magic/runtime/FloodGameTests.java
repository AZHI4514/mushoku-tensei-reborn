package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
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
public class FloodGameTests {
    private static final BlockPos ORIGIN = new BlockPos(13, 4, 8);

    private static ServerPlayer caster(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "FloodCaster"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(ORIGIN)));
        player.setYRot(0);
        SpellTestContent.prepareCaster(player);
        SpellCommands.grant(player, SpellData.catalog().find(Spell.FLOOD));
        for (int x = -10; x <= 10; x++) for (int z = -1; z <= 22; z++)
            h.setBlock(ORIGIN.offset(x, -1, z), Blocks.STONE);
        return player;
    }

    private static void chant(ServerPlayer player, int ticks) {
        PlayerChants.start(player);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    private static boolean source(GameTestHelper h, BlockPos pos) {
        var state = h.getBlockState(pos);
        return state.is(Blocks.WATER) && state.getFluidState().isSource();
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 210)
    public static void floodFootprintAndDrain(GameTestHelper h) {
        var p = caster(h);
        var old = ORIGIN.south(10);
        var changed = ORIGIN.south(8).above(2);
        h.setBlock(old, Blocks.WATER);
        chant(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(p.getData(PlayerMana.MANA) == 100 && !source(h, ORIGIN.south()), "Interrupted flood settled");
        chant(p, 160);
        h.assertTrue(source(h, ORIGIN.south()) && !source(h, ORIGIN.south(2)) && p.getData(PlayerMana.MANA) == 88
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Bad flood launch, payment or practice");
        h.runAfterDelay(9, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Full cooldown ended before 10 ticks");
        });
        h.runAfterDelay(10, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Full cooldown exceeded 10 ticks");
            PlayerChants.interrupt(p);
        });
        h.runAfterDelay(25, () -> {
            for (int x = -8; x <= 8; x++) for (int y = 0; y < 5; y++)
                h.assertTrue(source(h, ORIGIN.offset(x, y, 20)), "Missing full source at " + x + "/" + y);
            for (var pos : List.of(ORIGIN.south(21), ORIGIN.offset(9, 0, 20), ORIGIN.offset(0, 5, 20), ORIGIN))
                h.assertTrue(!source(h, pos), "Source beyond 20x17x5 at " + pos);
            h.assertTrue(!FloodWater.get(h.getLevel()).owns(h.absolutePos(old)), "Claimed natural water");
            h.setBlock(changed, Blocks.GOLD_BLOCK);
        });
        h.runAfterDelay(98, () -> h.assertTrue(source(h, ORIGIN.south().above(4)), "Drained too soon"));
        h.runAfterDelay(123, () -> {
            h.assertTrue(source(h, old) && h.getBlockState(changed).is(Blocks.GOLD_BLOCK), "Lost original water or new block");
            for (int x = -10; x <= 10; x++) for (int z = -1; z <= 22; z++) for (int y = 0; y < 6; y++) {
                var pos = ORIGIN.offset(x, y, z);
                h.assertTrue(pos.equals(old) || !source(h, pos), "Residual source after five seconds at " + pos);
            }
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 180)
    public static void floodUsesVanillaContact(GameTestHelper h) {
        var player = caster(h);
        var flame = ORIGIN.south();
        var lava = flame.east();
        var flow = flame.west();
        h.setBlock(flame, Blocks.FIRE);
        h.setBlock(lava, Blocks.LAVA);
        h.setBlock(flow, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 3));
        h.assertTrue(h.getBlockState(flame).is(Blocks.FIRE) && h.getBlockState(lava).is(Blocks.LAVA)
                && h.getBlockState(flow).is(Blocks.LAVA), "Invalid fire or lava fixture");
        h.assertTrue(FloodFlush.launch(player) && source(h, flame), "Did not replace vanilla fire with water");
        h.assertTrue(h.getBlockState(lava).is(Blocks.OBSIDIAN), "Lava source did not cool to obsidian");
        h.assertTrue(h.getBlockState(flow).is(Blocks.COBBLESTONE), "Flowing lava did not use vanilla cobblestone reaction");
        var mob = new Villager(EntityType.VILLAGER, h.getLevel());
        mob.setNoAi(true);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(flame)));
        mob.igniteForSeconds(10);
        h.getLevel().addFreshEntity(mob);
        h.runAfterDelay(4, () -> h.assertTrue(mob.isInWater() && !mob.isOnFire(), "Late entrant missed vanilla wetness"));
        h.runAfterDelay(125, () -> {
            h.assertTrue(h.getBlockState(lava).is(Blocks.OBSIDIAN) && h.getBlockState(flow).is(Blocks.COBBLESTONE),
                    "Retreat undid vanilla solidification");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void floodSinglePushAndShields(GameTestHelper h) {
        var p = caster(h);
        var mob = new Villager(EntityType.VILLAGER, h.getLevel());
        mob.setNoAi(true);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(ORIGIN.south())).add(0, 0, .48));
        h.getLevel().addFreshEntity(mob);
        for (int x = -6; x <= 6; x++) for (int y = 0; y <= 5; y++)
            h.setBlock(ORIGIN.offset(x, y, 6), Blocks.STONE);
        h.setBlock(ORIGIN.south(3).above(2), Blocks.GLASS);
        h.assertTrue(FloodFlush.launch(p) && mob.getDeltaMovement().z > .8 && mob.getHealth() == 20, "No first shove or dealt damage");
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setNoGravity(true);
        h.runAfterDelay(4, () -> h.assertTrue(mob.getDeltaMovement().length() < .35, "Second impulse on the same target"));
        h.runAfterDelay(21, () -> {
            h.assertTrue(source(h, ORIGIN.south(3).above()) && h.getBlockState(ORIGIN.south(3).above(2)).is(Blocks.GLASS)
                    && !source(h, ORIGIN.south(3).above(3)), "Wave crossed a low ceiling");
            h.assertTrue(!source(h, ORIGIN.south(9)) && h.getBlockState(ORIGIN.south(6)).is(Blocks.STONE),
                    "Projected through a solid wall");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void floodDeniedPlacementRefunds(GameTestHelper h) {
        var p = caster(h);
        boolean[] seen = {false};
        Consumer<BlockEvent.EntityMultiPlaceEvent> deny = e -> {
            if (e.getEntity() == p) {
                seen[0] = true;
                e.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(deny);
        try {
            chant(p, 160);
        } finally {
            NeoForge.EVENT_BUS.unregister(deny);
        }
        h.assertTrue(seen[0] && h.getBlockState(ORIGIN.south()).isAir() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Denied wave left water or settled");
        PlayerChants.start(p);
        h.assertTrue(PlayerChants.active(p), "Rejected launch started cooldown");
        PlayerChants.interrupt(p);
        h.succeed();
    }

    @GameTest(template = "gametest_exodus", timeoutTicks = 220)
    public static void floodOverlapExtendsAndExpires(GameTestHelper h) {
        var p = caster(h);
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                new ChantMastery(THRESHOLD, THRESHOLD, THRESHOLD)));
        chant(p, 6);
        h.assertTrue(p.getData(PlayerMana.MANA) == 88 && source(h, ORIGIN.south()), "Silent release");
        h.runAfterDelay(19, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Silent cooldown too short");
        });
        h.runAfterDelay(20, () -> {
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.WATER,
                    new ChantMastery(THRESHOLD, THRESHOLD, 0)));
            chant(p, 60);
            h.assertTrue(p.getData(PlayerMana.MANA) == 76, "Shortened overlapping cast failed");
        });
        h.runAfterDelay(105, () -> h.assertTrue(source(h, ORIGIN.south()), "First cast drained the second cast"));
        h.runAfterDelay(145, () -> {
            h.assertTrue(!source(h, ORIGIN.south()) && !source(h, ORIGIN.south(20)), "Overlapping waves left sources");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus")
    public static void floodRestoresOriginWithoutClaimingRunoff(GameTestHelper h) {
        var player = caster(h);
        var level = h.getLevel();
        var feet = player.blockPosition();
        var donor = feet.south().east();
        var side = feet.east();
        var local = new FloodWater();
        local.hold(donor, level.getGameTime(), new FloodOrigin(player));
        h.assertTrue(!local.blockReturn(donor, side), "Sideways runoff was blocked");
        var tag = local.save(new CompoundTag(), level.registryAccess());
        var restored = FloodWater.load(tag);
        h.assertTrue(restored.owns(donor) && !restored.owns(side) && restored.blockReturn(side, feet),
                "Reload lost the original footprint or leased a flowing block");
        h.assertTrue(!restored.blockReturn(feet.north(), feet), "Independent water inherited the guard");
        tag.remove("Origins");
        var legacy = FloodWater.load(tag);
        h.assertTrue(legacy.owns(donor) && !legacy.blockReturn(side, feet), "Old source-only saves changed");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void floodLeaseAndFrontRoundTrip(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var leases = new FloodWater();
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        leases.hold(pos, 400);
        var restored = FloodWater.load(leases.save(new CompoundTag(), level.registryAccess()));
        restored.drain(level, 499);
        h.assertTrue(restored.owns(pos) && level.getBlockState(pos).is(Blocks.WATER), "Lost saved lease");
        restored.drain(level, 500);
        h.assertTrue(!restored.owns(pos) && level.getBlockState(pos).isAir(), "Reloaded lease never expired");
        var front = new FloodFront(level.dimension().location(), 43, 27, List.of(pos, pos.south()));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            FloodFront.CODEC.encode(buf, front);
            h.assertTrue(FloodFront.CODEC.decode(buf).equals(front) && !buf.isReadable(), "Corrupt front packet");
        } finally {
            buf.release();
        }
        h.succeed();
    }
}
