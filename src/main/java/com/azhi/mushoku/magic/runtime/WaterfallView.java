package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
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

/** A short-lived picture of a fixed outlet. Subsequent pictures never restart its clock. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record WaterfallView(ResourceLocation dimension, BlockPos outlet, long start, long sampled) implements CustomPacketPayload {
    public static final Type<WaterfallView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "waterfall_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, WaterfallView> CODEC = StreamCodec.ofMember(
            WaterfallView::write, WaterfallView::read);

    public WaterfallView {
        outlet = outlet.immutable();
    }

    public boolean expired(long now) {
        return now - sampled >= 12;
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(outlet);
        buf.writeLong(start);
        buf.writeLong(sampled);
    }

    private static WaterfallView read(RegistryFriendlyByteBuf buf) {
        return new WaterfallView(buf.readResourceLocation(), buf.readBlockPos(), buf.readLong(),
                buf.readLong());
    }

    @Override public Type<WaterfallView> type() { return TYPE; }

    public static final class Received extends Event {
        public final WaterfallView view;
        Received(WaterfallView view) { this.view = view; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, context) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
