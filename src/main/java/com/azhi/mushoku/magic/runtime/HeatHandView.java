package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One burst of steam on a successful melt. Keep the v1 wire layout for existing clients.
 * Warmth is server-only and no longer sends tracking or expiration updates. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record HeatHandView(ResourceLocation dimension, UUID caster, long started, boolean stopped,
                           Optional<BlockPos> melted) implements CustomPacketPayload {
    public static final Type<HeatHandView> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "heat_hand_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, HeatHandView> CODEC = StreamCodec.ofMember(
            HeatHandView::write, buf -> new HeatHandView(buf.readResourceLocation(), buf.readUUID(),
                    buf.readLong(), buf.readBoolean(), buf.readOptional(b -> b.readBlockPos())));

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(caster);
        buf.writeLong(started);
        buf.writeBoolean(stopped);
        buf.writeOptional(melted, (b, pos) -> b.writeBlockPos(pos));
    }

    @Override public Type<HeatHandView> type() { return TYPE; }

    public static final class Received extends Event {
        public final HeatHandView view;
        Received(HeatHandView view) { this.view = view; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
