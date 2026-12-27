package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Mode;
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

    public record Start(Mode mode) implements CustomPacketPayload {
        public Start() { this(Mode.WALL); }
        static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.of(
                (buf, start) -> buf.writeEnum(start.mode), buf -> new Start(buf.readEnum(Mode.class)));
        public static final Type<Start> TYPE = id("start_chant");
        public Type<Start> type() { return TYPE; }
    }

    public record Interrupt() implements CustomPacketPayload {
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
                        int totalTicks, int remainingTicks) implements CustomPacketPayload {
        public static final Type<State> TYPE = id("chant_state");
        private static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, State::casterId,
                StreamCodec.of((buf, phase) -> buf.writeEnum(phase), buf -> buf.readEnum(Phase.class)), State::phase,
                ResourceLocation.STREAM_CODEC, State::spell, ResourceLocation.STREAM_CODEC, State::effect,
                ByteBufCodecs.VAR_INT, State::totalTicks,
                ByteBufCodecs.VAR_INT, State::remainingTicks, State::new);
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
        registrar.versioned("3").playToServer(Start.TYPE, Start.CODEC,
                (packet, ctx) -> PlayerChants.start((ServerPlayer) ctx.player(), packet.mode()));
        registrar.playToServer(Interrupt.TYPE, StreamCodec.unit(new Interrupt()),
                (packet, ctx) -> PlayerChants.interrupt((ServerPlayer) ctx.player()));
        registrar.playToClient(State.TYPE, State.CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new StateReceived(packet)));
    }
}
