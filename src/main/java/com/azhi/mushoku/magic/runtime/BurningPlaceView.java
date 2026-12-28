package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Anchor by UUID so the client interpolates the ring with the same body it draws. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record BurningPlaceView(ResourceLocation dimension, UUID id, UUID caster, long started, boolean stopped)
        implements CustomPacketPayload {
    public static final Type<BurningPlaceView> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "burning_place_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, BurningPlaceView> CODEC = StreamCodec.ofMember(
            BurningPlaceView::write, buf -> new BurningPlaceView(buf.readResourceLocation(), buf.readUUID(),
                    buf.readUUID(), buf.readLong(), buf.readBoolean()));

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeUUID(caster);
        buf.writeLong(started);
        buf.writeBoolean(stopped);
    }

    @Override public Type<BurningPlaceView> type() { return TYPE; }

    public static final class Received extends Event {
        public final BurningPlaceView view;
        Received(BurningPlaceView view) { this.view = view; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
