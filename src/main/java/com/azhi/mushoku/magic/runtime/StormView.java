package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record StormView(ResourceLocation dimension, UUID id, BlockPos foot, double base, double wall, double top,
                        long seed, long born, int chantTicks, boolean lightning, long activated, long cancelled, int retiredAt,
                        long expiresAt, List<StormStrikes.Strike> strikes) implements CustomPacketPayload {
    public static final long UNSET = Long.MIN_VALUE;
    public static final Type<StormView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "storm_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, StormView> CODEC = StreamCodec.ofMember(StormView::write, StormView::read);

    public double age(long now, float partial) {
        return activated == UNSET ? -1 : now - activated + (double) partial;
    }

    public boolean forming() { return activated == UNSET; }

    /** The deck and its condensation stop growing together, even on a very short chant. */
    public double formationAge(long now, float partial) {
        if (!forming()) return -1;
        return cancelled == UNSET ? now - born + (double) partial : cancelled - born;
    }

    public double cancelAge(long now, float partial) {
        return cancelled == UNSET ? 0 : Math.max(0, now - cancelled + (double) partial);
    }

    public StormPlan.Cloud cloud(StormPlan plan, long now, float partial) {
        if (activated != UNSET) {
            double stormAge = age(now, partial);
            // A short chant can finish before the activation snapshot reaches the client.
            // Keep sampling the formation clock while the local clock is still before the
            // authoritative activation tick, instead of showing a complete cloud early.
            if (stormAge < 0 && chantTicks > 0)
                return plan.forming(Math.clamp(now - born + (double) partial, 0, chantTicks), chantTicks, 0);
            return plan.active(stormAge, retiredAt);
        }
        return plan.forming(formationAge(now, partial), Math.max(1, chantTicks), cancelAge(now, partial));
    }

    public double condensation(StormPlan plan, long now, float partial) {
        return forming() ? plan.formingRain(formationAge(now, partial), chantTicks, cancelAge(now, partial)) : 0;
    }

    public double rainRadius(StormPlan plan, StormPlan.Cloud cloud) {
        return forming() ? cloud.radius(plan.params()) : plan.params().radius();
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeBlockPos(foot);
        buf.writeDouble(base);
        buf.writeDouble(wall);
        buf.writeDouble(top);
        buf.writeLong(seed);
        buf.writeLong(born);
        buf.writeVarInt(chantTicks);
        buf.writeBoolean(lightning);
        buf.writeLong(activated);
        buf.writeLong(cancelled);
        buf.writeVarInt(retiredAt);
        buf.writeLong(expiresAt);
        buf.writeCollection(strikes, (out, strike) -> strike.write(out));
    }

    private static StormView read(RegistryFriendlyByteBuf buf) {
        return new StormView(buf.readResourceLocation(), buf.readUUID(), buf.readBlockPos(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readLong(), buf.readLong(), buf.readVarInt(), buf.readBoolean(), buf.readLong(),
                buf.readLong(), buf.readVarInt(), buf.readLong(), buf.readList(StormStrikes.Strike::read));
    }

    @Override public Type<StormView> type() { return TYPE; }

    public static final class Received extends Event {
        public final StormView view;
        Received(StormView view) { this.view = view; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, context) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
