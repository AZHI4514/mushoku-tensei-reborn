package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Confinement;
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

/**
 * Only SEALED is persistent. Reuse the reserved VarInt for the kind, including on
 * preview and removal. Existing confinement messages used -1.
 */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record ConfinementView(ResourceLocation dimension, UUID id, UUID owner, Vec3 origin, long born,
                              Stage stage, int variant, int duration) implements CustomPacketPayload {
    public static final int CONFINEMENT = -1;
    public static final int PHYSICAL_SHIELD = 1;

    public boolean physical() { return variant == PHYSICAL_SHIELD; }

    public enum Stage { DRAW, OPEN, CANCEL, SEALED, REMOVE }
    public static final Type<ConfinementView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "confinement_view"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ConfinementView> CODEC = StreamCodec.ofMember(
            ConfinementView::write, ConfinementView::read);

    public boolean contains(Vec3 point) {
        return Confinement.inside(point.x - origin.x, point.y - origin.y, point.z - origin.z);
    }

    ConfinementView stage(Stage next) {
        return new ConfinementView(dimension, id, owner, origin, born, next, variant, duration);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeUUID(owner);
        buf.writeVec3(origin);
        buf.writeLong(born);
        buf.writeEnum(stage);
        buf.writeVarInt(variant);
        buf.writeVarInt(duration);
    }

    private static ConfinementView read(RegistryFriendlyByteBuf buf) {
        return new ConfinementView(buf.readResourceLocation(), buf.readUUID(), buf.readUUID(), buf.readVec3(),
                buf.readLong(), buf.readEnum(Stage.class), buf.readVarInt(), buf.readVarInt());
    }

    @Override public Type<ConfinementView> type() { return TYPE; }

    public static final class Received extends Event {
        public final ConfinementView view;
        Received(ConfinementView view) { this.view = view; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC,
                (packet, context) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
