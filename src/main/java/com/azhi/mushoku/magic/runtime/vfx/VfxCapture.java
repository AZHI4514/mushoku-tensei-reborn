package com.azhi.mushoku.magic.runtime.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.WaterBallFlight;
import com.azhi.mushoku.magic.runtime.WaterBallEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Mushoku.MOD_ID)
public final class VfxCapture {
    public static final boolean ENABLED = Boolean.getBoolean("mushoku.vfx.capture");
    public static final long SEED = 4514;
    private static final Map<UUID, Round> rounds = new HashMap<>();
    public enum Scene {
        WATER_WALL_FRONT(0), WATER_WALL_LEFT(-5), WATER_WALL_RIGHT(5), WATER_FLOOR(0),
        // Slice 2c: the cumulonimbus at S+120, S+250, S+520, S+560 and S+700 by default (the tick argument is S+N).
        STORM_FORM(0), STORM_FLURRY(0), STORM_CONVERGE(0), STORM_FINALE(0), STORM_CLEAR(0);
        final int lateral;
        Scene(int lateral) { this.lateral = lateral; }
        public String label() { return name().toLowerCase(Locale.ROOT); }
        public boolean storm() { return name().startsWith("STORM_"); }
    }

    public record Ticket(UUID id, Scene scene, int age) implements CustomPacketPayload {
        static final Type<Ticket> TYPE = new Type<>(key("vfx_capture"));
        public Type<Ticket> type() { return TYPE; }
    }
    public record Sample(UUID id, String result) implements CustomPacketPayload {
        static final Type<Sample> TYPE = new Type<>(key("vfx_sample"));
        public Type<Sample> type() { return TYPE; }
    }
    public static final class Requested extends Event {
        public final Ticket ticket;
        Requested(Ticket ticket) { this.ticket = ticket; }
    }
    private static final class Round {
        final Ticket ticket;
        WaterImpact impact;
        int edits;
        long editNanos;
        com.azhi.mushoku.magic.runtime.CumulonimbusEntity storm;
        String result = "缺测";
        Round(Ticket ticket) { this.ticket = ticket; }
    }
    private VfxCapture() {}
    private static ResourceLocation key(String name) {
        return ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID,name);
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        var registrar = e.registrar("1");
        registrar.playToClient(Ticket.TYPE, StreamCodec.of((buf,t) -> {
            buf.writeUUID(t.id()); buf.writeEnum(t.scene()); buf.writeVarInt(t.age());
        }, buf -> new Ticket(buf.readUUID(),buf.readEnum(Scene.class),buf.readVarInt())),
                (packet,ctx) -> { if (ENABLED) NeoForge.EVENT_BUS.post(new Requested(packet)); });
        registrar.playToServer(Sample.TYPE, StreamCodec.of((buf,s) -> {
            buf.writeUUID(s.id()); buf.writeUtf(s.result(),1024);
        }, buf -> new Sample(buf.readUUID(),buf.readUtf(1024))), (sample,ctx) -> {
            var round = rounds.get(ctx.player().getUUID());
            if (ENABLED && round != null && round.ticket.id().equals(sample.id())) round.result = sample.result();
        });
    }

    static long seed(UUID id) {
        if (ENABLED && rounds.values().stream().anyMatch(r -> r.ticket.id().equals(id))) return SEED;
        return id.getLeastSignificantBits();
    }
    @SubscribeEvent public static void hit(WaterImpact.Hit event) {
        if (ENABLED) rounds.values().stream().filter(r -> r.ticket.id().equals(event.impact.id()))
                .forEach(r -> {
                    r.impact = event.impact;
                    r.edits = event.edits;
                    r.editNanos = event.editNanos;
                });
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e) { rounds.remove(e.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { rounds.clear(); }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        if (!ENABLED) return;
        var capture = Commands.literal("capture");
        for (Scene scene : Scene.values()) capture.then(Commands.literal(scene.label()).then(
                Commands.argument("tick", IntegerArgumentType.integer(0)).executes(ctx -> {
                    start(ctx.getSource().getPlayerOrException(),scene,IntegerArgumentType.getInteger(ctx,"tick"));
                    return 1;
                })));
        var report = Commands.literal("report").executes(ctx -> {
            var p = ctx.getSource().getPlayerOrException();
            var r = rounds.get(p.getUUID());
            String text = r != null && r.storm != null ? r.ticket + " client=" + p.getScoreboardName()
                    + " seed=" + SEED + " stormAge=" + (r.storm.isRemoved() ? "removed" : r.storm.ageTicks())
                    + " vanillaBolts=" + r.storm.boltsSpawned() + " blockEdits=0 vanillaFireBlocks=" + r.storm.blocksSetOnFire()
                    + " clientSample=" + r.result
                    : r == null ? "No capture" : r.ticket + " client=" + p.getScoreboardName()
                    + " hit=" + (r.impact == null ? "缺测" : r.impact.face() == null ? "entity" : r.impact.face())
                    + (r.impact == null ? "" : " at="+r.impact.point()+" block="+r.impact.block()+" dir="+r.impact.direction())
                    + " blockEdits=" + r.edits + " blockPeak=" + r.edits + " editMs=" + r.editNanos / 1e6
                    + " clientSample=" + r.result;
            ctx.getSource().sendSuccess(() -> Component.literal(text),false);
            return 1;
        });
        event.getDispatcher().register(Commands.literal("mushoku").then(Commands.literal("vfx")
                .requires(s -> s.hasPermission(2)).then(capture).then(report)));
    }

    private static void start(ServerPlayer p, Scene scene, int age) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var level = p.serverLevel();
        if (scene.storm()) {
            // The storm stands 44 blocks ahead of the player, who stays where they are as the fixed camera.
            Vec3 ahead = p.getLookAngle().multiply(1, 0, 1);
            ahead = ahead.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : ahead.normalize();
            var storm = com.azhi.mushoku.magic.runtime.CumulonimbusEntity.summon(p, p.position().add(ahead.scale(44)), SEED);
            if (storm == null) throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                    Component.literal("Could not summon the capture storm")).create();
            var ticket = new Ticket(storm.getUUID(), scene, age);
            var round = new Round(ticket);
            round.storm = storm;
            rounds.put(p.getUUID(), round);
            PacketDistributor.sendToPlayer(p, ticket);
            return;
        }
        var targetBlock = scene == Scene.WATER_FLOOR ? new net.minecraft.core.BlockPos(201,139,204)
                : new net.minecraft.core.BlockPos(201,141,200);
        if (!level.getBlockState(targetBlock).is(net.minecraft.world.level.block.Blocks.STONE)) {
            throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                    Component.literal("Capture scene needs stone at " + targetBlock)).create();
        }
        boolean floor = scene == Scene.WATER_FLOOR;
        Vec3 target = new Vec3(201.5,floor ? 140 : 141.6,floor ? 204.5 : 201);
        Vec3 camera = new Vec3(204.6,floor ? 140.9 : 141.62,floor ? 207 : 204.3);
        Vec3 look = target.subtract(camera);
        p.teleportTo(level,camera.x,camera.y-p.getEyeHeight(),camera.z,
                (float)Math.toDegrees(Math.atan2(-look.x,look.z)),
                (float)-Math.toDegrees(Math.atan2(look.y,look.horizontalDistance())));
        level.setDayTime(6000);
        level.setWeatherParameters(6000,0,false,false);
        var ball = new WaterBallEntity(ModEntities.WATER_BALL.get(),level);
        Vec3 start = floor ? target.add(0,6,0) : target.add(scene.lateral,0,6);
        ball.setPos(start);
        ball.setOwner(p);
        ball.setDeltaMovement(target.subtract(start).normalize().scale(WaterBallFlight.SPEED));
        var ticket = new Ticket(ball.getUUID(),scene,age);
        rounds.put(p.getUUID(),new Round(ticket));
        PacketDistributor.sendToPlayer(p,ticket);
        level.addFreshEntity(ball);
    }
}
