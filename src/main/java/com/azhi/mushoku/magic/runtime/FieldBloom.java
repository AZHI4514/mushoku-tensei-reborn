package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.List;
import net.minecraft.core.BlockPos;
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

/** Short-lived highlights. The ice itself is synchronized by the normal block packets. */
public record FieldBloom(ResourceLocation dimension, long born, BlockPos center, List<BlockPos> tops)
        implements CustomPacketPayload {
    static final int MAX_TOPS = 64;
    private static final Type<FieldBloom> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "field_bloom"));
    private static final StreamCodec<RegistryFriendlyByteBuf, FieldBloom> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, FieldBloom::dimension, ByteBufCodecs.VAR_LONG, FieldBloom::born,
            BlockPos.STREAM_CODEC, FieldBloom::center, BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_TOPS)),
            FieldBloom::tops, FieldBloom::new);

    @Override public Type<FieldBloom> type() { return TYPE; }

    static void send(ServerLevel level, BlockPos center, List<BlockPos> tops) {
        var packet = new FieldBloom(level.dimension().location(), level.getGameTime(), center, List.copyOf(tops));
        PacketDistributor.sendToPlayersNear(level, null, center.getX(), center.getY(), center.getZ(), 64, packet);
    }

    public static final class Received extends Event {
        public final FieldBloom bloom;
        private Received(FieldBloom bloom) { this.bloom = bloom; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
