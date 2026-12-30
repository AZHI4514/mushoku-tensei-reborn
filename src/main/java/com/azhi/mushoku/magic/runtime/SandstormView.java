package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.Sandstorm;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The origin never follows the caster. Late viewers use the same game tick and deterministic seed. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record SandstormView(ResourceLocation dimension, UUID id, UUID owner, Vec3 origin, long born)
        implements CustomPacketPayload {
    public static final Type<SandstormView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "sandstorm_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, SandstormView> CODEC = StreamCodec.ofMember(
            SandstormView::write, SandstormView::read);

    public boolean expired(long now) { return now - born >= Sandstorm.LIFETIME; }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeUUID(owner);
        buf.writeVec3(origin);
        buf.writeLong(born);
    }

    private static SandstormView read(RegistryFriendlyByteBuf buf) {
        return new SandstormView(buf.readResourceLocation(), buf.readUUID(), buf.readUUID(), buf.readVec3(), buf.readLong());
    }

    @Override public Type<SandstormView> type() { return TYPE; }

    public static final class Received extends Event {
        public final SandstormView view;
        Received(SandstormView view) { this.view = view; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, context) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
