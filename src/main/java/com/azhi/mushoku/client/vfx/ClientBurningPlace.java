package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.fire.FireRing;
import com.azhi.mushoku.magic.runtime.BurningPlaceView;
import com.azhi.mushoku.magic.runtime.WaterShieldEntity;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** A ring only exists after the server has paid for it. A new chant can coexist with the old ring. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientBurningPlace {
    private static final Map<UUID, Rings> RINGS = new HashMap<>();
    private static final int SECTORS = 64;

    private ClientBurningPlace() {}

    // The scene depth hides fire behind walls. This profile also prevents a wall
    // between the caster and the camera from sprouting flames on the camera side.
    // Each cast has its own start/stop, but rings on the same body share all 64 terrain rays.
    private static final class Rings {
        final Map<UUID, Long> starts = new LinkedHashMap<>();
        final float[] distances = new float[SECTORS];
        long measured = Long.MIN_VALUE;

        void measure(Player player) {
            var level = player.level();
            if (measured == level.getGameTime()) return;
            measured = level.getGameTime();
            var from = player.getBoundingBox().getCenter();
            for (int i = 0; i < distances.length; i++) {
                double angle = (i + .5) * (2 * Math.PI / distances.length);
                var to = from.add(FireRing.RADIUS * Math.cos(angle), 0, FireRing.RADIUS * Math.sin(angle));
                var ray = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
                distances[i] = (float) Math.min(from.distanceTo(level.clip(ray).getLocation()),
                        WaterShieldEntity.obstruction(level, from, to));
            }
        }
    }

    @SubscribeEvent public static void receive(BurningPlaceView.Received event) {
        var level = Minecraft.getInstance().level;
        var view = event.view;
        if (level == null || !level.dimension().location().equals(view.dimension())) return;
        if (view.stopped()) {
            var rings = RINGS.get(view.caster());
            if (rings != null) {
                rings.starts.remove(view.id());
                if (rings.starts.isEmpty()) RINGS.remove(view.caster());
            }
        } else {
            RINGS.computeIfAbsent(view.caster(), ignored -> new Rings()).starts.put(view.id(), view.started());
        }
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Player player)
            RINGS.remove(player.getUUID());
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        RINGS.clear();
        FireVolume.release();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || RINGS.isEmpty() || mc.isPaused() || !level.tickRateManager().runsNormally()) return;
        long now = level.getGameTime();
        RINGS.values().removeIf(rings -> {
            rings.starts.values().removeIf(started -> now - started >= FireRing.DURATION);
            return rings.starts.isEmpty();
        });
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        for (var player : level.players()) {
            var rings = RINGS.get(player.getUUID());
            if (rings == null || !player.isAlive() || player.isSpectator() || player.distanceToSqr(camera) > 32 * 32)
                continue;
            rings.measure(player);
            for (long started : rings.starts.values()) {
                long age = now - started;
                if (FireRing.active(age)) sparks(player, FireRing.flame(age), rings.distances);
            }
        }
    }

    private static void sparks(Player player, FireRing.Flame fire, float[] distances) {
        var level = player.level();
        int count = ClientWater.budget((int) ((1 + 7 * fire.burst() + 2 * fire.swell()) * fire.strength()));
        for (int i = 0; i < count; i++) {
            int sector = level.random.nextInt(SECTORS);
            double angle = (sector + .5) * (2 * Math.PI / SECTORS);
            double radius = distances[sector] * (.2 + .72 * level.random.nextDouble());
            if (radius < .42) continue;
            double x = Math.cos(angle), z = Math.sin(angle);
            level.addParticle(ParticleTypes.SMALL_FLAME, player.getX() + x * radius,
                    player.getY() + .18 + .66 * level.random.nextDouble(), player.getZ() + z * radius,
                    .035 * x, .045 + .08 * level.random.nextDouble(), .035 * z);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera();
        var eye = camera.getPosition();
        for (var player : mc.level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(eye) > 80 * 80) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            var rings = RINGS.get(player.getUUID());
            if (rings != null) {
                rings.measure(player);
                var origin = player.getPosition(partial).subtract(eye);
                for (long started : rings.starts.values()) {
                    double age = Math.max(0, mc.level.getGameTime() - started + (double) partial);
                    if (age < FireRing.DURATION) {
                        FireVolume.draw(mc, origin, FireRing.RADIUS, age, FireRing.flame(age), first,
                                player.getUUID().hashCode() & 255, rings.distances);
                    }
                }
            }
            if (!first) drawPalm(mc, event, player, partial, false);
        }
    }

    // Paint only the camera's own hand after the fog pass. Both still use scene depth
    // and the same weather target, including when Fabulous graphics are enabled.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderLocalPalm(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || !FirstPersonCastEffects.localView()) return;
        var mc = Minecraft.getInstance();
        drawPalm(mc, event, mc.player, event.getPartialTick().getGameTimeDeltaPartialTick(false), true);
    }

    private static void drawPalm(Minecraft mc, RenderLevelStageEvent event, Player player, float partial, boolean first) {
        if (!ClientChant.burningPlace(player)) return;
        double progress = ClientChant.progress(player, partial);
        if (progress <= 0) return;
        double warmth = FireRing.palm(progress);
        if (warmth < .01) return;
        var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
        double radius = (first ? .104 : .22 * player.getScale()) * (.4 + .6 * warmth);
        FireVolume.draw(mc, hand.subtract(event.getCamera().getPosition()), radius, progress * ClientChant.duration(player),
                new FireRing.Flame(0, warmth, warmth), first, player.getUUID().hashCode() & 255, null);
    }
}
