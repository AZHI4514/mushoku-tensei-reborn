package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.WaterCannon;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.WaterCannonEntity;
import com.azhi.mushoku.registry.ModEntities;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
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
public final class ClientWaterCannon {
    private static final int SURF = 0x219ccf, LIGHT = 0x79e3ef, FOAM = 0xe5ffff;
    private static final Map<WaterCannonEntity, View> SHOTS = new LinkedHashMap<>();

    private ClientWaterCannon() {}

    private static final class View {
        Vec3 previous, current, nozzle;

        void sample(WaterCannonEntity shot) {
            previous = current;
            current = shot.tip();
            if (previous == null) previous = current;
        }
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.WATER_CANNON.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof WaterCannonEntity shot)
            SHOTS.put(shot, new View());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof WaterCannonEntity shot)
            SHOTS.remove(shot);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) SHOTS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        SHOTS.forEach((shot, view) -> view.sample(shot));
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        for (var player : mc.level.players()) {
            double p = ClientChant.waterCannonProgress(player, partial);
            if (p <= 0 || player.isSpectator() || player.isInvisibleTo(mc.player)) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            Vec3 axis = player.getViewVector(partial);
            Vec3 hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            Vec3 centre = hand.add(axis.scale(first ? .13 : .19));
            double age = p * ClientChant.duration(player);
            double squeeze = smooth((p - .70) / .28);
            double size = (first ? .104 : .26 * player.getScale()) * smooth(p * 4);
            double length = size * (.70 + squeeze);
            var offset = centre.subtract(eye);
            WaterJetMesh.draw(offset.subtract(axis.scale(length)), offset.add(axis.scale(length)),
                    size * (1 - .44 * squeeze), age, 1, true, first);
            gather(new WaterCanvas(camera, buffers.getBuffer(type)), centre, axis, size, age, squeeze);
            buffers.endBatch(type);
        }
        SHOTS.forEach((shot, view) -> {
            if (shot.level() != mc.level || shot.distanceToSqr(eye) > 96 * 96) return;
            if (view.current == null) view.sample(shot);
            boolean first = shot.getOwner() == mc.player && FirstPersonCastEffects.localView();
            if (view.nozzle == null) view.nozzle = first && shot.tickCount < 3
                    ? FirstPersonCastEffects.projectedWorldPalm(event, partial) : shot.position();
            // Lock both ends to the world. The camera, caster and victim can all move after release.
            Vec3 origin = first ? view.nozzle : shot.position();
            Vec3 tip = view.previous.lerp(view.current, partial);
            double after = shot.stopped() < 0 ? 0 : Math.max(0, mc.level.getGameTime() - shot.stopped() + partial);
            double retreat = smooth(after / 6);
            Vec3 tail = origin.lerp(tip, retreat);
            double age = shot.tickCount + (double) partial;
            WaterJetMesh.draw(tail.subtract(eye), tip.subtract(eye), WaterCannon.RADIUS * (1 - .66 * retreat),
                    age, 1 - retreat, false, first);
            var c = new WaterCanvas(camera, buffers.getBuffer(type));
            if (after > 0 && shot.normal().lengthSqr() > .5)
                splash(c, shot.tip(), shot.normal(), after);
            if (retreat < 1) spray(c, tail, tip, age, 1 - retreat);
            buffers.endBatch(type);
        });
    }

    private static Vec3 radial(Vec3 x, Vec3 y, double angle) {
        return x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
    }

    private static void gather(WaterCanvas c, Vec3 p, Vec3 axis, double size, double age, double squeeze) {
        Vec3 x = WaterJetMesh.cross(axis), y = axis.cross(x);
        for (int i = 0; i < 4; i++) {
            Vec3 last = p;
            for (int k = 1; k <= 18; ++k) {
                double t = k / 18.0;
                double a = i * Math.PI / 2 + age * .22 - t * 3.8;
                double r = size * (.48 + t * (1.6 - 1.23 * squeeze));
                Vec3 point = p.add(radial(x, y, a).scale(r)).add(axis.scale(size * (1 - 1.9 * t)));
                c.line(last, point, size * (.21 - .19 * t), k < 11 ? LIGHT : SURF, .78);
                if (k == 15 || k == 6) c.drop(point, size * .083, FOAM, .91);
                last = point;
            }
        }
    }

    private static void spray(WaterCanvas c, Vec3 tail, Vec3 tip, double age, double opacity) {
        double length = tail.distanceTo(tip);
        if (length < 1.2) return;
        Vec3 axis = tip.subtract(tail).normalize();
        Vec3 x = WaterJetMesh.cross(axis), y = axis.cross(x);
        for (int i = 0; i < 48; ++i) {
            double d = (age * (1.23 + .13 * Math.sin(i)) + i * 2.37) % 32;
            if (d < 1.55 || d >= length - .1) continue;
            Vec3 p = tail.add(axis.scale(d)).add(radial(x, y, i * 2.399 + age * .08).scale(.57 + .10 * Math.cos(i)));
            c.line(p, p.subtract(axis.scale(.18 + .1 * Math.cos(i))), .016, i % 3 == 0 ? FOAM : LIGHT, .8 * opacity);
        }
    }

    /** A crown opens in the contact plane, then its individual fingers break into falling drops. */
    private static void splash(WaterCanvas c, Vec3 point, Vec3 normal, double age) {
        Vec3 x = WaterJetMesh.cross(normal), y = normal.cross(x);
        double life = Math.clamp(age / WaterCannon.SPLASH_TICKS, 0, 1);
        double alpha = 1 - smooth((life - .48) / .52);
        Vec3 origin = point.add(normal.scale(.04));
        for (int i = 0; i < 32; ++i) {
            double angle = i * 2.39996;
            var side = radial(x, y, angle);
            double speed = 1.28 + .53 * Math.sin(i * 7.3);
            double reach = .29 + speed * (1 - Math.pow(1 - life, 3));
            double rebound = .22 + .68 * Math.pow(Math.cos(i * 4.1), 2);
            Vec3 last = null;
            for (int j = 0; j <= 7; ++j) {
                double u = 1 - (1 - j / 7.0) * (1 - life);
                double t = life * u;
                Vec3 next = origin.add(side.scale(reach * u))
                        .add(normal.scale(rebound * u * u * (1 + life))).add(0, -.98 * t * t, 0);
                if (last != null) c.line(last, next, (.12 - .094 * u) * alpha, j < 4 ? SURF : LIGHT, .84 * alpha);
                last = next;
            }
            c.drop(last, (.043 + .026 * Math.cos(i)) * alpha, FOAM, alpha);
            c.drop(last.add(side.scale(.16)), .026 * alpha, LIGHT, alpha);
        }
    }
}
