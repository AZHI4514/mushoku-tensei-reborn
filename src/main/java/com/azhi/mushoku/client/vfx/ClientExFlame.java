package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.fire.ExFlame;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.ExFlameEntity;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** One visual per tracked entity, including overlapping casts and observers entering mid-flight. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientExFlame {
    private static final Map<ExFlameEntity, float[]> BALLS = new LinkedHashMap<>();

    private ClientExFlame() {}

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof ExFlameEntity ball) BALLS.put(ball, null);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof ExFlameEntity ball) BALLS.remove(ball);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BALLS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        var random = mc.level.random;
        for (var ball : BALLS.keySet()) {
            if (ball.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 48 * 48) continue;
            var centre = ball.getBoundingBox().getCenter();
            boolean flying = ball.impactTime() < 0;
            int count = ClientWater.budget(flying ? 4 : 2);
            for (int i = 0; i < count; i++) {
                var p = centre.offsetRandom(random, 1.2f);
                var drift = flying ? ball.getDeltaMovement().scale(-.12) : p.subtract(centre).scale(.13);
                mc.level.addParticle(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, drift.x, drift.y + .09, drift.z);
            }
        }
    }

    public record View(Vec3 centre, double radius, double trail) {}

    /** Both the GeckoLib mesh and its volume use this exact position and scale. */
    public static View view(ExFlameEntity ball, float partial) {
        var mc = Minecraft.getInstance();
        var centre = ball.getPosition(partial).add(0, ExFlame.RADIUS, 0);
        var camera = mc.gameRenderer.getMainCamera();
        double distance = centre.distanceTo(camera.getPosition());
        if (distance * FlameProjection.PALM_RADIUS >= 1 || ball.getOwner() != mc.player || camera.isDetached()
                || camera.getEntity() != mc.player || ball.tickCount > 5)
            return new View(centre, ExFlame.RADIUS, 1);
        // Approximate the forward stroke in camera space even if the completion packet
        // reached the client before the last chanting frame.
        var hand = camera.getPosition().add(new Vec3(camera.getLookVector()).scale(1.0))
                .subtract(new Vec3(camera.getLeftVector()).scale(.35))
                .subtract(new Vec3(camera.getUpVector()).scale(.06));
        var projection = FlameProjection.at(distance);
        return new View(hand.lerp(centre, projection.worldWeight()), projection.radius(), projection.worldWeight());
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var caster : mc.level.players()) {
            if (!ClientChant.exFlame(caster) || caster.isInvisibleTo(mc.player)) continue;
            double progress = ClientChant.progress(caster, partial);
            if (progress <= 0) continue;
            double size = ExFlame.size(progress);
            if (size < .015) continue;
            boolean first = caster == camera.getEntity() && !camera.isDetached();
            var forward = caster.getViewVector(partial);
            Vec3 origin;
            double radius;
            if (first) {
                if (!FirstPersonCastEffects.localView()) continue;
                // The hand uses a different projection. Float the flame just above it, clear of the reticle.
                var right = Vec3.directionFromRotation(0, caster.getViewYRot(partial) + 90);
                origin = FirstPersonCastEffects.projectedWorldPalm(event, partial)
                        .add(forward.scale(.23 * size)).add(right.scale(.22 * size)).add(0, .10 * size, 0);
                radius = FlameProjection.PALM_RADIUS * size;
            } else {
                var hand = CastAnchor.hand(caster, partial, ClientChant.pose(caster, partial));
                var ready = caster.getEyePosition(partial).add(forward.scale(ExFlame.SPEED));
                origin = hand.add(0, .22, 0).lerp(ready, size);
                radius = ExFlame.RADIUS * size;
            }
            FireVolume.orb(mc, origin.subtract(eye), radius, progress * ClientChant.duration(caster),
                    caster.getId() & 255, Vec3.ZERO);
        }
        for (var entry : BALLS.entrySet()) {
            var ball = entry.getKey();
            if (ball.impactTime() < 0) {
                var view = view(ball, partial);
                FireVolume.orb(mc, view.centre().subtract(eye), view.radius(), ball.tickCount + partial,
                        ball.getId() & 255, ball.getDeltaMovement().normalize().scale(-view.trail()));
                continue;
            }
            double age = Math.max(0, mc.level.getGameTime() - ball.impactTime() + (double) partial);
            if (age >= ExFlame.PLUME_TICKS) continue;
            var centre = ball.getBoundingBox().getCenter();
            if (entry.getValue() == null) entry.setValue(profile(ball, centre));
            double opacity = 1 - CastingPose.smooth((age - 19) / (ExFlame.PLUME_TICKS - 19));
            FireVolume.plume(mc, centre.subtract(eye), ExFlame.AREA, age, ball.getId() & 255, entry.getValue(), opacity);
        }
    }

    // Measure the stationary impact once. A wall between the viewer and the impact cuts off the far side.
    private static float[] profile(ExFlameEntity ball, Vec3 centre) {
        float[] distances = new float[64];
        for (int i = 0; i < distances.length; i++) {
            double a = (i + .5) * 2 * Math.PI / distances.length;
            var end = centre.add(ExFlame.AREA * Math.cos(a), 0, ExFlame.AREA * Math.sin(a));
            var ray = new ClipContext(centre, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER, ball);
            distances[i] = (float) centre.distanceTo(ball.level().clip(ray).getLocation());
        }
        return distances;
    }
}
