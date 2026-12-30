package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.earth.Sandstorm;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import static com.azhi.mushoku.magic.core.ChantMastery.THRESHOLD;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class SandstormGameTests {
    private static final BlockPos CENTER = new BlockPos(8, 59, 5);

    private static ServerPlayer caster(GameTestHelper h, BlockPos center) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "SandCaster"));
        SpellTestContent.prepareCaster(p);
        SpellCommands.grant(p, SpellData.catalog().find(Spell.SANDSTORM));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(center)).add(0, 3, 0));
        h.setBlock(center.below(), Blocks.SANDSTONE);
        p.setXRot(90);
        return p;
    }

    private static Mob subject(GameTestHelper h, BlockPos pos) {
        var mob = h.spawn(EntityType.PIG, pos);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        return mob;
    }

    private static void chant(ServerPlayer p, int ticks) {
        PlayerChants.start(p);
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(p));
    }

    private static boolean unpaid(ServerPlayer p) {
        return p.getData(PlayerMana.MANA) == 100 && SandstormField.current(p).isEmpty()
                && PlayerSpells.current(p).practice(Spell.School.EARTH) == 0;
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "sandstorm")
    public static void cancelMissAndLockAtRelease(GameTestHelper h) {
        var p = caster(h, CENTER.below(35));
        PlayerMana.set(p, 62);
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Sandstorm started with insufficient mana");
        PlayerMana.fill(p);
        chant(p, 399);
        PlayerChants.interrupt(p);
        h.assertTrue(unpaid(p), "Premature release spent mana or left a field");
        p.setXRot(-90);
        chant(p, 400);
        h.assertTrue(unpaid(p), "Miss spent mana or trained earth magic");
        chant(p, 399);
        h.assertTrue(PlayerChants.active(p), "Miss started a cooldown");
        var near = subject(h, CENTER.below(34));
        p.setXRot(90);
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        var storm = SandstormField.current(p).getFirst();
        h.assertTrue(storm.origin().equals(near.position()) && p.getData(PlayerMana.MANA) == 37
                && PlayerSpells.current(p).mastery(Spell.School.EARTH).full() == 1, "Did not lock and pay once at completion");
        near.setPos(near.position().add(2, 0, 0));
        p.setPos(p.position().add(2, 0, 0));
        PlayerMana.fill(p);
        h.runAfterDelay(59, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Full cooldown ended early");
        });
        h.runAfterDelay(60, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p) && SandstormField.current(p).equals(List.of(storm)),
                    "Full cooldown or stationary field changed");
            PlayerChants.interrupt(p);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "sandstorm")
    public static void firstContactAtFortyEightAndWallBeforeBody(GameTestHelper h) {
        var p = caster(h, CENTER.below(50));
        var target = subject(h, CENTER);
        p.setXRot(-90);
        Vec3 start = target.position().subtract(0, 48.0 + p.getEyeHeight(), 0);
        p.setPos(start.subtract(0, .001, 0));
        h.assertTrue(!SandstormField.activate(p), "Acquired a body 48.001 blocks away");
        p.setPos(start);
        h.assertTrue(target.getY() - p.getEyeY() == 48 && SandstormField.activate(p)
                && SandstormField.current(p).getFirst().origin().equals(target.position()), "Lost exact 48 block contact");
        h.setBlock(CENTER.below(3), Blocks.GLASS);
        h.assertTrue(SandstormField.activate(p) && SandstormField.current(p).getLast().origin().y == target.getY() - 3,
                "Glass failed to occlude a more distant body");
        h.succeed();
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "sandstorm", timeoutTicks = 170)
    public static void shorterFormsAndOverlappingCasts(GameTestHelper h) {
        var p = caster(h, CENTER.below(34));
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).withMastery(Spell.School.EARTH,
                new ChantMastery(THRESHOLD, THRESHOLD, 0)));
        chant(p, 159);
        h.assertTrue(SandstormField.current(p).isEmpty(), "Short cast fired early");
        PlayerChants.tick(new PlayerTickEvent.Post(p));
        var first = SandstormField.current(p).getFirst();
        h.assertTrue(p.getData(PlayerMana.MANA) == 37 && PlayerSpells.current(p).mastery(Spell.School.EARTH)
                .shortened() == THRESHOLD + 1, "Short cast did not settle");
        PlayerMana.fill(p);
        h.runAfterDelay(39, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Short cooldown ended early");
        });
        h.runAfterDelay(40, () -> {
            chant(p, 10);
            PlayerChants.interrupt(p);
            var views = SandstormField.current(p);
            h.assertTrue(views.size() == 2 && views.getFirst().equals(first) && !views.getLast().id().equals(first.id())
                    && views.getLast().born() - first.born() == 40 && p.getData(PlayerMana.MANA) == 37
                    && PlayerSpells.current(p).mastery(Spell.School.EARTH).silent() == 1,
                    "Silent window replaced an older cast or spent twice");
            PlayerMana.fill(p);
        });
        h.runAfterDelay(139, () -> {
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p), "Silent cooldown ended early");
        });
        h.runAfterDelay(140, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Silent cooldown exceeded 100 ticks");
            PlayerChants.interrupt(p);
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "sandstorm", timeoutTicks = 1000)
    public static void roofAndCanopyBreakExposureButOpenAirHurts(GameTestHelper h) {
        var p = caster(h, CENTER);
        h.assertTrue(SandstormField.activate(p), "No paid cloud");
        var open = subject(h, CENTER);
        var roof = subject(h, CENTER.east(2));
        var leaf = subject(h, CENTER.west(2));
        var high = subject(h, CENTER.above(12));
        var leaving = subject(h, CENTER.north(2));
        h.setBlock(CENTER.east(2).above(3), Blocks.GLASS);
        h.setBlock(CENTER.west(2).above(3), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        var outside = high.position();
        var home = leaving.position();
        h.runAfterDelay(55, () -> {
            h.assertTrue(open.getHealth() == 100, "Damage before three seconds");
            leaving.setPos(outside.add(2, 0, 0));
        });
        h.runAfterDelay(75, () -> {
            h.assertTrue(leaf.getHealth() == 100, "Sandstorm penetrated the leaf canopy");
            h.assertTrue(roof.getHealth() == 100 && high.getHealth() == 100, "Glass roof or height limit ignored");
            h.assertTrue(open.getHealth() == 98 && leaving.getHealth() == 100, "Bad first breath or damage after leaving");
            leaving.setPos(home);
            h.setBlock(CENTER.west(2).above(3), Blocks.AIR);
        });
        h.runAfterDelay(131, () -> {
            h.assertTrue(leaf.getHealth() == 100 && leaving.getHealth() == 100,
                    "Exposure did not reset when leaving or sheltered");
            h.assertTrue(open.getHealth() == 96, "Expected second 2-point hit by tick 131");
        });
        h.runAfterDelay(141, () -> {
            h.assertTrue(leaf.getHealth() == 98 && leaving.getHealth() == 98, "No damage after renewed exposure");
            h.setBlock(CENTER.west(2).above(3), Blocks.STONE);
        });
        h.runAfterDelay(965, () -> {
            h.assertTrue(open.getHealth() == 54 && roof.getHealth() == 100 && high.getHealth() == 100
                    && leaf.getHealth() == 98 && SandstormField.current(p).isEmpty(),
                    "Unexpected lifetime damage, roof leakage or stale storm: " + open.getHealth());
            h.assertTrue(h.getBlockState(CENTER.below()).is(Blocks.SANDSTONE)
                    && h.getBlockState(CENTER.east(2).above(3)).is(Blocks.GLASS), "Sandstorm modified terrain");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "sandstorm")
    public static void dustHidesDistantPlayersEvenUnderCover(GameTestHelper h) {
        var origin = CENTER.below(35);
        var p = caster(h, origin);
        h.assertTrue(SandstormField.activate(p), "No cloud");
        var zombie = h.spawn(EntityType.HUSK, origin.east(3));
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        h.setBlock(origin.east(3).above(3), Blocks.STONE);
        p.setPos(zombie.position().add(0, 0, 3.01));
        zombie.setTarget(p);
        h.assertTrue(zombie.getTarget() == p, "Expansion hid a target prematurely");
        h.runAfterDelay(40, () -> {
            h.assertTrue(zombie.getTarget() == null, "Did not clear an existing distant target");
            zombie.setTarget(p);
            var far = new LivingVisibilityEvent(p, zombie, 1);
            SandstormField.visibility(far);
            h.assertTrue(zombie.getTarget() == null && far.getVisibilityModifier() == 0, "Distant player reacquired");
            p.setPos(zombie.position().add(0, 0, 3));
            zombie.setTarget(p);
            var near = new LivingVisibilityEvent(p, zombie, 1);
            SandstormField.visibility(near);
            h.assertTrue(zombie.getTarget() == p && near.getVisibilityModifier() == 1, "Hidden at exactly 3 blocks");
            h.succeed();
        });
    }

    @GameTest(template = "gametest_exodus_sky", skyAccess = true, batch = "sandstorm")
    public static void lateViewerGetsOriginalIdentityAndClock(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, CENTER.below(10));
        h.assertTrue(SandstormField.activate(p), "No cloud");
        var original = SandstormField.current(p).getFirst();
        var received = new ArrayList<SandstormView>();
        var viewer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SandObserver"));
        viewer.connection = new ServerGamePacketListenerImpl(level.getServer(), viewer.connection.getConnection(), viewer,
                CommonListenerCookie.createInitial(viewer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof SandstormView v
                        && v.owner().equals(p.getUUID())) received.add(v);
            }
        };
        h.runAfterDelay(75, () -> {
            SandstormField.login(new PlayerEvent.PlayerLoggedInEvent(viewer));
            SandstormField.changed(new PlayerEvent.PlayerChangedDimensionEvent(viewer,
                    net.minecraft.world.level.Level.NETHER, level.dimension()));
            h.assertTrue(received.equals(List.of(original, original)), "Relog or dimension change restarted a storm");
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                SandstormView.CODEC.encode(buf, received.getFirst());
                var view = SandstormView.CODEC.decode(buf);
                h.assertTrue(original.equals(view) && !buf.isReadable() && !view.expired(view.born() + 959)
                        && view.expired(view.born() + Sandstorm.LIFETIME), "Snapshot lost its clock or geometry");
            } finally {
                buf.release();
            }
            h.succeed();
        });
    }
}
