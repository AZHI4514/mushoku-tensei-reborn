package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.magic.core.WaterSplash;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Absolute deadlines run even when field ice cancels entity ticks. Tracking sends the
 * remaining effects, without replaying the burst. Neither attachment copies on death. */
public final class WaterFilm {
    private static final Supplier<AttachmentType<Long>> UNTIL = PlayerMana.ATTACHMENTS.register("water_film_until",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).sync(ByteBufCodecs.VAR_LONG).build());

    private record Bind(ResourceLocation dimension, Vec3 point, long until) {
        static final Codec<Bind> SAVE = RecordCodecBuilder.create(b -> b.group(
                ResourceLocation.CODEC.fieldOf("dimension").forGetter(Bind::dimension),
                Vec3.CODEC.fieldOf("point").forGetter(Bind::point),
                Codec.LONG.fieldOf("until").forGetter(Bind::until)).apply(b, Bind::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Bind> SYNC = StreamCodec.ofMember(
                Bind::write, b -> new Bind(b.readResourceLocation(), b.readVec3(), b.readVarLong()));

        private void write(RegistryFriendlyByteBuf b) {
            b.writeResourceLocation(dimension);
            b.writeVec3(point);
            b.writeVarLong(until);
        }
    }

    private static final Supplier<AttachmentType<Bind>> BIND = PlayerMana.ATTACHMENTS.register("water_frost",
            () -> AttachmentType.builder(() -> new Bind(ResourceLocation.withDefaultNamespace("overworld"), Vec3.ZERO, 0))
                    .serialize(Bind.SAVE).sync(Bind.SYNC).build());

    private WaterFilm() {}

    static void soak(LivingEntity entity) {
        entity.setData(UNTIL, entity.level().getGameTime() + WaterSplash.DURATION);
    }

    public static boolean wet(Entity entity) {
        Long until = entity.getExistingDataOrNull(UNTIL);
        return until != null && entity.level().getGameTime() < until && entity.isAlive() && !entity.isSpectator();
    }

    /** Called only after the normal ice hit was accepted. The 40 ticks may outlast the film. */
    static void freezeWet(LivingEntity target) {
        if (!wet(target)) return;
        var level = target.level();
        target.setData(BIND, new Bind(level.dimension().location(), target.position(), level.getGameTime() + WaterSplash.FREEZE));
        pin(target);
    }

    public static boolean frozen(Entity entity) {
        var bind = entity.getExistingDataOrNull(BIND);
        return bind != null && entity.level().getGameTime() < bind.until && entity.isAlive() && !entity.isSpectator()
                && entity.level().dimension().location().equals(bind.dimension);
    }

    // Stop travel only. Keep time, hurt immunity, other effects and the player's view ticking.
    private static void pin(Entity entity) {
        if (!frozen(entity)) return;
        var point = entity.getData(BIND).point;
        if (entity.distanceToSqr(point) > 1e-8) {
            if (entity instanceof ServerPlayer player) player.teleportTo(point.x, point.y, point.z);
            else entity.setPos(point);
        }
        entity.setDeltaMovement(Vec3.ZERO);
        entity.resetFallDistance();
    }

    public static void register(IEventBus bus) {
        bus.addListener(WaterFilm::before);
        bus.addListener(WaterFilm::after);
        bus.addListener(WaterFilm::beforePlayer);
        bus.addListener(WaterFilm::afterPlayer);
    }

    private static void beforePlayer(PlayerTickEvent.Pre event) { pin(event.getEntity()); }
    private static void afterPlayer(PlayerTickEvent.Post event) { finish(event.getEntity()); }

    private static void before(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof LivingEntity living && !(living instanceof Player)) pin(living);
    }

    private static void after(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity living && !(living instanceof Player)) finish(living);
    }

    private static void finish(LivingEntity entity) {
        if (entity.level() instanceof ServerLevel) {
            if (entity.hasData(UNTIL) && !wet(entity)) entity.removeData(UNTIL);
            if (entity.hasData(BIND) && !frozen(entity)) entity.removeData(BIND);
        }
        pin(entity);
    }
}
