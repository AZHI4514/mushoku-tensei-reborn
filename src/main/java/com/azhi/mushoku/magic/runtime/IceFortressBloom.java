package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Short-lived crystal growth accents for an already authoritative wall. */
public record IceFortressBloom(ResourceLocation dimension, long born, BlockPos center, Direction side,
                               List<BlockPos> tops) implements CustomPacketPayload {
    private static final Type<IceFortressBloom> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "ice_fortress_bloom"));
    private static final StreamCodec<RegistryFriendlyByteBuf, IceFortressBloom> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, IceFortressBloom::dimension, ByteBufCodecs.VAR_LONG, IceFortressBloom::born,
            BlockPos.STREAM_CODEC, IceFortressBloom::center, Direction.STREAM_CODEC, IceFortressBloom::side,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(16)), IceFortressBloom::tops, IceFortressBloom::new);

    @Override public Type<IceFortressBloom> type() { return TYPE; }

    static void send(ServerLevel level, BlockPos center, Direction side, List<BlockPos> tops) {
        PacketDistributor.sendToPlayersNear(level, null, center.getX(), center.getY(), center.getZ(), 48,
                new IceFortressBloom(level.dimension().location(), level.getGameTime(), center, side, List.copyOf(tops)));
    }

    public static final class Received extends Event {
        public final IceFortressBloom bloom;
        private Received(IceFortressBloom bloom) { this.bloom = bloom; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
