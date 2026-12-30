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
                && h.getBlockState(TARGET).isAir(), "Full chant must spend four, thaw and melt once");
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
    public static void heatHandTracksAimOneBlockPerSecond(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(TARGET.below(), Blocks.STONE);
        h.setBlock(TARGET, Blocks.SNOW);
        h.setBlock(TARGET.south(), Blocks.POWDER_SNOW);
        var turn = EYE.east(3);
        h.setBlock(turn, Blocks.POWDER_SNOW);
        chant(p, 100);
        HeatHandCast.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(h.getBlockState(TARGET).isAir() && h.getBlockState(TARGET.south()).is(Blocks.POWDER_SNOW)
                && h.getBlockState(turn).is(Blocks.POWDER_SNOW), "Opening pulse must melt exactly one thin layer");
        // A turn may arrive while the head animation is still facing the old block.
        p.setYHeadRot(0);
        p.setYRot(-90);
        for (int t = 1; t <= 240; t++) {
            int age = t;
            h.runAfterDelay(age, () -> {
                p.setTicksFrozen(40);
                HeatHandCast.tick(new PlayerTickEvent.Post(p));
                boolean pulse = age < 240 && age % 20 == 0;
                h.assertTrue(h.getBlockState(turn).isAir() == pulse, "Wrong retarget pulse at " + age);
                h.assertTrue(h.getBlockState(TARGET.south()).is(Blocks.POWDER_SNOW), "Kept the original aim");
                h.assertTrue(p.getTicksFrozen() == (age < 240 ? 0 : 40), "Wrong warmth lifetime at " + age);
                if (pulse) h.setBlock(turn, Blocks.POWDER_SNOW);
                if (age == 240) h.succeed();
            });
        }
    }

    @GameTest(template = "gametest_fortress")
    public static void heatHandHonorsProtectionObstructionsAndReach(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(TARGET, Blocks.POWDER_SNOW);
        for (var wall : List.of(Blocks.STONE, Blocks.SNOW_BLOCK, Blocks.ICE, Blocks.PACKED_ICE, Blocks.GLASS)) {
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
        long start = level.getGameTime();
        chant(p, 100);
        h.runAfterDelay(7, () -> {
            h.setBlock(TARGET, Blocks.POWDER_SNOW);
            chant(p, 100);
            HeatHandCast.tracking(new PlayerEvent.StartTracking(viewer, p));
            h.assertTrue(received.size() == 1 && received.getFirst().started() == start + 7
                    && !received.getFirst().stopped() && received.getFirst().melted().isEmpty()
                    && h.getBlockState(TARGET).isAir(), "Late tracking replayed melt or missed new warmth");
        });
        for (int t : List.of(20, 27, 227, 240, 246, 247)) {
            h.runAfterDelay(t, () -> {
                h.setBlock(TARGET, Blocks.POWDER_SNOW);
                p.setTicksFrozen(55);
                HeatHandCast.tick(new PlayerTickEvent.Post(p));
                h.assertTrue(h.getBlockState(TARGET).isAir() == (t < 240), "Wrong independent pulse at " + t);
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
        chant(p, 100);
        h.assertTrue(h.getBlockState(TARGET).is(Blocks.POWDER_SNOW) && h.getBlockState(EYE.west(2)).isAir(),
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
