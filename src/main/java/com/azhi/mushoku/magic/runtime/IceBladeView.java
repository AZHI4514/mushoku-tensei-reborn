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

/** Replicates the virtual blade lifetime without ever serializing an inventory item. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record IceBladeView(ResourceLocation dimension, UUID caster, long started, long stopped, int slot)
        implements CustomPacketPayload {
    public static final Type<IceBladeView> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "ice_blade_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, IceBladeView> CODEC = StreamCodec.ofMember(
            IceBladeView::write, buf -> new IceBladeView(buf.readResourceLocation(), buf.readUUID(), buf.readLong(),
                    buf.readLong(), buf.readVarInt()));

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(caster);
        buf.writeLong(started);
        buf.writeLong(stopped);
        buf.writeVarInt(slot);
    }

    @Override public Type<IceBladeView> type() { return TYPE; }

    public static final class Received extends Event {
        public final IceBladeView view;
        private Received(IceBladeView view) { this.view = view; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
