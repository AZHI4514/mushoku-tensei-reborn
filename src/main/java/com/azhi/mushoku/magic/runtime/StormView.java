package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.magic.core.storm.StormParams;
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
                        long seed, long born, int chantTicks, Kind kind, long activated, long cancelled, int retiredAt,
                        long expiresAt, List<StormStrikes.Strike> strikes) implements CustomPacketPayload {
    /** Both spawn data and recurring snapshots use this ordering. */
    public enum Kind {
        CUMULONIMBUS(StormParams.DEFAULT), LIGHTNING(StormParams.LIGHTNING), SQUALL(StormParams.SQUALL);

        public final StormParams params;
        Kind(StormParams params) { this.params = params; }
    }

    public boolean lightning() { return kind == Kind.LIGHTNING; }

    public static final long UNSET = Long.MIN_VALUE;
    public static final Type<StormView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "storm_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, StormView> CODEC = StreamCodec.ofMember(StormView::write, StormView::read);

    public double age(long now, float partial) {
        return activated == UNSET ? -1 : now - activated + (double) partial;
    }

    public boolean forming() { return activated == UNSET; }

    /** Sample the visual clock independently of the authoritative age of the storm.
     * A negative handoff means this viewer did not see the preceding chant. */
    public StormPlan.Frame frame(StormPlan plan, double elapsed, double stormAge, double handoff) {
        if (!forming()) {
            double start = Math.max(activated - born, handoff);
            return plan.activationFrame(elapsed, chantTicks, stormAge, retiredAt, elapsed - start);
        }
        double fadeAge = cancelAge(elapsed, handoff);
        double growth = elapsed - fadeAge;
        return new StormPlan.Frame(plan.forming(growth, Math.max(1, chantTicks), fadeAge),
                plan.formingRain(growth, chantTicks, fadeAge), 0);
    }

    public double cancelAge(double elapsed, double handoff) {
        if (cancelled == UNSET) return 0;
        double stop = handoff < 0 ? cancelled - born : handoff;
        return Math.max(0, elapsed - stop);
    }

    public StormPlan.Cloud cloud(StormPlan plan, long now, float partial) {
        return frame(plan, now - born + (double) partial, age(now, partial), -1).cloud();
    }

    public double condensation(StormPlan plan, long now, float partial) {
        return frame(plan, now - born + (double) partial, age(now, partial), -1).condensation();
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
        buf.writeEnum(kind);
        buf.writeLong(activated);
        buf.writeLong(cancelled);
        buf.writeVarInt(retiredAt);
        buf.writeLong(expiresAt);
        buf.writeCollection(strikes, (out, strike) -> strike.write(out));
    }

    private static StormView read(RegistryFriendlyByteBuf buf) {
        return new StormView(buf.readResourceLocation(), buf.readUUID(), buf.readBlockPos(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readLong(), buf.readLong(), buf.readVarInt(), buf.readEnum(Kind.class), buf.readLong(),
                buf.readLong(), buf.readVarInt(), buf.readLong(), buf.readList(StormStrikes.Strike::read));
    }

    @Override public Type<StormView> type() { return TYPE; }

    public static final class Received extends Event {
        public final StormView view;
        Received(StormView view) { this.view = view; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC,
                (packet, context) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
