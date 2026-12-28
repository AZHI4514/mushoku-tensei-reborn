package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellProgress;
import com.azhi.mushoku.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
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
    public static void completedChantsLeaveIndependentStationaryBanks(GameTestHelper h) {
        var p = caster(h);
        PlayerChants.start(p);
        advance(p, 159);
        PlayerChants.interrupt(p);
        h.assertTrue(DeepMistField.current(p) == null && p.getData(PlayerMana.MANA) == 100
                && PlayerSpells.current(p).practice(Spell.School.WATER) == 0, "Interrupted mist took effect");
        PlayerChants.start(p);
        advance(p, 159);
        PlayerMana.set(p, 19);
        advance(p, 1);
        h.assertTrue(DeepMistField.current(p) == null && !PlayerChants.active(p), "Mist activated without mana");
        PlayerMana.set(p, 100);
        PlayerChants.start(p);
        advance(p, 159);
        h.assertTrue(DeepMistField.current(p) == null && PlayerChants.active(p), "Mist committed early");
        var origin = p.position().add(1.25, 0, .5);
        p.setPos(origin);
        advance(p, 1);
        var bank = DeepMistField.current(p);
        p.setPos(origin.add(6, 0, 3));
        advance(p, 50);
        h.assertTrue(bank != null && bank.origin().equals(origin) && bank.equals(DeepMistField.current(p))
                && p.getData(PlayerMana.MANA) == 80 && PlayerSpells.current(p).practice(Spell.School.WATER) == 1,
                "Bank moved or charged twice");
        PlayerChants.start(p);
        h.assertTrue(!PlayerChants.active(p), "Missing recovery");
        h.runAfterDelay(10, () -> {
            PlayerChants.start(p);
            h.assertTrue(PlayerChants.active(p), "Recovery did not end");
            advance(p, 140);
            PlayerChants.interrupt(p);
            h.assertTrue(bank.equals(DeepMistField.current(p)), "Cancelled replacement erased old mist");
            PlayerChants.start(p);
            advance(p, 160);
            var next = DeepMistField.current(p);
            h.assertTrue(next != null && next.origin().equals(p.position()) && next.born() > bank.born()
                    && p.getData(PlayerMana.MANA) == 60 && PlayerSpells.current(p).practice(Spell.School.WATER) == 2,
                    "Successful recast did not create a second bank");
            h.assertTrue(DeepMistField.active(p).size() == 2 && !DeepMistField.active(p).get(0).id().equals(next.id()),
                    "Successful recast replaced the previous bank");
            PlayerChants.logout(new PlayerEvent.PlayerLoggedOutEvent(p));
            h.succeed();
        });
    }

    @GameTest(template = "gametest_empty", timeoutTicks = 850)
    public static void multipleBanksExpireIndependently(GameTestHelper h) {
        var p = caster(h);
        h.assertTrue(DeepMistField.activate(p), "First mist did not activate");
        PlayerMana.set(p, 80);
        h.runAfterDelay(200, () -> {
            h.assertTrue(DeepMistField.activate(p), "Second mist did not activate");
            PlayerMana.set(p, 60);
            var banks = DeepMistField.active(p);
            h.assertTrue(banks.size() == 2 && p.getData(PlayerMana.MANA) == 60,
                    "Second mist replaced the first or mana changed unexpectedly");
            h.runAfterDelay(201, () -> {
                h.assertTrue(DeepMistField.active(p).size() == 1,
                        "First mist did not expire independently");
                h.runAfterDelay(200, () -> {
                    h.assertTrue(DeepMistField.active(p).isEmpty(), "Second mist did not expire independently");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "gametest_empty", timeoutTicks = 440)
    public static void lateObserverSharesOriginalClockAndExpiry(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h);
        DeepMistField.activate(p);
        var original = DeepMistField.current(p);
        var received = new ArrayList<DeepMistView>();
        var viewer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MistObserver"));
        viewer.connection = new ServerGamePacketListenerImpl(level.getServer(), viewer.connection.getConnection(), viewer,
                CommonListenerCookie.createInitial(viewer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom
                        && custom.payload() instanceof DeepMistView view && view.owner().equals(p.getUUID())) {
                    received.add(view);
                }
            }
        };
        h.runAfterDelay(120, () -> {
            DeepMistField.login(new PlayerEvent.PlayerLoggedInEvent(viewer));
            h.assertTrue(received.size() == 1 && original.equals(received.getFirst()), "Late join restarted the mist");
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                DeepMistView.CODEC.encode(buf, received.getFirst());
                var remote = DeepMistView.CODEC.decode(buf);
                h.assertTrue(original.equals(remote) && !buf.isReadable() && remote.dimension().equals(level.dimension().location())
                        && !remote.expired(remote.born() + 399) && remote.expired(remote.born() + 400),
                        "Invalid Deep Mist wire format or lifetime");
            } finally {
                buf.release();
            }
        });
        h.runAfterDelay(402, () -> {
            received.clear();
            DeepMistField.login(new PlayerEvent.PlayerLoggedInEvent(viewer));
            h.assertTrue(DeepMistField.current(p) == null && received.isEmpty(), "Expired mist persisted on server");
            h.succeed();
        });
    }
}
