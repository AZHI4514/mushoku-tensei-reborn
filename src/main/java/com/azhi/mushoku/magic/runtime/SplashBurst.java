package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Short-lived wave. Entity attachments synchronize the longer-lived water film separately. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record SplashBurst(ResourceLocation dimension, long born, BlockPos center) implements CustomPacketPayload {
    private static final Type<SplashBurst> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "splash_burst"));
    private static final StreamCodec<RegistryFriendlyByteBuf, SplashBurst> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, SplashBurst::dimension, ByteBufCodecs.VAR_LONG, SplashBurst::born,
            BlockPos.STREAM_CODEC, SplashBurst::center, SplashBurst::new);

    @Override public Type<SplashBurst> type() { return TYPE; }

    static void send(ServerLevel level, BlockPos center) {
        var packet = new SplashBurst(level.dimension().location(), level.getGameTime(), center);
        PacketDistributor.sendToPlayersNear(level, null, center.getX(), center.getY(), center.getZ(), 64, packet);
    }

    public static final class Received extends Event {
        public final SplashBurst burst;
        private Received(SplashBurst burst) { this.burst = burst; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
