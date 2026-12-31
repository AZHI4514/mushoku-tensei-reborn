package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.AbsoluteZero;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.AbsoluteZeroBurst;
import com.azhi.mushoku.magic.runtime.FieldFreeze;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** A single-frame frost shock, followed by a short fade. No expanding field or lasting shell is drawn. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientAbsoluteZero {
    private static final int LIFE = 18;
    private record Flash(Vec3 centre, long born, List<Integer> targets, List<Vec3> frost) {}
    private static final Map<UUID, Flash> BURSTS = new LinkedHashMap<>();
    private ClientAbsoluteZero() {}

    @SubscribeEvent public static void receive(AbsoluteZeroBurst.Received event) {
        var level = Minecraft.getInstance().level;
        var burst = event.burst;
        if (level == null || !burst.dimension().equals(level.dimension().location())) return;
        long age = level.getGameTime() - burst.born();
        if (age >= AbsoluteZero.DURATION) return;
        // A late packet can outlive the flash and still needs to stop local movement.
        FieldFreeze.receiveClientDirect(burst.born() + AbsoluteZero.DURATION, burst.targets());
        if (age >= LIFE) return;
        var flash = BURSTS.get(burst.id());
        if (flash != null) {
            flash.targets().addAll(burst.targets());
            return;
        }
        BURSTS.put(burst.id(), new Flash(burst.centre(), burst.born(), new ArrayList<>(burst.targets()), frost(level, burst.centre())));
        int n = ClientWater.budget(28);
        for (int i = 0; i < n; i++) {
            double a = i * 2.399963;
            double r = .4 + (i % 7) * .19;
            level.addParticle(ParticleTypes.SNOWFLAKE, burst.centre().x + Math.cos(a) * r,
                    burst.centre().y + (i % 5) * .24, burst.centre().z + Math.sin(a) * r,
                    Math.cos(a) * .08, .03 + (i % 3) * .025, Math.sin(a) * .08);
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            BURSTS.clear();
            FieldFreeze.clearClient();
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        BURSTS.values().removeIf(burst -> level.getGameTime() - burst.born() >= LIFE);
        FieldFreeze.pruneClient(level.getGameTime());
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + partial;
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        for (var player : mc.level.players()) {
            double progress = ClientChant.absoluteZeroProgress(player, partial);
            if (progress <= 0 || player.isInvisibleTo(mc.player)) continue;
            boolean first = player == mc.player && FirstPersonCastEffects.localView();
            var hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            var up = player.getUpVector(partial);
            var side = player.getViewVector(partial).cross(up);
            double r = smooth(progress * 5) * (first ? .135 : .30 * player.getScale());
            IceMesh.chip(canvas, hand, r * .42, now * .065, .96);
            for (int i = 0; i < 6; i++) {
                double angle = i * Math.PI / 3 + now * .027;
                var axis = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                var tip = hand.add(axis.scale(r));
                IceCrystal.draw(canvas, tip, axis, r * .88, angle, .96);
                IceMesh.chip(canvas, hand.add(axis.scale(r * (1.7 - .5 * progress))), r * .12, angle + now * .1, .9);
            }
        }
        for (var burst : BURSTS.values()) {
            double age = now - burst.born();
            if (age < -1 || age >= LIFE) continue;
            double fade = smooth(Math.clamp((LIFE - age) / 7.0, 0, 1));
            Vec3 centre = burst.centre();
            if (centre.distanceToSqr(canvas.camera) > 80 * 80) continue;
            // Every plate and every target appears on the same frame, independent of range.
            for (int i = 0; i < burst.frost().size(); i++) {
                var root = burst.frost().get(i);
                double turn = i * 2.399963;
                var axis = new Vec3(Math.cos(turn) * .42, 1, Math.sin(turn) * .42).normalize();
                double h = .4 + (i % 7) * .18;
                IceCrystal.draw(canvas, root.add(axis.scale(h)), axis, h, turn, fade * .84);
                IceMesh.chip(canvas, root.add(0, .1 + .05 * age, 0), h * .11, turn + age * .15, fade * .78);
            }
            for (int id : burst.targets()) {
                Entity target = mc.level.getEntity(id);
                if (target == null || target.isInvisibleTo(mc.player)) continue;
                if (target == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
                drawTarget(canvas, target, fade, id);
            }
        }
        buffers.endBatch(type);
    }

    /** Sample visible surfaces once, only for drawing. No ray participates in target selection. */
    private static List<Vec3> frost(ClientLevel level, Vec3 centre) {
        int count = ClientWater.budget(128);
        var points = new ArrayList<Vec3>(count);
        for (int i = 0; i < count; i++) {
            double angle = i * 2.399963;
            double r = AbsoluteZero.RADIUS * Math.sqrt((i + .5) / count);
            var p = centre.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
            var hit = level.clip(new ClipContext(p.add(0, 1, 0), p.add(0, -4, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceToSqr(centre) <=
                    AbsoluteZero.RADIUS * AbsoluteZero.RADIUS) points.add(hit.getLocation());
        }
        return points;
    }

    private static void drawTarget(WaterCanvas c, Entity target, double fade, int seed) {
        var box = target.getBoundingBox();
        var root = box.getCenter().add(0, -.48 * box.getYsize(), 0);
        double radius = .55 * box.getXsize();
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + seed * .17;
            var radial = new Vec3(Math.cos(a), 0, Math.sin(a));
            var axis = radial.scale(.22 + (i % 3) * .08).add(0, 1, 0).normalize();
            double height = (.68 + .14 * (i % 4)) * box.getYsize();
            var tip = root.add(radial.scale(radius)).add(axis.scale(height));
            IceCrystal.draw(c, tip, axis, height, a, fade * .94);
        }
    }
}
