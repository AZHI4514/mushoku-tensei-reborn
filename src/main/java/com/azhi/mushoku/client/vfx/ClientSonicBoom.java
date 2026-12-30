package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.SonicBoom;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.SonicBoomEntity;
import com.azhi.mushoku.registry.ModEntities;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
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

import static com.azhi.mushoku.client.vfx.WindBladeMesh.vec;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientSonicBoom {
    private static final Map<SonicBoomEntity, View> SHOTS = new LinkedHashMap<>();
    private ClientSonicBoom() {}

    // Interpolate between authoritative samples. A late observer only gets the last step.
    private static final class View {
        Vec3 from, to;
        double previous, distance;

        void sample(SonicBoomEntity blade) {
            from = to;
            previous = distance;
            to = blade.position();
            distance = blade.distance();
            if (from == null) {
                previous = Math.max(0, distance - SonicBoom.SPEED);
                from = to.subtract(vec(blade.edge().forward()).scale(distance - previous));
            }
        }
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        // The palm and all tracked edges use the same depth-tested pass after weather.
        event.registerEntityRenderer(ModEntities.SONIC_BOOM.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof SonicBoomEntity blade)
            SHOTS.put(blade, new View());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof SonicBoomEntity blade && event.getLevel().isClientSide()) SHOTS.remove(blade);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) SHOTS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        var random = mc.level.random;
        SHOTS.forEach((blade, view) -> {
            if (blade.level() != mc.level) return;
            view.sample(blade);
            if (blade.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 48 * 48) return;
            var edge = blade.edge();
            if (view.distance == view.previous && view.distance > 0) return;
            for (int bits = blade.cuts(); bits != 0; bits &= bits - 1) {
                double u = Integer.numberOfTrailingZeros(bits) * 2.0 / FlameSlice.SECTIONS - 1;
                var at = blade.position().add(vec(edge.offset(u)).scale(Math.min(1, blade.distance() / SonicBoom.SPEED)));
                int count = ClientWater.budget(7);
                for (int i = 0; i < count; i++) {
                    var drift = vec(edge.forward()).scale(.13).offsetRandom(random, .34f);
                    mc.level.addParticle(i == 0 ? ParticleTypes.GUST : ParticleTypes.CLOUD,
                            at.x, at.y, at.z, drift.x, drift.y, drift.z);
                }
            }
        });
    }

    private static Vec3 palm(RenderLevelStageEvent event, Player caster, float partial, boolean first) {
        var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                : CastAnchor.hand(caster, partial, ClientChant.pose(caster, partial));
        return hand.add(caster.getViewVector(partial).scale(first ? .14 : .21)).add(0, first ? .05 : .13, 0);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var caster : mc.level.players()) {
            if (!ClientChant.sonicBoom(caster) || caster.isSpectator() || caster.isInvisibleTo(mc.player)) continue;
            boolean first = caster == camera.getEntity() && !camera.isDetached();
            if ((first && !FirstPersonCastEffects.localView()) || caster.distanceToSqr(eye) > 48 * 48) continue;
            double p = ClientChant.progress(caster, partial);
            double age = p * ClientChant.duration(caster);
            var hand = palm(event, caster, partial, first).subtract(eye);
            double wind = smooth(p / .25);
            double gather = smooth((p - .52) / .35);
            double flash = smooth((p - .84) / .16);
            double size = (first ? .108 : .27) * (1 + .66 * flash);
            var edge = SonicBoom.edge(caster.getViewYRot(partial), caster.getViewXRot(partial));
            for (int i = 0; i < 2; i++) {
                double turn = age * .18 + i * Math.PI;
                double radius = size * (1 - gather);
                var spiral = hand.add(vec(edge.span()).scale(radius * Math.sin(turn)))
                        .add(vec(edge.normal()).scale(radius * Math.cos(turn)));
                WindBladeMesh.draw(spiral, edge, .54 * size, age, caster.getId() + i,
                        .57 * wind * (1 - gather), .23, .66);
            }
            WindBladeMesh.draw(hand, edge, size, age, caster.getId(), gather, 0, .48);
        }

        SHOTS.forEach((blade, view) -> {
            if (blade.level() != mc.level || blade.distanceToSqr(eye) > 80 * 80) return;
            if (view.to == null) view.sample(blade);
            double distance = view.previous + (view.distance - view.previous) * partial;
            var centre = view.from.lerp(view.to, partial).subtract(eye);
            var edge = blade.edge();
            double size = Math.min(1, distance / SonicBoom.SPEED);
            if (blade.stopped() < 0 && distance < SonicBoom.SPEED && blade.getOwner() instanceof Player caster) {
                boolean first = caster == camera.getEntity() && !camera.isDetached() && FirstPersonCastEffects.localView();
                if (blade.distance() == 0) {
                    // The entity spawn can precede its first aim metadata by a frame.
                    edge = SonicBoom.edge(caster.getViewYRot(partial), caster.getViewXRot(partial));
                }
                double release = smooth(size);
                var hand = palm(event, caster, partial, first);
                centre = centre.add(hand.subtract(caster.getEyePosition(partial)).scale(1 - release));
                size = (first ? .18 : .45) * (1 - release) + release;
            }
            double age = blade.stopped() < 0 ? 0 : Math.max(0, mc.level.getGameTime() - blade.stopped() + partial);
            double fade = smooth(age / SonicBoom.FADE_TICKS);
            WindBladeMesh.draw(centre, edge, size, distance / SonicBoom.SPEED + age, blade.getId(),
                    1 - fade, fade, .36 + .64 * smooth(distance / 3));
        });
    }
}
