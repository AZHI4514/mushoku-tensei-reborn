package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.FlamethrowerEntity;
import com.azhi.mushoku.registry.ModEntities;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;
import static com.azhi.mushoku.magic.core.fire.Flamethrower.*;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientFlamethrower {
    static final int COLUMNS = 41;
    private static final int ROWS = 17;
    private static final Map<FlamethrowerEntity, Front> SHOTS = new LinkedHashMap<>();
    private ClientFlamethrower() {}

    private static final class Front {
        final float[] depths = new float[COLUMNS * ROWS];
        int sampled = -1;

        // The launch point is fixed. Sample once on tracking, then refresh for moving cover.
        void sample(FlamethrowerEntity wave) {
            if (sampled >= 0 && wave.age() - sampled < 4) return;
            sampled = wave.age();
            var axes = wave.aim();
            for (int y = 0; y < ROWS; y++) {
                double rise = RISE * (2.0 * y / (ROWS - 1) - 1);
                for (int x = 0; x < COLUMNS; x++) {
                    double theta = HALF_ANGLE * (2.0 * x / (COLUMNS - 1) - 1);
                    var end = wave.position().add(axes.ray(theta, rise).scale(RANGE));
                    depths[y * COLUMNS + x] = (float) Math.min(RANGE, wave.obstruction(end));
                }
            }
        }
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FLAMETHROWER.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof FlamethrowerEntity wave)
            SHOTS.put(wave, new Front());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof FlamethrowerEntity wave) SHOTS.remove(wave);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) SHOTS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        var random = mc.level.random;
        SHOTS.forEach((wave, front) -> {
            if (wave.level() != mc.level || wave.age() < 2 || wave.age() > FLIGHT
                    || wave.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 48 * 48) return;
            var axes = wave.aim();
            double r = distance(wave.age());
            int count = ClientWater.budget(5);
            for (int i = 0; i < count; i++) {
                var ray = axes.ray((2 * random.nextDouble() - 1) * HALF_ANGLE, (.9 * random.nextDouble()) * RISE);
                var point = wave.position().add(ray.scale(r));
                double wall = wave.obstruction(point);
                if (wall < distance(wave.age() - 1)) continue;
                boolean impact = wall <= r;
                if (impact) point = wave.position().add(ray.scale(Math.max(0, wall - .1)));
                var v = ray.scale(impact ? -.12 : .025).offsetRandom(random, .06f);
                mc.level.addParticle(impact ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,
                        point.x, point.y, point.z, v.x, v.y + .055, v.z);
            }
        });
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var caster : mc.level.players()) {
            if (!ClientChant.flamethrower(caster) || caster.isSpectator() || caster.isInvisibleTo(mc.player)) continue;
            double p = ClientChant.progress(caster, partial);
            double size = smooth((p - .30) / .57) * (1 - .18 * smooth((p - .88) / .12));
            boolean first = caster == camera.getEntity() && !camera.isDetached();
            if (size < .02 || first && !FirstPersonCastEffects.localView()) continue;
            var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(caster, partial, ClientChant.pose(caster, partial));
            var point = hand.add(caster.getViewVector(partial).scale(size * (first ? .16 : .34)))
                    .add(0, size * (first ? .08 : .18), 0);
            FireVolume.orb(mc, point.subtract(eye), size * (first ? .115 : .42),
                    p * ClientChant.duration(caster), caster.getId() & 255, Vec3.ZERO);
        }
        SHOTS.forEach((wave, front) -> {
            if (wave.level() != mc.level || wave.age() == 0 || wave.distanceToSqr(eye) > 80 * 80) return;
            double age = wave.age() + partial;
            double opacity = 1 - smooth((age - FLIGHT) / FADE);
            if (opacity <= 0) return;
            front.sample(wave);
            boolean first = wave.getOwner() == camera.getEntity() && !camera.isDetached();
            FireVolume.fan(mc, wave.position().subtract(eye), age, wave.getId() & 255, front.depths,
                    opacity, wave.aim(), first);
        });
    }
}
