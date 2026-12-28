package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A clocked snapshot, plus any confirmed contacts. No client input participates in the hit test. */
public record BlizzardBurst(ResourceLocation dimension, UUID id, long born, Vec3 origin, List<Vec3> impacts)
        implements CustomPacketPayload {
    public static final Type<BlizzardBurst> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "blizzard_burst"));
    static final StreamCodec<RegistryFriendlyByteBuf, BlizzardBurst> CODEC = StreamCodec.ofMember(BlizzardBurst::write, BlizzardBurst::read);
    static final int MAX_IMPACTS = 64;

    public BlizzardBurst {
        impacts = List.copyOf(impacts);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeLong(born);
        buf.writeVec3(origin);
        buf.writeVarInt(impacts.size());
        for (var point : impacts) buf.writeVec3(point);
    }

    private static BlizzardBurst read(RegistryFriendlyByteBuf buf) {
        var dimension = buf.readResourceLocation();
        var id = buf.readUUID();
        long born = buf.readLong();
        var origin = buf.readVec3();
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_IMPACTS) throw new IllegalArgumentException("Invalid Blizzard hit count");
        var points = new java.util.ArrayList<Vec3>(count);
        for (int i = 0; i < count; i++) points.add(buf.readVec3());
        return new BlizzardBurst(dimension, id, born, origin, points);
    }

    @Override public Type<BlizzardBurst> type() { return TYPE; }

    public static final class Received extends Event {
        public final BlizzardBurst burst;

        Received(BlizzardBurst burst) { this.burst = burst; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
