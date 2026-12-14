package com.azhi.mushoku.magic.runtime.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.runtime.WaterBallEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record WaterImpact(UUID id, ResourceLocation dimension, long tick, Vec3 point, Vec3 direction,
                          long seed, BlockPos block, Direction face) implements CustomPacketPayload {
    public static final Type<WaterImpact> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID,"water_impact"));
    private static final StreamCodec<RegistryFriendlyByteBuf,WaterImpact> CODEC =
            StreamCodec.ofMember(WaterImpact::write, WaterImpact::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeResourceLocation(dimension);
        buf.writeLong(tick);
        buf.writeVec3(point);
        buf.writeVec3(direction);
        buf.writeLong(seed);
        buf.writeBoolean(block != null);
        if (block != null) {
            buf.writeBlockPos(block);
            buf.writeEnum(face);
        }
    }

    private static WaterImpact read(RegistryFriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        var dimension = buf.readResourceLocation();
        long tick = buf.readLong();
        Vec3 point = buf.readVec3();
        Vec3 direction = buf.readVec3();
        long seed = buf.readLong();
        boolean surface = buf.readBoolean();
        return new WaterImpact(id, dimension, tick, point, direction, seed,
                surface ? buf.readBlockPos() : null, surface ? buf.readEnum(Direction.class) : null);
    }

    public Type<WaterImpact> type() { return TYPE; }

    public static final class Received extends Event {
        public final WaterImpact impact;
        Received(WaterImpact impact) { this.impact = impact; }
    }

    public static final class Hit extends Event {
        public final WaterImpact impact;
        public final int edits;
        public final long editNanos;
        Hit(WaterImpact impact, int edits, long editNanos) {
            this.impact = impact;
            this.edits = edits;
            this.editNanos = editNanos;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }

    public static void send(ServerLevel level, WaterBallEntity ball, HitResult hit, int edits, long editNanos) {
        var blockHit = hit instanceof BlockHitResult b ? b : null;
        UUID id = ball.getUUID();
        Vec3 p = hit.getLocation();
        var message = new WaterImpact(id, level.dimension().location(), level.getGameTime(), p,
                ball.getDeltaMovement().normalize(), VfxCapture.seed(id),
                blockHit == null ? null : blockHit.getBlockPos().immutable(), blockHit == null ? null : blockHit.getDirection());
        NeoForge.EVENT_BUS.post(new Hit(message, edits, editNanos));
        PacketDistributor.sendToPlayersNear(level,null,p.x,p.y,p.z,64,message);
    }
}
