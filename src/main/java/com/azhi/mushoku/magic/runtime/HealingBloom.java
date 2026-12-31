package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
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

/** Only a successful heal emits a bloom. Negative targets mark stationary tree repairs. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record HealingBloom(ResourceLocation dimension, int target, long tick, Vec3 centre, boolean fullHeal) implements CustomPacketPayload {
    public static final Type<HealingBloom> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "healing_bloom"));
    static final StreamCodec<RegistryFriendlyByteBuf, HealingBloom> CODEC = StreamCodec.ofMember(
            HealingBloom::write, buf -> new HealingBloom(buf.readResourceLocation(), buf.readVarInt(),
                    buf.readLong(), buf.readVec3(), buf.readBoolean()));

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeVarInt(target);
        buf.writeLong(tick);
        buf.writeVec3(centre);
        buf.writeBoolean(fullHeal);
    }

    @Override public Type<HealingBloom> type() { return TYPE; }

    public static final class Received extends Event {
        public final HealingBloom bloom;
        Received(HealingBloom bloom) { this.bloom = bloom; }
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }

    static void send(ServerLevel level, int target, Vec3 centre, boolean fullHeal) {
        var bloom = new HealingBloom(level.dimension().location(), target, level.getGameTime(), centre, fullHeal);
        for (var viewer : level.players())
            if (viewer.distanceToSqr(centre) < 64 * 64) PacketDistributor.sendToPlayer(viewer, bloom);
    }
}
