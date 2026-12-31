package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.SonicBlast;
import com.azhi.mushoku.magic.runtime.SonicBlastEntity;
import com.azhi.mushoku.registry.ModEntities;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.particles.BlockParticleOption;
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

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientSonicBlast {
    private static final Map<SonicBlastEntity, Front> FRONTS = new LinkedHashMap<>();

    private ClientSonicBlast() {}

    @SubscribeEvent public static void renderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SONIC_BLAST.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof SonicBlastEntity wave)
            FRONTS.putIfAbsent(wave, new Front());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof SonicBlastEntity wave) {
            var front = FRONTS.remove(wave);
            if (front != null) front.cover.close();
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        FRONTS.values().forEach(front -> front.cover.close());
        FRONTS.clear();
    }

    private static final class Front {
        final SonicWaveRenderer.Cover cover = new SonicWaveRenderer.Cover();
        int debrisTick = -1;

        void debris(SonicBlastEntity wave, Vec3 axis, Vec3 side, Vec3 up) {
            if (debrisTick == wave.impactTick() || wave.material().isAir() || wave.age() - wave.impactTick() > 6) return;
            debrisTick = wave.impactTick();
            var material = new BlockParticleOption(ParticleTypes.BLOCK, wave.material());
            var impact = Vec3.atCenterOf(wave.impact()).subtract(axis.scale(.42));
            int count = ClientWater.budget(18);
            for (int i = 0; i < count; i++) {
                double angle = i * 2.399963;
                Vec3 dir = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 p = impact.add(dir.scale(.38));
                Vec3 velocity = dir.scale(.22 + .08 * (i % 4)).add(axis.scale(.15 - .13 * (i % 5)));
                wave.level().addParticle(i % 3 == 0 ? ParticleTypes.POOF : material,
                        p.x, p.y, p.z, velocity.x, velocity.y + .14, velocity.z);
            }
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        for (var wave : FRONTS.keySet()) {
            if (wave.level() != mc.level || wave.age() < 1
                    || wave.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 48 * 48) continue;
            Vec3 axis = wave.forward(), right = SonicWaveRenderer.right(axis), up = right.cross(axis);
            double distance = SonicBlast.distance(wave.age()), radius = SonicBlast.radius(distance);
            FRONTS.get(wave).debris(wave, axis, right, up);
            if (wave.age() > SonicBlast.FLIGHT) continue;
            SonicWaveRenderer.trail(mc.level, wave.position().add(axis.scale(distance)), axis, radius,
                    wave.age(), p -> wave.clearTo(p, null));
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (!SonicWaveRenderer.ready(event)) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        FRONTS.forEach((wave, front) -> {
            if (wave.level() != mc.level || wave.age() < 1 || wave.distanceToSqr(eye) > 80 * 80) return;
            double age = wave.age() - 1 + partial;
            double distance = SonicBlast.distance(age);
            if (distance < .45) return;
            Vec3 axis = wave.forward();
            Vec3 center = wave.position().subtract(eye).add(axis.scale(distance));
            double opacity = 1 - smooth((age - SonicBlast.FLIGHT) / SonicBlast.FADE);
            double step = SonicBlast.distance(wave.age());
            int mask = front.cover.sample(wave.age(), wave.position().add(axis.scale(step)), axis,
                    SonicBlast.radius(step), p -> wave.clearTo(p, null));
            SonicWaveRenderer.draw(mc, center, axis, SonicBlast.radius(distance), age, opacity,
                    wave.getOwner() == camera.getEntity() && !camera.isDetached(), mask);
        });
    }
}
