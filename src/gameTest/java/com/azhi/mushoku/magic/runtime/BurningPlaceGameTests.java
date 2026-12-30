package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class BurningPlaceGameTests {
    private static final BlockPos FOOT = new BlockPos(6, 4, 6);

    private static ServerPlayer prepare(GameTestHelper h) {
        var caster = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "FireCaster"));
        SpellTestContent.prepareCaster(caster);
        caster.setPos(Vec3.atBottomCenterOf(h.absolutePos(FOOT)));
        SpellCommands.grant(caster, SpellData.catalog().find(Spell.BURNING_PLACE));
        return caster;
    }

    private static void chant(ServerPlayer caster, int ticks) {
        PlayerChants.start(caster);
        for (int i = 0; i < ticks; ++i) PlayerChants.tick(new PlayerTickEvent.Post(caster));
    }

    @GameTest(template = "gametest_fortress")
    public static void burningPlaceCancelCostAndRecast(GameTestHelper h) {
        var p = prepare(h);
        var entry = SpellView.of(SpellData.catalog(), PlayerSpells.current(p)).find(Spell.BURNING_PLACE).orElseThrow();
        h.assertTrue(entry.school() == Spell.School.FIRE && entry.rank() == Spell.Rank.BEGINNER && entry.learned()
                && entry.mana() == 5 && entry.chantTicks() == 100 && entry.recoveryTicks() == 0, "Wrong panel values");
        var pig = h.spawn(EntityType.PIG, FOOT.south());
        chant(p, 99);
        PlayerChants.interrupt(p);
        h.assertTrue(BurningPlace.current(p).isEmpty() && p.getData(PlayerMana.MANA) == 100 && !pig.isOnFire(),
                "Early release settled");
        chant(p, 99);
        PlayerMana.set(p, 4);
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(BurningPlace.current(p).isEmpty() && p.getData(PlayerMana.MANA) == 4 && !pig.isOnFire(),
                "Lost mana during chant");
        PlayerMana.set(p, 30);
        chant(p, 100);
        var first = BurningPlace.current(p).getFirst();
        h.assertTrue(BurningPlace.current(p).size() == 1 && !PlayerChants.active(p) && p.getData(PlayerMana.MANA) == 25
                && pig.getHealth() == pig.getMaxHealth() - 2 && pig.getRemainingFireTicks() == 60, "First burst");
        for (int i = 0; i < 110; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
        h.assertTrue(p.getData(PlayerMana.MANA) == 25 && PlayerSpells.current(p).practice(Spell.School.FIRE) == 1,
                "Holding repeated cast");
        chant(p, 1);
        h.assertTrue(PlayerChants.active(p), "Unexpected recovery");
        PlayerChants.interrupt(p);
        h.assertTrue(BurningPlace.current(p).equals(List.of(first)), "Interrupt removed paid ring");
        chant(p, 100);
        var rings = BurningPlace.current(p);
        h.assertTrue(rings.size() == 2 && rings.getFirst().equals(first) && !rings.getLast().id().equals(first.id())
                && p.getData(PlayerMana.MANA) == 20
                && PlayerSpells.current(p).practice(Spell.School.FIRE) == 2
                && pig.getHealth() == pig.getMaxHealth() - 2, "Recast replaced a ring, double charged or re-ignited a burning target");
        BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
        pig.discard();
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void burningPlaceChecksWallsRadiusResistanceAndDamageVeto(GameTestHelper h) {
        var p = prepare(h);
        var edge = h.spawn(EntityType.PIG, FOOT.south(3));
        var outside = h.spawn(EntityType.PIG, FOOT.offset(-2, 0, 3));
        var resistant = h.spawn(EntityType.PIG, FOOT.west());
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80));
        var immune = h.spawn(EntityType.BLAZE, FOOT.north());
        var behind = h.spawn(EntityType.PIG, FOOT.east(2));
        var vetoed = h.spawn(EntityType.PIG, FOOT.south());
        h.setBlock(FOOT.east(), Blocks.GLASS);
        Consumer<LivingIncomingDamageEvent> veto = e -> {
            if (e.getEntity() == vetoed) e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try { chant(p, 100); }
        finally { NeoForge.EVENT_BUS.unregister(veto); }
        h.assertTrue(edge.isOnFire() && edge.getHealth() == edge.getMaxHealth() - 2, "Missed 3-block boundary");
        for (var target : List.of(p, outside, resistant, immune, behind, vetoed))
            h.assertTrue(!target.isOnFire() && target.getHealth() == target.getMaxHealth(), "Bad contact: " + target);
        h.assertTrue(h.getBlockState(FOOT.east()).is(Blocks.GLASS) && h.getBlockState(FOOT).isAir(), "Changed terrain");
        BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
        h.succeed();
    }

    @GameTest(template = "gametest_fortress")
    public static void contactBudgetBelongsToEachRingAndTarget(GameTestHelper h) {
        var caster = prepare(h);
        var pig = h.spawn(EntityType.PIG, FOOT.east());
        pig.setNoAi(true);
        pig.setNoGravity(true);
        chant(caster, 100);
        h.assertTrue(pig.getHealth() == 8 && pig.getRemainingFireTicks() == 60, "First contact");
        // Extinguish between samples so vanilla burning and hurt immunity cannot hide a fourth hit.
        for (int step = 1; step <= 5; step++) {
            int n = step;
            h.runAfterDelay(n * 4, () -> {
                pig.clearFire();
                pig.invulnerableTime = 0;
                pig.setPos(caster.position().add(n == 2 ? 5 : 1, 0, 0));
                pig.setDeltaMovement(Vec3.ZERO);
                BurningPlace.tick(new PlayerTickEvent.Post(caster));
                if (n < 4) {
                    h.assertTrue(pig.getHealth() == (n == 3 ? 4 : 6), "Wrong contact after re-entry " + n);
                } else {
                    h.assertTrue(!pig.isOnFire() && pig.getHealth() == 4, "Fourth contact exceeded one ring's limit");
                }
                if (n == 4) {
                    var fresh = h.spawn(EntityType.PIG, FOOT.south());
                    BurningPlace.tick(new PlayerTickEvent.Post(caster));
                    h.assertTrue(fresh.isOnFire() && fresh.getHealth() == 8, "First target exhausted another target");
                    fresh.discard();
                }
                if (n == 5) {
                    chant(caster, 100);
                    h.assertTrue(pig.getHealth() == 2 && pig.isOnFire(), "New ring inherited spent contacts");
                    BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(caster));
                    h.succeed();
                }
            });
        }
    }

    @GameTest(template = "gametest_fortress", timeoutTicks = 230)
    public static void burningPlaceFollowsCasterUntilExpiry(GameTestHelper h) {
        var p = prepare(h);
        var next = h.spawn(EntityType.PIG, FOOT.east(5));
        next.setNoAi(true);
        next.setNoGravity(true);
        chant(p, 100);
        h.assertTrue(!next.isOnFire(), "Outside at start");
        p.setPos(p.position().add(3, 0, 0));
        h.runAfterDelay(4, () -> {
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(next.isOnFire(), "Ring did not follow moving caster");
            next.discard();
        });
        h.runAfterDelay(179, () -> {
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(BurningPlace.current(p).size() == 1, "Ring ended early");
        });
        h.runAfterDelay(180, () -> {
            var late = h.spawn(EntityType.PIG, FOOT.east(4));
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(!late.isOnFire() && BurningPlace.current(p).isEmpty(), "Ring survived expiry");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress", timeoutTicks = 330)
    public static void overlappingRingsKeepTheirContactClocksAndExpireIndividually(GameTestHelper h) {
        var p = prepare(h);
        var received = new ArrayList<BurningPlaceView>();
        var level = h.getLevel();
        var viewer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FireObserver"));
        viewer.connection = new ServerGamePacketListenerImpl(level.getServer(), viewer.connection.getConnection(), viewer,
                CommonListenerCookie.createInitial(viewer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom
                        && custom.payload() instanceof BurningPlaceView view && view.caster().equals(p.getUUID()))
                    received.add(view);
            }
        };
        chant(p, 100);
        var first = BurningPlace.current(p).getFirst();
        h.runAfterDelay(101, () -> {
            chant(p, 100);
            BurningPlace.tracking(new PlayerEvent.StartTracking(viewer, p));
            h.assertTrue(received.size() == 2 && received.equals(BurningPlace.current(p))
                    && received.getFirst().equals(first) && received.getLast().started() == first.started() + 101
                    && !received.getLast().id().equals(first.id()), "Late observer missed an overlapping ring");
        });
        // Pulses are four ticks apart. Tick 104 belongs only to the first ring, 105 only to the second.
        for (int delay : List.of(104, 105, 201)) {
            h.runAfterDelay(delay, () -> {
                var pig = h.spawn(EntityType.PIG, FOOT.south());
                BurningPlace.tick(new PlayerTickEvent.Post(p));
                h.assertTrue(pig.isOnFire() && pig.getHealth() == pig.getMaxHealth() - 2,
                        "Lost or doubled contact at tick " + delay);
                pig.discard();
            });
        }
        h.runAfterDelay(180, () -> {
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(BurningPlace.current(p).equals(List.of(received.getLast())), "Wrong ring removed");
            received.clear();
            BurningPlace.tracking(new PlayerEvent.StartTracking(viewer, p));
            h.assertTrue(received.size() == 1 && received.equals(BurningPlace.current(p)), "Expired ring replayed");
        });
        h.runAfterDelay(281, () -> {
            BurningPlace.tick(new PlayerTickEvent.Post(p));
            h.assertTrue(BurningPlace.current(p).isEmpty(), "Last ring persisted");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_fortress")
    public static void burningPlaceSnapshotAndCleanup(GameTestHelper h) {
        var p = prepare(h);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            for (boolean ended : List.of(false, true)) {
                var view = new BurningPlaceView(p.level().dimension().location(), UUID.randomUUID(), p.getUUID(),
                        123456789L, ended);
                BurningPlaceView.CODEC.encode(buf, view);
                h.assertTrue(view.equals(BurningPlaceView.CODEC.decode(buf)) && !buf.isReadable(), "Bad ring payload");
            }
        } finally { buf.release(); }
        List<Runnable> endings = List.of(
                () -> BurningPlace.death(new LivingDeathEvent(p, p.damageSources().generic())),
                () -> BurningPlace.travel(new PlayerEvent.PlayerChangedDimensionEvent(p, p.level().dimension(), Level.NETHER)),
                () -> BurningPlace.logout(new PlayerEvent.PlayerLoggedOutEvent(p)));
        for (var finish : endings) {
            chant(p, 100);
            chant(p, 100);
            h.assertTrue(BurningPlace.current(p).size() == 2, "Missing rings");
            finish.run();
            h.assertTrue(BurningPlace.current(p).isEmpty(), "Leaked ring");
        }
        h.succeed();
    }
}
