package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.SonicBlast;
import com.azhi.mushoku.magic.core.SonicBoom;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.runtime.SonicBoomEntity;
import com.azhi.mushoku.registry.ModEntities;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.BlockGetter;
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
public final class ClientSonicBoom {
    private static final Map<SonicBoomEntity, View> SHOTS = new LinkedHashMap<>();
    private ClientSonicBoom() {}

    private static Vec3 vec(Vector v) { return new Vec3(v.x(), v.y(), v.z()); }

    private static double radius(double distance) {
        return Math.min(SonicBoom.HALF_SPAN, SonicBlast.radius(distance));
    }

    // A 1x1 opening admits only the corresponding part of this parallel wave.
    // Stop just short of the impact plane so the shell remains visible on contact.
    private static boolean visible(SonicBoomEntity blade, Vec3 axis, Vec3 point) {
        var from = point.subtract(axis.scale(blade.distance()));
        var to = point.subtract(axis.scale(Math.min(.001, blade.distance())));
        return BlockGetter.traverseBlocks(from, to, blade.level(), (level, pos) ->
                !level.hasChunkAt(pos) || level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)
                        ? Boolean.FALSE : null, level -> true);
    }

    // Interpolate between authoritative samples. A late observer only gets the last step.
    private static final class View {
        final SonicWaveRenderer.Cover cover = new SonicWaveRenderer.Cover();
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
        event.registerEntityRenderer(ModEntities.SONIC_BOOM.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof SonicBoomEntity blade)
            SHOTS.putIfAbsent(blade, new View());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof SonicBoomEntity blade) {
            var view = SHOTS.remove(blade);
            if (view != null) view.cover.close();
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        SHOTS.values().forEach(view -> view.cover.close());
        SHOTS.clear();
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
            var axis = vec(edge.forward());
            if (view.distance > 0) {
                SonicWaveRenderer.trail(mc.level, view.to, axis, radius(view.distance), view.distance / SonicBoom.SPEED,
                        p -> visible(blade, axis, p));
            }
            for (int bits = blade.cuts(); bits != 0; bits &= bits - 1) {
                double u = Integer.numberOfTrailingZeros(bits) * 2.0 / FlameSlice.SECTIONS - 1;
                var at = blade.position().add(vec(edge.offset(u)).scale(Math.min(1, blade.distance() / SonicBoom.SPEED)));
                int count = ClientWater.budget(7);
                for (int i = 0; i < count; i++) {
                    var drift = axis.scale(.13).offsetRandom(random, .34f);
                    mc.level.addParticle(i == 0 ? ParticleTypes.GUST : ParticleTypes.CLOUD,
                            at.x, at.y, at.z, drift.x, drift.y, drift.z);
                }
            }
        });
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (!SonicWaveRenderer.ready(event)) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        SHOTS.forEach((blade, view) -> {
            if (blade.level() != mc.level || blade.distanceToSqr(eye) > 80 * 80) return;
            if (view.to == null) view.sample(blade);
            double distance = view.previous + (view.distance - view.previous) * partial;
            if (distance < .45) return;
            var center = view.from.lerp(view.to, partial).subtract(eye);
            var axis = vec(blade.edge().forward());
            double stopped = blade.stopped() < 0 ? 0 : Math.max(0, mc.level.getGameTime() - blade.stopped() + partial);
            double opacity = 1 - smooth(stopped / SonicBoom.FADE_TICKS);
            int mask = view.cover.sample(view.distance, view.to, axis, radius(view.distance),
                    p -> visible(blade, axis, p));
            SonicWaveRenderer.draw(mc, center, axis, radius(distance), distance / SonicBoom.SPEED + stopped, opacity,
                    blade.getOwner() == camera.getEntity() && !camera.isDetached(), mask);
        });
    }
}
