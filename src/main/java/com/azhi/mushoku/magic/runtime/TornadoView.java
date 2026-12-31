package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.SpellMode;
import com.azhi.mushoku.magic.core.Tornado;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome.Precipitation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One active sky per Overworld. Never attach the override to a shared biome or another dimension. */
@EventBusSubscriber(modid = Mushoku.MOD_ID)
public record TornadoView(SpellMode mode, Vec3 origin, long born) implements CustomPacketPayload {
    public static final TornadoView NONE = new TornadoView(SpellMode.DEFAULT, Vec3.ZERO, 0);
    public static final Type<TornadoView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "tornado_view"));
    static final StreamCodec<RegistryFriendlyByteBuf, TornadoView> CODEC = StreamCodec.ofMember(
            TornadoView::write, buf -> new TornadoView(buf.readEnum(SpellMode.class), buf.readVec3(), buf.readLong()));

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeEnum(mode);
        buf.writeVec3(origin);
        buf.writeLong(born);
    }

    @Override public Type<TornadoView> type() { return TYPE; }

    public interface Sky {
        TornadoView mushokuTornado();
        void mushokuSetTornado(TornadoView view);
    }

    public static TornadoView of(Level level) {
        return level instanceof Sky sky ? sky.mushokuTornado() : NONE;
    }

    public boolean active() { return mode != SpellMode.DEFAULT; }

    public boolean expired(long now) { return now - born >= Tornado.LIFETIME; }

    public Precipitation precipitation(Precipitation natural) {
        return switch (mode) {
            case SNOW -> Precipitation.SNOW;
            case THUNDER, RAIN -> Precipitation.RAIN;
            case CLEAR -> Precipitation.NONE;
            default -> natural;
        };
    }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (view, context) -> {
            var level = context.player().level();
            if (level.dimension() == Level.OVERWORLD) ((Sky) level).mushokuSetTornado(view);
        });
    }
}
