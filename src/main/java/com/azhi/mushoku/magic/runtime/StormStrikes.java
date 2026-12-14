package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A tick's successful strikes. The same records travel with the cloud when tracking starts later. */
public record StormStrikes(ResourceLocation dimension, UUID cloud, int age, List<Strike> strikes) implements CustomPacketPayload {
    public static final Type<StormStrikes> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "storm_strikes"));
    private static final StreamCodec<RegistryFriendlyByteBuf, StormStrikes> CODEC =
            StreamCodec.ofMember(StormStrikes::write, StormStrikes::read);

    public record Strike(int index, BlockPos foot, UUID lightning) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(index);
            buf.writeBlockPos(foot);
            buf.writeUUID(lightning);
        }

        static Strike read(FriendlyByteBuf buf) {
            return new Strike(buf.readVarInt(), buf.readBlockPos(), buf.readUUID());
        }
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(cloud);
        buf.writeVarInt(age);
        buf.writeCollection(strikes, (out, strike) -> strike.write(out));
    }

    private static StormStrikes read(RegistryFriendlyByteBuf buf) {
        return new StormStrikes(buf.readResourceLocation(), buf.readUUID(), buf.readVarInt(), buf.readList(Strike::read));
    }

    public Type<StormStrikes> type() { return TYPE; }

    public static final class Received extends Event {
        public final StormStrikes batch;
        Received(StormStrikes batch) { this.batch = batch; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
