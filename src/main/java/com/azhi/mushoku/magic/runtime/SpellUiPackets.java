package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import java.util.ArrayList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SpellUiPackets {
    private SpellUiPackets() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, name));
    }

    public record View(SpellView data) implements CustomPacketPayload {
        static final Type<View> TYPE = id("spell_view");
        static final StreamCodec<FriendlyByteBuf, View> CODEC = StreamCodec.ofMember(View::write, View::read);
        public Type<View> type() { return TYPE; }

        private void write(FriendlyByteBuf buf) {
            buf.writeCollection(data.entries(), (b, entry) -> {
                b.writeUtf(entry.id());
                b.writeUtf(entry.name());
                b.writeEnum(entry.school());
                b.writeEnum(entry.rank());
                b.writeVarInt(entry.mana());
                b.writeVarInt(entry.chantTicks());
                b.writeVarInt(entry.recoveryTicks());
                b.writeBoolean(entry.learned());
            });
            for (var school : data.schools()) {
                buf.writeVarLong(school.mastery().full());
                buf.writeVarLong(school.mastery().shortened());
                buf.writeVarLong(school.mastery().silent());
                buf.writeOptional(school.title(), FriendlyByteBuf::writeEnum);
            }
            buf.writeOptional(data.selected(), FriendlyByteBuf::writeUtf);
            buf.writeCollection(data.bar(), FriendlyByteBuf::writeUtf);
        }

        private static View read(FriendlyByteBuf buf) {
            var entries = buf.readList(b -> new SpellView.Entry(b.readUtf(), b.readUtf(), b.readEnum(Spell.School.class),
                    b.readEnum(Spell.Rank.class), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean()));
            var schools = new ArrayList<SpellView.Practice>();
            for (var ignored : Spell.School.values()) {
                var mastery = new ChantMastery(buf.readVarLong(), buf.readVarLong(), buf.readVarLong());
                schools.add(new SpellView.Practice(mastery, buf.readOptional(b -> b.readEnum(Spell.Rank.class))));
            }
            return new View(new SpellView(entries, schools, buf.readOptional(FriendlyByteBuf::readUtf),
                    buf.readList(FriendlyByteBuf::readUtf)));
        }
    }

    /** Desired membership, not a toggle. Repeated requests are idempotent. */
    public record EditBar(ResourceLocation spell, boolean add) implements CustomPacketPayload {
        static final Type<EditBar> TYPE = id("edit_spell_bar");
        static final StreamCodec<FriendlyByteBuf, EditBar> CODEC = StreamCodec.of((b, p) -> {
            b.writeResourceLocation(p.spell); b.writeBoolean(p.add);
        }, b -> new EditBar(b.readResourceLocation(), b.readBoolean()));
        public Type<EditBar> type() { return TYPE; }
    }

    /** The actual cast can have a different timing from the next automatic cast. */
    public record Cooldown(ResourceLocation spell, long endTick, int duration) implements CustomPacketPayload {
        static final Type<Cooldown> TYPE = id("spell_cooldown");
        static final StreamCodec<FriendlyByteBuf, Cooldown> CODEC = StreamCodec.of((b, p) -> {
            b.writeResourceLocation(p.spell); b.writeLong(p.endTick); b.writeVarInt(p.duration);
        }, b -> new Cooldown(b.readResourceLocation(), b.readLong(), b.readVarInt()));
        public Type<Cooldown> type() { return TYPE; }

        public float fraction(long now) {
            return duration <= 0 ? 0 : Math.clamp((endTick - now) / (float) duration, 0, 1);
        }
    }

    public record Open(InteractionHand hand, ResourceLocation book) implements CustomPacketPayload {
        static final Type<Open> TYPE = id("open_spell_book");
        static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((b, p) -> {
            b.writeEnum(p.hand); b.writeResourceLocation(p.book);
        }, b -> new Open(b.readEnum(InteractionHand.class), b.readResourceLocation()));
        public Type<Open> type() { return TYPE; }
    }

    public record Learn(InteractionHand hand, ResourceLocation spell, int request) implements CustomPacketPayload {
        static final Type<Learn> TYPE = id("learn_from_book");
        static final StreamCodec<FriendlyByteBuf, Learn> CODEC = StreamCodec.of((b, p) -> {
            b.writeEnum(p.hand); b.writeResourceLocation(p.spell); b.writeVarInt(p.request);
        }, b -> new Learn(b.readEnum(InteractionHand.class), b.readResourceLocation(), b.readVarInt()));
        public Type<Learn> type() { return TYPE; }
    }

    public enum Outcome { LEARNED, ALREADY_KNOWN, WRONG_BOOK, UNAVAILABLE, INSUFFICIENT, CHANTING }

    public record Result(int request, Outcome outcome) implements CustomPacketPayload {
        static final Type<Result> TYPE = id("book_result");
        static final StreamCodec<FriendlyByteBuf, Result> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.request); b.writeEnum(p.outcome);
        }, b -> new Result(b.readVarInt(), b.readEnum(Outcome.class)));
        public Type<Result> type() { return TYPE; }
    }

    public static final class Received extends Event {
        public final CustomPacketPayload payload;
        private Received(CustomPacketPayload payload) { this.payload = payload; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(EditBar.TYPE, EditBar.CODEC,
                (p, ctx) -> PlayerSpells.editBar((ServerPlayer) ctx.player(), p.spell(), p.add()));
        registrar.playToClient(Cooldown.TYPE, Cooldown.CODEC, (p, ctx) -> NeoForge.EVENT_BUS.post(new Received(p)));
        registrar.versioned("4").playToClient(View.TYPE, View.CODEC, (p, ctx) -> NeoForge.EVENT_BUS.post(new Received(p)));
        registrar.versioned("2").playToClient(Open.TYPE, Open.CODEC, (p, ctx) -> NeoForge.EVENT_BUS.post(new Received(p)));
        registrar.playToClient(Result.TYPE, Result.CODEC, (p, ctx) -> NeoForge.EVENT_BUS.post(new Received(p)));
        registrar.playToServer(Learn.TYPE, Learn.CODEC, (p, ctx) -> {
            var player = (ServerPlayer) ctx.player();
            var result = PlayerSpells.learnFromBook(player, p.hand(), p.spell());
            PlayerSpells.sync(player);
            PacketDistributor.sendToPlayer(player, new Result(p.request(), result));
        });
    }
}
