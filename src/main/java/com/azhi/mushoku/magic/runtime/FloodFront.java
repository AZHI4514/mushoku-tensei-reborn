package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The actual water surface of one server-approved row, also usable by late observers. */
public record FloodFront(ResourceLocation dimension, long born, float yaw, List<BlockPos> tops)
        implements CustomPacketPayload {
    public static final Type<FloodFront> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "flood_front"));
    static final StreamCodec<RegistryFriendlyByteBuf, FloodFront> CODEC = StreamCodec.ofMember(FloodFront::write, FloodFront::read);

    public FloodFront {
        tops = List.copyOf(tops);
        if (tops.isEmpty() || tops.size() > 32 || !Float.isFinite(yaw)) throw new IllegalArgumentException("Invalid wave row");
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeLong(born);
        buf.writeFloat(yaw);
        buf.writeCollection(tops, (b, pos) -> b.writeBlockPos(pos));
    }

    private static FloodFront read(RegistryFriendlyByteBuf buf) {
        var dimension = buf.readResourceLocation();
        long born = buf.readLong();
        float yaw = buf.readFloat();
        int count = buf.readVarInt();
        if (count < 1 || count > 32) throw new IllegalArgumentException("Invalid wave width");
        var tops = new java.util.ArrayList<BlockPos>(count);
        for (int i = 0; i < count; i++) tops.add(buf.readBlockPos());
        return new FloodFront(dimension, born, yaw, tops);
    }

    @Override public Type<FloodFront> type() { return TYPE; }

    public static final class Received extends Event {
        public final FloodFront front;
        Received(FloodFront front) { this.front = front; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
