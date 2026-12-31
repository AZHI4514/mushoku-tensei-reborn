package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One snapshot for the simultaneous freeze and its short-lived visual burst. */
public record AbsoluteZeroBurst(ResourceLocation dimension, UUID id, long born, Vec3 centre, List<Integer> targets)
        implements CustomPacketPayload {
    public static final Type<AbsoluteZeroBurst> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "absolute_zero_burst"));
    private static final int MAX_TARGETS = 512;
    static final StreamCodec<RegistryFriendlyByteBuf, AbsoluteZeroBurst> CODEC = StreamCodec.ofMember(
            AbsoluteZeroBurst::write, AbsoluteZeroBurst::read);

    public AbsoluteZeroBurst {
        targets = List.copyOf(targets);
        if (targets.size() > MAX_TARGETS) throw new IllegalArgumentException("Too many Absolute Zero targets");
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeLong(born);
        buf.writeVec3(centre);
        buf.writeVarInt(targets.size());
        for (int id : targets) buf.writeVarInt(id);
    }

    private static AbsoluteZeroBurst read(RegistryFriendlyByteBuf buf) {
        var dimension = buf.readResourceLocation();
        var id = buf.readUUID();
        long born = buf.readLong();
        var centre = buf.readVec3();
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_TARGETS) throw new IllegalArgumentException("Invalid Absolute Zero target count");
        var targets = new ArrayList<Integer>(count);
        for (int i = 0; i < count; i++) targets.add(buf.readVarInt());
        return new AbsoluteZeroBurst(dimension, id, born, centre, targets);
    }

    @Override public Type<AbsoluteZeroBurst> type() { return TYPE; }

    static void send(ServerLevel level, Vec3 centre, long born, List<Integer> targets) {
        // The wire limit is per packet, never a gameplay limit. One burst even for an empty sphere.
        UUID id = UUID.randomUUID();
        int start = 0;
        do {
            int end = Math.min(start + MAX_TARGETS, targets.size());
            var packet = new AbsoluteZeroBurst(level.dimension().location(), id, born, centre, targets.subList(start, end));
            PacketDistributor.sendToPlayersNear(level, null, centre.x, centre.y, centre.z, 64, packet);
            start = end;
        } while (start < targets.size());
    }

    public static final class Received extends Event {
        public final AbsoluteZeroBurst burst;
        private Received(AbsoluteZeroBurst burst) { this.burst = burst; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
