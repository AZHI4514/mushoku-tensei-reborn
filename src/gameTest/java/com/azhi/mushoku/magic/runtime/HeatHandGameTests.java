package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class HeatHandGameTests {
    private static final BlockPos FOOT = new BlockPos(7, 4, 7);
    // Eyes 0.06 above the floor of this row, inside even a single snow layer.
    private static final BlockPos EYE = FOOT.above(2);
    private static final BlockPos TARGET = EYE.south(2);

    private static ServerPlayer caster(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "HeatCaster"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(FOOT)).add(0, .44, 0));
        p.setYRot(0);
        p.setXRot(0);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.HEAT_HAND));
        return p;
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static void end(ServerPlayer p) {
        HeatHandCast.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandCancelManaAndPractice(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(TARGET, Blocks.POWDER_SNOW);
        p.setTicksFrozen(144);
        chant(p, 99);
        PlayerChants.interrupt(p);
        h.assertTrue(p.getTicksFrozen() == 144 && p.getData(PlayerMana.MANA) == 10
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 0
                && h.getBlockState(TARGET).is(Blocks.POWDER_SNOW), "Cancelled warmth settled");
        chant(p, 99);
        PlayerMana.set(p, 3);
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(p.getTicksFrozen() == 144 && p.getData(PlayerMana.MANA) == 3
                && h.getBlockState(TARGET).is(Blocks.POWDER_SNOW), "Insufficient mana melted snow");
        PlayerMana.fill(p);
        chant(p, 100);
        h.assertTrue(!PlayerChants.active(p) && p.getTicksFrozen() == 0 && p.getData(PlayerMana.MANA) == 6
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 1
                && h.getBlockState(TARGET).isAir(), "Full chant must spend four, thaw and vaporize powder snow");
        chant(p, 100);
        h.assertTrue(p.getData(PlayerMana.MANA) == 2 && PlayerSpells.current(p).practice(Spell.School.FIRE) == 2,
                "Dry cast must warm, with no full recovery");
        end(p);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandShortAndSilent(GameTestHelper h) {
        long goal = ChantMastery.THRESHOLD;
        for (int duration : List.of(40, 5)) {
            var p = caster(h);
            boolean silent = duration == 5;
            int cd = silent ? 10 : 4;
            p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.FIRE,
                    new ChantMastery(goal, goal, silent ? goal : 0)));
            p.setTicksFrozen(100);
            chant(p, duration - 1);
            h.assertTrue(PlayerChants.active(p) && p.getTicksFrozen() == 100, "Premature thaw " + duration);
            PlayerChants.tick(new PlayerTickEvent.Post(p));
            var mastery = PlayerSpells.current(p).mastery(Spell.School.FIRE);
            h.assertTrue(!PlayerChants.active(p) && p.getTicksFrozen() == 0 && p.getData(PlayerMana.MANA) == 6
                    && (silent ? mastery.silent() : mastery.shortened()) == goal + 1, "Wrong short cast " + duration);
            h.runAfterDelay(cd - 1, () -> {
                PlayerChants.start(p);
                h.assertTrue(!PlayerChants.active(p), "Recovered too soon " + cd);
            });
            h.runAfterDelay(cd, () -> {
                PlayerChants.start(p);
                h.assertTrue(PlayerChants.active(p), "Late cooldown " + cd);
                PlayerChants.interrupt(p, false);
                end(p);
                if (silent) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress", timeoutTicks = 270)
    public static void heatHandMeltsOneSphereWithoutRetargeting(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(TARGET.below(), Blocks.STONE);
        h.setBlock(TARGET, Blocks.SNOW);
        h.setBlock(TARGET.south(), Blocks.POWDER_SNOW);
        h.setBlock(TARGET.east(5), Blocks.SNOW_BLOCK);
        var water = List.of(Blocks.ICE, Blocks.FROSTED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
        var positions = List.of(TARGET.west(3).above(4),
                TARGET.west(), TARGET.east(2).below(3), TARGET.north(5));
        for (int i = 0; i < water.size(); i++) h.setBlock(positions.get(i), water.get(i));
        var outside = TARGET.east(5).above();
        h.setBlock(outside, Blocks.BLUE_ICE);
        chant(p, 100);
        h.assertTrue(h.getBlockState(TARGET).isAir() && h.getBlockState(TARGET.below()).is(Blocks.STONE),
                "Snow layer should disappear without changing stone");
        h.assertTrue(h.getBlockState(TARGET.south()).isAir() && h.getBlockState(TARGET.east(5)).isAir(),
                "Powder snow and boundary snow block must vaporize even beside melting ice");
        for (int i = 0; i < water.size(); i++) {
            var state = h.getBlockState(positions.get(i));
            h.assertTrue(state.is(Blocks.WATER) && state.getFluidState().isSource(),
                    "Missing water source for " + water.get(i) + " at " + positions.get(i) + " got " + state);
        }
        h.assertTrue(h.getBlockState(outside).is(Blocks.BLUE_ICE), "Melt reached outside five-block sphere");
        var turn = EYE.east(3);
        h.setBlock(turn, Blocks.PACKED_ICE);
        p.setYHeadRot(0);
        p.setYRot(-90);
        for (int t = 1; t <= 240; t++) {
            int age = t;
            h.runAfterDelay(age, () -> {
                p.setTicksFrozen(40);
                HeatHandCast.tick(new PlayerTickEvent.Post(p));
                h.assertTrue(h.getBlockState(turn).is(Blocks.PACKED_ICE), "Heat Hand melted again at tick " + age);
                h.assertTrue(p.getTicksFrozen() == (age < 240 ? 0 : 40), "Wrong warmth lifetime at " + age);
                if (age == 240) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandSnowFieldLeavesNoWater(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(TARGET, Blocks.SNOW_BLOCK);
        h.setBlock(TARGET.above(), Blocks.POWDER_SNOW);
        var snow = new ArrayList<>(List.of(TARGET, TARGET.above()));
        for (int layers = 1; layers <= 8; layers++) {
            var pos = TARGET.south().east(layers - 4);
            h.setBlock(pos.below(), Blocks.STONE);
            h.setBlock(pos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
            snow.add(pos);
        }
        var outside = TARGET.east(5).above();
        h.setBlock(outside, Blocks.SNOW_BLOCK);
        chant(p, 100);
        for (var pos : snow) {
            var state = h.getBlockState(pos);
            h.assertTrue(state.isAir(), "Snow must vaporize without leaving water at " + pos + ", got " + state);
        }
        h.assertTrue(h.getBlockState(outside).is(Blocks.SNOW_BLOCK), "Snow outside the sphere was removed");
        end(p);
        h.succeed();
    }

    @GameTest(template = "gametest_empty", batch = "heat_nether")
    public static void heatHandEvaporatesIceAndSnowInTheNether(GameTestHelper h) {
        var nether = h.getLevel().getServer().getLevel(Level.NETHER);
        var p = new FakePlayer(nether, new GameProfile(UUID.randomUUID(), "HeatNether"));
        var target = new BlockPos(8, nether.getMaxBuildHeight() - 8, 8);
        p.setPos(Vec3.atCenterOf(target).add(0, -p.getEyeHeight(), -2));
        p.setYRot(0);
        p.setXRot(0);
        var samples = List.of(Blocks.POWDER_SNOW, Blocks.SNOW_BLOCK, Blocks.ICE, Blocks.FROSTED_ICE,
                Blocks.PACKED_ICE, Blocks.BLUE_ICE);
        var positions = List.of(target, target.west(), target.east(), target.east(2), target.west(3), target.east(5));
        var originals = positions.stream().map(nether::getBlockState).toList();
        try {
            for (int i = 0; i < samples.size(); i++)
                nether.setBlockAndUpdate(positions.get(i), samples.get(i).defaultBlockState());
            h.assertTrue(HeatHandCast.melt(p).equals(Optional.of(target)), "Nether melt missed the ice field");
            for (var pos : positions)
                h.assertTrue(nether.getBlockState(pos).isAir(), "Nether melt left water or ice at " + pos);
        } finally {
            for (int i = 0; i < originals.size(); i++) nether.setBlockAndUpdate(positions.get(i), originals.get(i));
        }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandChecksEveryBlock(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(TARGET, Blocks.BLUE_ICE);
        h.setBlock(TARGET.west(), Blocks.PACKED_ICE);
        h.setBlock(TARGET.east(), Blocks.SNOW_BLOCK);
        h.setBlock(TARGET.above(), Blocks.CHEST);
        Consumer<BlockEvent.BreakEvent> protect = event -> {
            if (event.getPlayer() != p) return;
            if (event.getPos().equals(h.absolutePos(TARGET.west()))) event.setCanceled(true);
            if (event.getPos().equals(h.absolutePos(TARGET.east()))) h.setBlock(TARGET.east(), Blocks.STONE);
        };
        NeoForge.EVENT_BUS.addListener(protect);
        try {
            h.assertTrue(HeatHandCast.melt(p).equals(Optional.of(h.absolutePos(TARGET)))
                    && h.getBlockState(TARGET).is(Blocks.WATER), "Could not target blue ice");
            h.assertTrue(h.getBlockState(TARGET.west()).is(Blocks.PACKED_ICE)
                    && h.getBlockState(TARGET.east()).is(Blocks.STONE)
                    && h.getBlockState(TARGET.above()).is(Blocks.CHEST), "Range melt bypassed per-block protection");
        } finally { NeoForge.EVENT_BUS.unregister(protect); }
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandHonorsProtectionObstructionsAndReach(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(TARGET, Blocks.POWDER_SNOW);
        for (var wall : List.of(Blocks.STONE, Blocks.GLASS)) {
            h.setBlock(EYE.south(), wall);
            h.assertTrue(HeatHandCast.melt(p).isEmpty() && h.getBlockState(EYE.south()).is(wall)
                    && h.getBlockState(TARGET).is(Blocks.POWDER_SNOW), "Melted through " + wall);
        }
        h.setBlock(EYE.south(), Blocks.AIR);
        p.getAbilities().mayBuild = false;
        h.assertTrue(HeatHandCast.melt(p).isEmpty() && h.getBlockState(TARGET).is(Blocks.POWDER_SNOW),
                "Melted without build permission");
        p.getAbilities().mayBuild = true;
        int[] checks = {0};
        Consumer<BlockEvent.BreakEvent> veto = event -> {
            if (event.getPlayer() == p && event.getPos().equals(h.absolutePos(TARGET))) {
                checks[0]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try {
            h.assertTrue(HeatHandCast.melt(p).isEmpty() && checks[0] == 1
                    && h.getBlockState(TARGET).is(Blocks.POWDER_SNOW), "Ignored snow break veto");
        } finally { NeoForge.EVENT_BUS.unregister(veto); }
        h.setBlock(TARGET, Blocks.AIR);
        var far = EYE.south(5);
        h.setBlock(far, Blocks.POWDER_SNOW);
        h.assertTrue(HeatHandCast.melt(p).isEmpty() && h.getBlockState(far).is(Blocks.POWDER_SNOW),
                "Reached snow 4.5 blocks away");
        p.setPos(p.position().add(0, 0, .5));
        h.assertTrue(HeatHandCast.melt(p).equals(Optional.of(h.absolutePos(far))), "Missed snow at exactly 4 blocks");
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandWarmsPlayersOnlyOnBothSidesOfVanillaTick(GameTestHelper h) {
        var p = caster(h);
        var friend = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "HeatFriend"));
        var pig = h.spawn(EntityType.PIG, FOOT.east());
        pig.setTicksFrozen(90);
        chant(p, 100);
        friend.setPos(p.position().add(0, 0, 2));
        friend.setTicksFrozen(150);
        HeatHandCast.before(new PlayerTickEvent.Pre(friend));
        h.assertTrue(friend.getTicksFrozen() == 0, "Frozen player at two blocks risks damage");
        friend.setTicksFrozen(1);
        HeatHandCast.tick(new PlayerTickEvent.Post(friend));
        h.assertTrue(friend.getTicksFrozen() == 0, "Powder snow accumulated in warmth");
        p.setPos(p.position().add(0, 0, -.01));
        friend.setTicksFrozen(123);
        HeatHandCast.tick(new PlayerTickEvent.Post(friend));
        h.assertTrue(friend.getTicksFrozen() == 123 && pig.getTicksFrozen() == 90 && !pig.isOnFire()
                && !p.isOnFire() && !friend.isOnFire(), "Affected a mob, distant player or ignited a target");
        end(p);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress", timeoutTicks = 280)
    public static void heatHandOverlapsAndLateTracking(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var viewer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "HeatObserver"));
        var received = new ArrayList<HeatHandView>();
        viewer.connection = new ServerGamePacketListenerImpl(level.getServer(), viewer.connection.getConnection(), viewer,
                CommonListenerCookie.createInitial(viewer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom
                        && custom.payload() instanceof HeatHandView view) received.add(view);
            }
        };
        chant(p, 100);
        h.runAfterDelay(7, () -> {
            h.setBlock(TARGET, Blocks.POWDER_SNOW);
            chant(p, 100);
            NeoForge.EVENT_BUS.post(new PlayerEvent.StartTracking(viewer, p));
            h.assertTrue(received.isEmpty(), "Late tracking replayed the hand or steam");
            h.assertTrue(h.getBlockState(TARGET).isAir(), "Second cast left powder snow or water");
        });
        for (int t : List.of(20, 27, 227, 240, 246, 247)) {
            h.runAfterDelay(t, () -> {
                h.setBlock(TARGET, Blocks.POWDER_SNOW);
                p.setTicksFrozen(55);
                HeatHandCast.tick(new PlayerTickEvent.Post(p));
                h.assertTrue(h.getBlockState(TARGET).is(Blocks.POWDER_SNOW), "Old or new cast melted again at " + t);
                h.assertTrue((p.getTicksFrozen() == 0) == (t < 247), "Wrong overlap expiry at " + t);
                if (t == 247) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandAimIgnoresStaleHeadRotation(GameTestHelper h) {
        var p = caster(h);
        p.setYHeadRot(0);
        p.setYRot(90);
        h.setBlock(TARGET, Blocks.POWDER_SNOW);
        h.setBlock(EYE.west(2), Blocks.POWDER_SNOW);
        h.setBlock(EYE.west(6), Blocks.ICE);
        chant(p, 100);
        h.assertTrue(h.getBlockState(EYE.west(6)).is(Blocks.WATER) && h.getBlockState(EYE.west(2)).isAir(),
                "Heat Hand followed stale head yaw instead of current aim");
        end(p);
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandPayloadAndCleanup(GameTestHelper h) {
        var p = caster(h);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            for (var pos : List.of(Optional.of(TARGET), Optional.<BlockPos>empty())) {
                var view = new HeatHandView(p.level().dimension().location(), p.getUUID(), 123456789L, pos.isEmpty(), pos);
                HeatHandView.CODEC.encode(buf, view);
                h.assertTrue(view.equals(HeatHandView.CODEC.decode(buf)) && !buf.isReadable(), "Heat packet mismatch");
            }
        } finally { buf.release(); }
        List<Runnable> endings = List.of(
                () -> HeatHandCast.death(new LivingDeathEvent(p, p.damageSources().generic())),
                () -> HeatHandCast.travel(new PlayerEvent.PlayerChangedDimensionEvent(p, p.level().dimension(), Level.NETHER)),
                () -> end(p));
        for (var finish : endings) {
            p.setTicksFrozen(101);
            HeatHandCast.activate(p);
            h.assertTrue(p.getTicksFrozen() == 0, "Missing initial warmth");
            finish.run();
            p.setTicksFrozen(102);
            HeatHandCast.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(p.getTicksFrozen() == 102, "Warmth survived cleanup");
        }
        h.succeed();
    }
}
