package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Immutable release pose. A later turn or another cast cannot redirect an old wake. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record WindGust(ResourceLocation dimension, int caster, long tick, Vec3 centre, Vec3 axis) implements CustomPacketPayload {
    public static final Type<WindGust> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "wind_gust"));
    static final StreamCodec<RegistryFriendlyByteBuf, WindGust> CODEC = StreamCodec.ofMember(
            WindGust::write, buf -> new WindGust(buf.readResourceLocation(), buf.readVarInt(),
                    buf.readLong(), buf.readVec3(), buf.readVec3()));

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeVarInt(caster);
        buf.writeLong(tick);
        buf.writeVec3(centre);
        buf.writeVec3(axis);
    }

    @Override public Type<WindGust> type() { return TYPE; }

    public static final class Received extends Event {
        public final WindGust gust;
        Received(WindGust gust) { this.gust = gust; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }

    static void send(ServerPlayer caster, Vec3 axis) {
        var level = caster.serverLevel();
        var gust = new WindGust(level.dimension().location(), caster.getId(), level.getGameTime(),
                caster.getBoundingBox().getCenter(), axis);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, gust);
    }
}
