package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One visual at the exact end of flight, independent of the projectile removal packet. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record FireballBurst(ResourceLocation dimension, UUID id, long tick, Vec3 centre) implements CustomPacketPayload {
    public static final Type<FireballBurst> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "fireball_burst"));
    static final StreamCodec<RegistryFriendlyByteBuf, FireballBurst> CODEC = StreamCodec.ofMember(
            FireballBurst::write, buf -> new FireballBurst(buf.readResourceLocation(), buf.readUUID(),
                    buf.readLong(), buf.readVec3()));

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeLong(tick);
        buf.writeVec3(centre);
    }

    @Override public Type<FireballBurst> type() { return TYPE; }

    public static final class Received extends Event {
        public final FireballBurst burst;
        Received(FireballBurst burst) { this.burst = burst; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }

    static void send(ServerLevel level, UUID id, Vec3 centre) {
        var burst = new FireballBurst(level.dimension().location(), id, level.getGameTime(), centre);
        for (var viewer : level.players())
            if (viewer.distanceToSqr(centre) < 64 * 64) PacketDistributor.sendToPlayer(viewer, burst);
    }
}
