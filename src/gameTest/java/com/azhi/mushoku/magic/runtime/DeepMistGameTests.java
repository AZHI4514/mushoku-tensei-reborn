package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

@GameTestHolder("mushoku_tensei_reborn")
@PrefixGameTestTemplate(false)
public class DeepMistGameTests {
    private static ServerPlayer caster(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "MistCaster"));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 3, 2))));
        player.setData(PlayerSpells.KNOWN, SpellProgress.EMPTY.grant(SpellData.catalog().find(Spell.DEEP_MIST),
                SpellData.catalog()));
        PlayerMana.set(player, 100);
        return player;
    }

    private static void advance(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) PlayerChants.tick(new PlayerTickEvent.Post(player));
    }

    @GameTest(template = "gametest_empty")
    public static void waterBookUnlocksMistAfterTwentySuccessfulCasts(GameTestHelper h) {
        var p = caster(h);
        var hand = InteractionHand.OFF_HAND;
        var id = ResourceLocation.parse(Spell.DEEP_MIST);
        var spell = SpellData.catalog().find(Spell.DEEP_MIST);
        h.assertTrue(spell.school() == Spell.School.WATER && spell.rank() == Spell.Rank.INTERMEDIATE
                && spell.mana() == 20 && spell.chantTicks() == 160 && spell.recoveryTicks() == 10,
                "Unexpected Deep Mist definition");
        p.setItemInHand(hand, ModItems.WATER_BOOK.toStack());
        p.setData(PlayerSpells.KNOWN, new SpellProgress(Map.of(Spell.WATER,
                new SpellProgress.Practice(Spell.School.WATER, 19)), Spell.WATER));
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, id) == SpellUiPackets.Outcome.INSUFFICIENT,
                "Mist available at 19 casts");
        p.setData(PlayerSpells.KNOWN, PlayerSpells.current(p).recordCast(SpellData.catalog().find(Spell.WATER)));
        p.setItemInHand(hand, ModItems.FIRE_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, id) == SpellUiPackets.Outcome.WRONG_BOOK,
                "Mist learned from the wrong book");
        p.setItemInHand(hand, ModItems.WATER_BOOK.toStack());
        h.assertTrue(PlayerSpells.learnFromBook(p, hand, id) == SpellUiPackets.Outcome.LEARNED
                && PlayerSpells.current(p).selected().equals(Spell.WATER), "Mist did not unlock at 20 casts");
        h.succeed();
    }

    @GameTest(template = "gametest_empty")
    public static void eachCompletedChantLeavesItsOwnStationaryBank(GameTestHelper h) {
        var p = caster(h);
        PlayerChants.start(p);
        advance(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(DeepMistField.current(p).isEmpty() && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Interrupted mist took effect");
        PlayerChants.start(p);
        advance(p, 159);
        PlayerMana.set(p, 19);
        advance(p, 1);
        h.assertTrue(DeepMistField.current(p).isEmpty() && !PlayerChants.active(p), "Mist activated without mana");
        PlayerMana.set(p, 100);
        PlayerChants.start(p);
        advance(p, 159);
        h.assertTrue(DeepMistField.current(p).isEmpty() && PlayerChants.active(p), "Mist committed early");
        var origin = p.position().add(1.25, 0, .5);
        p.setPos(origin);
        advance(p, 1);
        var bank = DeepMistField.current(p).getFirst();
        p.setPos(origin.add(6, 0, 3));
        advance(p, 200);
        h.assertTrue(bank.origin().equals(origin) && DeepMistField.current(p).equals(List.of(bank))
                && p.getData(PlayerMana.MANA) == 80 && PlayerSpells.current(p).practice(Spell.School.WATER) == 1,
                "Bank moved or charged twice");
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Missing recovery");
        h.runAfterDelay(10, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Recovery did not end");
            advance(p, 140);
            PlayerChants.interrupt(p);
            h.assertTrue(DeepMistField.current(p).equals(List.of(bank)), "Cancelled recast erased old mist");
            PlayerChants.start(p);
            advance(p, 160);
            var banks = DeepMistField.current(p);
            h.assertTrue(banks.size() == 2 && banks.getFirst().equals(bank) && banks.getLast().origin().equals(p.position())
                    && banks.getLast().born() > bank.born() && !banks.getLast().id().equals(bank.id())
                    && p.getData(PlayerMana.MANA) == 60 && PlayerSpells.current(p).practice(Spell.School.WATER) == 2,
                    "Second mist moved, removed or refreshed the first bank");
        });
        // Spend the rest at the same position, waiting out each recovery. A sixth cast cannot be paid for.
        for (int n = 3; n <= 5; n++) {
            int count = n;
            h.runAfterDelay((n - 1) * 10, () -> {
                PlayerChants.start(p);
                advance(p, 160);
                var banks = DeepMistField.current(p);
                h.assertTrue(banks.size() == count && banks.getFirst().equals(bank)
                        && banks.stream().map(DeepMistView::id).distinct().count() == count
                        && banks.stream().skip(1).allMatch(view -> view.origin().equals(p.position()))
                        && p.getData(PlayerMana.MANA) == 100 - 20 * count
                        && PlayerSpells.current(p).practice(Spell.School.WATER) == count, "Lost stacked mist " + count);
            });
        }
        h.runAfterDelay(50, () -> {
            var paid = DeepMistField.current(p);
            PlayerChants.start(p);
            h.assertTrue(!PlayerChants.active(p) && paid.size() == 5 && paid.equals(DeepMistField.current(p)),
                    "Running out of mana changed active mists");
            PlayerChants.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty")
    public static void hostileMobInMistOnlyDetectsPlayersWithinOneBlock(GameTestHelper h) {
        var level = h.getLevel();
        var caster = caster(h);
        DeepMistField.activate(caster);
        var zombie = EntityType.ZOMBIE.create(level);
        h.assertTrue(zombie != null, "Could not create hostile test mob");
        zombie.setNoAi(true);
        zombie.setPos(caster.position().add(0, 0, 0.5));
        level.addFreshEntity(zombie);

        caster.setPos(zombie.position().add(0, 0, 2));
        zombie.setTarget(caster);
        h.assertTrue(zombie.getTarget() == null, "Distant player was detected inside Deep Mist");
        var farVisibility = new net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent(
                caster, zombie, 1);
        DeepMistField.visibility(farVisibility);
        h.assertTrue(farVisibility.getVisibilityModifier() == 0, "Deep Mist did not hide a distant player");

        caster.setPos(zombie.position().add(0, 0, .75));
        zombie.setTarget(caster);
        h.assertTrue(zombie.getTarget() == caster, "Player within one block was hidden by Deep Mist");
        var nearVisibility = new net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent(
                caster, zombie, 1);
        DeepMistField.visibility(nearVisibility);
        h.assertTrue(nearVisibility.getVisibilityModifier() == 1, "Close player visibility was reduced");
        h.succeed();
    }

    @GameTest(template = "gametest_empty", timeoutTicks = 640)
    public static void lateObserverSharesOriginalClockAndExpiry(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h);
        DeepMistField.activate(p);
        var original = DeepMistField.current(p).getFirst();
        var other = caster(h);
        DeepMistField.activate(other);
        var adjacent = DeepMistField.current(other).getFirst();
        h.runAfterDelay(20, () -> DeepMistField.activate(p));
        var received = new ArrayList<DeepMistView>();
        var viewer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MistObserver"));
        viewer.connection = new ServerGamePacketListenerImpl(level.getServer(), viewer.connection.getConnection(), viewer,
                CommonListenerCookie.createInitial(viewer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom
                        && custom.payload() instanceof DeepMistView view
                        && (view.owner().equals(p.getUUID()) || view.owner().equals(other.getUUID()))) {
                    received.add(view);
                }
            }
        };
        h.runAfterDelay(120, () -> {
            DeepMistField.login(new PlayerEvent.PlayerLoggedInEvent(viewer));
            var banks = DeepMistField.current(p);
            h.assertTrue(banks.size() == 2 && received.size() == 3 && received.containsAll(banks)
                    && received.contains(adjacent) && received.stream().map(DeepMistView::id).distinct().count() == 3
                    && banks.getFirst().equals(original) && banks.getLast().born() == original.born() + 20,
                    "Late join dropped or restarted an overlapping bank");
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                DeepMistView.CODEC.encode(buf, received.stream().filter(original::equals).findFirst().orElseThrow());
                var remote = DeepMistView.CODEC.decode(buf);
                h.assertTrue(original.equals(remote) && !buf.isReadable() && remote.dimension().equals(level.dimension().location())
                        && !remote.expired(remote.born() + 599) && remote.expired(remote.born() + 600),
                        "Invalid Deep Mist wire format or lifetime");
            } finally {
                buf.release();
            }
        });
        h.runAfterDelay(602, () -> {
            received.clear();
            DeepMistField.login(new PlayerEvent.PlayerLoggedInEvent(viewer));
            h.assertTrue(DeepMistField.current(other).isEmpty() && received.size() == 1
                    && received.equals(DeepMistField.current(p)) && received.getFirst().born() == original.born() + 20,
                    "First expiry removed a newer mist or kept a stale one");
        });
        h.runAfterDelay(622, () -> {
            received.clear();
            DeepMistField.login(new PlayerEvent.PlayerLoggedInEvent(viewer));
            h.assertTrue(DeepMistField.current(p).isEmpty() && received.isEmpty(), "Expired mist persisted on server");
            h.succeed();
        });
    }
}
