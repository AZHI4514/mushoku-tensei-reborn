package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.ChantPlan;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellMode;
import java.util.Optional;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ChantPackets {
    private ChantPackets() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, path));
    }

    public record Start(SpellMode mode) implements CustomPacketPayload {
        public Start() { this(SpellMode.DEFAULT); }
        static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.of(
                (buf, start) -> buf.writeEnum(start.mode), buf -> new Start(buf.readEnum(SpellMode.class)));
        public static final Type<Start> TYPE = id("start_chant");
        public Type<Start> type() { return TYPE; }
    }

    /** The client reports only whether the key was released. The server times the release. */
    public record Interrupt(boolean released) implements CustomPacketPayload {
        public Interrupt() { this(true); }
        static final StreamCodec<RegistryFriendlyByteBuf, Interrupt> CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, Interrupt::released, Interrupt::new);
        public static final Type<Interrupt> TYPE = id("interrupt_chant");
        public Type<Interrupt> type() { return TYPE; }
    }

    public record Select(Optional<ResourceLocation> requested) implements CustomPacketPayload {
        public static final Type<Select> TYPE = id("select_spell");
        private static final StreamCodec<RegistryFriendlyByteBuf, Select> CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Select::requested, Select::new);
        public Type<Select> type() { return TYPE; }
    }

    public enum Phase { CHANTING, COMPLETED, INTERRUPTED }

    public record State(int casterId, Phase phase, ResourceLocation spell, ResourceLocation effect,
                        int totalTicks, int remainingTicks, ChantPlan plan) implements CustomPacketPayload {
        public static final Type<State> TYPE = id("chant_state");
        static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.ofMember(State::write, State::read);

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(casterId);
            buf.writeEnum(phase);
            buf.writeResourceLocation(spell);
            buf.writeResourceLocation(effect);
            buf.writeVarInt(totalTicks);
            buf.writeVarInt(remainingTicks);
            buf.writeEnum(plan.rank());
            buf.writeEnum(plan.automatic());
            buf.writeBoolean(plan.canShorten());
            buf.writeBoolean(plan.canSilence());
        }

        private static State read(RegistryFriendlyByteBuf buf) {
            return new State(buf.readVarInt(), buf.readEnum(Phase.class), buf.readResourceLocation(),
                    buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt(),
                    new ChantPlan(buf.readEnum(Spell.Rank.class), buf.readEnum(ChantMode.class),
                            buf.readBoolean(), buf.readBoolean()));
        }

        public Type<State> type() { return TYPE; }
    }

    public static final class StateReceived extends Event {
        public final State state;

        private StateReceived(State state) {
            this.state = state;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(Select.TYPE, Select.CODEC,
                (packet, ctx) -> PlayerSpells.select((ServerPlayer) ctx.player(), packet.requested()));
        registrar.versioned("4").playToServer(Start.TYPE, Start.CODEC,
                (packet, ctx) -> PlayerChants.start((ServerPlayer) ctx.player(), packet.mode()));
        registrar.versioned("3").playToServer(Interrupt.TYPE, Interrupt.CODEC,
                (packet, ctx) -> PlayerChants.interrupt((ServerPlayer) ctx.player(), packet.released()));
        registrar.versioned("3").playToClient(State.TYPE, State.CODEC,
                (packet, ctx) -> NeoForge.EVENT_BUS.post(new StateReceived(packet)));
    }
}
