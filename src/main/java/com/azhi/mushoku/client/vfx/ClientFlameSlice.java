package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.FlameSliceEntity;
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

import static com.azhi.mushoku.client.vfx.SliceMesh.vec;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientFlameSlice {
    private static final Map<FlameSliceEntity, View> SHOTS = new LinkedHashMap<>();
    private ClientFlameSlice() {}

    // Interpolate between authoritative samples. A late observer only gets the last step.
    private static final class View {
        Vec3 from, to;
        double previous, distance;

        void sample(FlameSliceEntity blade) {
            from = to;
            previous = distance;
            to = blade.position();
            distance = blade.distance();
            if (from == null) {
                previous = Math.max(0, distance - FlameSlice.SPEED);
                from = to.subtract(vec(blade.edge().forward()).scale(distance - previous));
            }
        }
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        // The palm and all tracked edges use the same depth-tested pass after weather.
        event.registerEntityRenderer(ModEntities.FLAME_SLICE.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof FlameSliceEntity blade)
            SHOTS.put(blade, new View());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof FlameSliceEntity blade && event.getLevel().isClientSide()) SHOTS.remove(blade);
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
            for (int bits = blade.sparks(); bits != 0; bits &= bits - 1) {
                double u = Integer.numberOfTrailingZeros(bits) * 2.0 / FlameSlice.SECTIONS - 1;
                var point = blade.position().add(vec(edge.offset(u)).scale(FlameSlice.opening(blade.distance())));
                int count = ClientWater.budget(6);
                for (int i = 0; i < count; i++) {
                    var v = vec(edge.forward()).scale(-.11).offsetRandom(random, .32f);
                    mc.level.addParticle(ParticleTypes.FLAME, point.x, point.y, point.z, v.x, v.y + .11, v.z);
                }
            }
            if (blade.stopped() >= 0) return;
            int count = ClientWater.budget(3);
            for (int i = 0; i < count; i++) {
                var point = blade.position().add(vec(edge.offset(random.nextDouble() * 2 - 1)));
                var v = vec(edge.forward()).scale(-.07).offsetRandom(random, .09f);
                mc.level.addParticle(ParticleTypes.SMALL_FLAME, point.x, point.y, point.z, v.x, v.y + .04, v.z);
            }
        });
    }

    private static double palmSize(boolean first, double swing) {
        return (first ? .113 : .31) * (1 + .55 * swing);
    }

    private static Vec3 palm(RenderLevelStageEvent event, Player player, float partial, boolean first) {
        return first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var caster : mc.level.players()) {
            if (!ClientChant.flameSlice(caster) || caster.isSpectator() || caster.isInvisibleTo(mc.player)) continue;
            double p = ClientChant.progress(caster, partial);
            boolean first = caster == camera.getEntity() && !camera.isDetached();
            if (p <= .46 || (first && !FirstPersonCastEffects.localView())) continue;
            double heat = smooth((p - .46) / .22);
            double gather = FlameSlice.gather(p);
            double swing = smooth((p - .88) / .12);
            var axis = caster.getViewVector(partial);
            var point = palm(event, caster, partial, first).subtract(eye)
                    .add(axis.scale(first ? .12 : .16)).add(0, first ? .06 : .12, 0);
            double age = p * ClientChant.duration(caster);
            double radius = (first ? .084 : .20) * heat * (1 - .93 * swing);
            if (radius > .008) FireVolume.orb(mc, point, radius, age, caster.getId() & 255, Vec3.ZERO);
            var edge = FlameSliceEntity.edge(caster.getViewXRot(partial), caster.getViewYRot(partial));
            double size = palmSize(first, swing) * gather;
            SliceMesh.draw(point, edge, size, age, caster.getId(), gather, 0, .48);
        }
        SHOTS.forEach((blade, view) -> {
            if (blade.level() != mc.level || blade.distanceToSqr(eye) > 80 * 80) return;
            // Spawn can reach the renderer before the first client tick or position update.
            // The entity itself confirms success. A cancelled chant never enters this path.
            if (view.to == null) view.sample(blade);
            double distance = view.previous + (view.distance - view.previous) * partial;
            var centre = view.from.lerp(view.to, partial).subtract(eye);
            var edge = blade.edge();
            double size = FlameSlice.opening(distance);
            if (blade.stopped() < 0 && distance < 2.5 && blade.getOwner() instanceof Player caster) {
                boolean first = caster == mc.player && FirstPersonCastEffects.localView();
                double release = smooth(distance / 2.5);
                if (blade.distance() == 0)
                    edge = FlameSliceEntity.edge(caster.getViewXRot(partial), caster.getViewYRot(partial));
                var hand = palm(event, caster, partial, first).add(vec(edge.forward()).scale(first ? .12 : .16))
                        .add(0, first ? .06 : .12, 0);
                centre = centre.add(hand.subtract(caster.getEyePosition(partial)).scale(1 - release));
                double initial = palmSize(first, 1);
                size = initial + (1 - initial) * release;
            }
            double age = blade.stopped() < 0 ? 0 : Math.max(0, mc.level.getGameTime() - blade.stopped() + partial);
            double cooling = smooth(age / FlameSlice.FADE_TICKS);
            SliceMesh.draw(centre, edge, size, distance / FlameSlice.SPEED + age, blade.getId(),
                    1 - cooling, cooling, .36 + .64 * smooth(distance / 3));
        });
    }
}
