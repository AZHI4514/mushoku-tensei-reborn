package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class BlizzardGameTests {
    private static final BlockPos CENTER = new BlockPos(7, 3, 7);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "IceCaster"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER)));
        return p;
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static LivingEntity target(GameTestHelper h, BlockPos pos) {
        var pig = h.spawn(EntityType.PIG, pos);
        pig.setNoGravity(true);
        pig.setNoAi(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        pig.setHealth(40);
        return pig;
    }

    @GameTest(template = "gametest_empty")
    public static void blizzardBookGateAndBurstProtocol(GameTestHelper h) {
        var p = caster(h);
        var spell = SpellCommands.resolve(ResourceLocation.parse("water_blizzard_storm"));
        h.assertTrue(spell != null && spell.id().equals(Spell.BLIZZARD) && spell.rank() == Spell.Rank.ADVANCED
                && spell.school() == Spell.School.WATER && spell.mana() == 30 && spell.chantTicks() == 240
                && spell.recoveryTicks() == 20, "Invalid Blizzard chapter");
        var hand = InteractionHand.MAIN_HAND;
        var id = ResourceLocation.parse(Spell.BLIZZARD);
        p.setItemInHand(hand, ModItems.WATER_BOOK.toStack());
        for (int n : new int[]{49, 50}) {
            p.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.WATER,
                    new SpellProgress.Practice(Spell.School.WATER, n)), Spell.WATER));
            var expected = n == 49 ? SpellUiPackets.Outcome.INSUFFICIENT : SpellUiPackets.Outcome.LEARNED;
            h.assertTrue(PlayerSpells.learnFromBook(p, hand, id) == expected, "Wrong gate at " + n);
        }
        h.assertTrue(PlayerSpells.current(p).knows(spell) && Spell.WATER.equals(PlayerSpells.current(p).selected()),
                "Learning must preserve selection");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            var packet = new BlizzardBurst(h.getLevel().dimension().location(), UUID.randomUUID(), 683L, p.position(),
                    List.of(p.position().add(6, .8, -1), p.position().add(-3.1, 0, .5)));
            BlizzardBurst.CODEC.encode(buf, packet);
            h.assertTrue(packet.equals(BlizzardBurst.CODEC.decode(buf)) && !buf.isReadable(), "Burst packet");
        } finally {
            buf.release();
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", batch = "blizzard_abort")
    public static void blizzardReleaseOrLostManaNeverCreatesASpray(GameTestHelper h) {
        var p = caster(h);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.BLIZZARD));
        var bystander = target(h, CENTER.east(1));
        chant(p, 239);
        h.assertTrue(PlayerChants.active(p), "Chant completed early");
        PlayerChants.interrupt(p);
        h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 100, "Early release charged mana");
        chant(p, 239);
        PlayerMana.set(p, 29);
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.runAfterDelay(22, () -> {
            h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 29
                    && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Failed chant settled");
            h.assertTrue(bystander.getHealth() == 40, "Cancelled burst hit a bystander");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "blizzard_edge")
    public static void blizzardReachesDownAndExactlyTwelveBlocks(GameTestHelper h) {
        var p = caster(h);
        var start = new BlockPos(1, 6, 1);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(start)));
        SpellCommands.grant(p, SpellData.catalog().find(Spell.BLIZZARD));
        var edge = target(h, start.east(12));
        var outside = target(h, start.south(12));
        var below = target(h, start.below(4));
        // Both hitboxes overlap the search volume. Only the first target's axis is in range.
        edge.setPos(p.position().add(12, .25, 0));
        outside.setPos(p.position().add(0, .25, 12.01));
        chant(p, 240);
        h.runAfterDelay(12, () -> {
            h.assertTrue(below.getHealth() == 24, "Missing downward shard");
            h.assertTrue(edge.getHealth() == 40, "The outer edge was hit too early");
        });
        h.runAfterDelay(22, () -> {
            h.assertTrue(edge.getHealth() == 24, "The 12-block boundary must be included");
            h.assertTrue(outside.getHealth() == 40, "Shards exceeded the 12-block boundary");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", batch = "blizzard_flight")
    public static void blizzardSweepsBothSidesAndAboveButStopsAtGlassAndRisingWalls(GameTestHelper h) {
        var p = caster(h);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.BLIZZARD));
        var east = target(h, CENTER.east(6));
        var west = target(h, CENTER.west(6));
        var high = target(h, CENTER.above(5));
        var behindGlass = target(h, CENTER.north(6));
        var behindWall = target(h, CENTER.south(6));
        h.setBlock(CENTER.north(3), Blocks.GLASS);
        var rise = new EarthRise(h.getLevel().dimension().location(), UUID.randomUUID(), h.absolutePos(CENTER.south(3)),
                Direction.SOUTH, EarthRise.Form.WALL, 0, FortressPlan.columns(FortressPlan.Mode.WALL), 0, 240,
                ChantPackets.Phase.CHANTING);
        var wall = new EarthCollision(h.getLevel(), rise);
        wall.update(70);
        chant(p, 240);
        h.assertTrue(!PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 70
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 1, "Wrong payment or practice");
        p.setPos(p.position().add(0, 0, -2));
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Bypassed recovery");
        h.runAfterDelay(4, () -> h.assertTrue(east.getHealth() == 40 && west.getHealth() == 40,
                "Damage preceded the wave"));
        h.runAfterDelay(22, () -> {
            wall.close();
            h.assertTrue(east.getHealth() == 24 && west.getHealth() == 24 && high.getHealth() == 24,
                    "Missing or repeated shard hit " + east.getHealth() + "/" + west.getHealth() + "/" + high.getHealth());
            h.assertTrue(behindGlass.getHealth() == 40 && behindWall.getHealth() == 40, "Shards went through cover");
            h.assertTrue(h.getBlockState(CENTER.north(3)).is(Blocks.GLASS), "Shards modified terrain");
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Recovery never ended");
            PlayerChants.interrupt(p);
            h.succeed();
        });
    }
}
