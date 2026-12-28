package com.azhi.mushoku.magic.runtime;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.EarthMotion;
import com.azhi.mushoku.magic.core.earth.FortressPlan;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only the fitted base heights need to travel. Both sides use the same grid and motion. */
public record EarthRise(ResourceLocation dimension, UUID id, BlockPos origin, Direction facing, Form form, int stem,
                        List<Column> columns, long born, int duration, ChantPackets.Phase phase)
        implements CustomPacketPayload {
    public enum Form { WALL, FORTRESS, LANCE }

    /** The visual and collision lift finishes before the longer chant settles. */
    public static final int MOTION_TICKS = 80;
    public static final Type<EarthRise> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "earth_rise"));
    static final StreamCodec<RegistryFriendlyByteBuf, EarthRise> CODEC = StreamCodec.ofMember(EarthRise::write, EarthRise::read);

    public EarthRise {
        columns = List.copyOf(columns);
    }

    EarthRise stage(ChantPackets.Phase result) {
        return new EarthRise(dimension, id, origin, facing, form, stem, columns, born, duration, result);
    }

    public BlockPos position(Column column, int y) {
        return origin.relative(facing, column.z()).relative(facing.getClockWise(), column.x()).above(y);
    }

    public boolean lance() { return form == Form.LANCE; }

    public double lift(Column c, double progress) {
        return lance() ? LancePlan.lift(c, progress) : (c.top() - c.bottom()) * EarthMotion.lift(progress, c.delay());
    }

    /** Exposed solid only, from the ground to this column's moving top. */
    public AABB lanceBox(Column c, double progress) {
        var foot = position(c, 0);
        return new AABB(foot.getX(), foot.getY(), foot.getZ(),
                foot.getX() + 1, foot.getY() + lift(c, progress), foot.getZ() + 1);
    }

    public int motionTicks() {
        return Math.min(duration, MOTION_TICKS);
    }

    public double progress(double age) {
        return Math.clamp(age / motionTicks(), 0, 1);
    }

    /** Minimum corner of a moving cube at local layer zero, including scaling around its centre. */
    public record Plate(double x, double y, double z, double size) {}

    public Plate plate(Column c, double progress) {
        if (lance()) {
            double height = lift(c, progress);
            if (height <= 0) return null;
            var foot = position(c, 0);
            return new Plate(foot.getX(), foot.getY() + height - c.top(), foot.getZ(), 1);
        }
        double size = c.scale(progress);
        if (size < .01) return null;
        var delta = c.motion(progress);
        if (!c.roof() && c.top() + delta.y() <= c.bottom() + .001) return null;
        var base = position(c, 0);
        var right = facing.getClockWise();
        double inset = (1 - size) / 2;
        return new Plate(base.getX() + inset + right.getStepX() * delta.x() + facing.getStepX() * delta.z(),
                base.getY() + inset + delta.y(),
                base.getZ() + inset + right.getStepZ() * delta.x() + facing.getStepZ() * delta.z(), size);
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeUUID(id);
        buf.writeBlockPos(origin);
        buf.writeEnum(facing);
        buf.writeEnum(form);
        if (lance()) buf.writeVarInt(stem);
        else for (var c : columns) if (!c.roof()) buf.writeByte(c.bottom());
        buf.writeLong(born);
        buf.writeVarInt(duration);
        buf.writeEnum(phase);
    }

    private static EarthRise read(RegistryFriendlyByteBuf buf) {
        var dimension = buf.readResourceLocation();
        var id = buf.readUUID();
        var origin = buf.readBlockPos();
        var facing = buf.readEnum(Direction.class);
        var form = buf.readEnum(Form.class);
        int stem = 0;
        List<Column> columns;
        if (form == Form.LANCE) {
            stem = buf.readVarInt();
            columns = LancePlan.COLUMNS;
        } else {
            columns = new ArrayList<>();
            var mode = form == Form.WALL ? FortressPlan.Mode.WALL : FortressPlan.Mode.FORTRESS;
            for (var c : FortressPlan.columns(mode)) columns.add(c.roof() ? c : c.atGround(buf.readByte()));
        }
        return new EarthRise(dimension, id, origin, facing, form, stem, columns,
                buf.readLong(), buf.readVarInt(), buf.readEnum(ChantPackets.Phase.class));
    }

    @Override public Type<EarthRise> type() { return TYPE; }

    public static final class Received extends Event {
        public final EarthRise rise;
        Received(EarthRise rise) { this.rise = rise; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        // Both peers reconstruct the lance locally. A v2 peer would still see a 2x2 cube.
        event.registrar("3").playToClient(TYPE, CODEC, (packet, ctx) -> NeoForge.EVENT_BUS.post(new Received(packet)));
    }
}
