package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.Chant;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.vfx.ParticleBudget;
import com.azhi.mushoku.magic.core.vfx.WaterShape;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.WaterBallEntity;
import com.azhi.mushoku.magic.runtime.vfx.WaterImpact;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

@EventBusSubscriber(modid=Mushoku.MOD_ID,value=Dist.CLIENT)
public final class ClientWater {
    private static final Map<UUID,ImpactPicture> pictures = new LinkedHashMap<>();
    private static final Map<UUID,Long> seen = new HashMap<>();
    private static final Map<WaterBallEntity,ArrayDeque<Vec3>> trails = new HashMap<>();
    private static int added, requested, clipped;
    private static WaterBallEntity preview;
    private static boolean previousLocalView;
    private ClientWater() {}

    static int live() { return pictures.values().stream().mapToInt(p -> p.drops.size()).sum(); }
    static int addedThisFrame() { return added; }

    /**
     * Shares 1h's per-frame particle budget with other effects (the cumulonimbus shockwave). Returns how many of the
     * requested vanilla particles may be created now and books them against this frame.
     */
    static int budget(int count) {
        int preferred = Math.max(0, com.azhi.mushoku.config.VfxPreferences.PARTICLES_PER_FRAME.get() - added);
        int accepted = ParticleBudget.available(Math.min(count, preferred), added, live(), false);
        requested += count;
        clipped += count - accepted;
        added += accepted;
        return accepted;
    }
    @SubscribeEvent public static void receive(WaterImpact.Received event) {
        var level = Minecraft.getInstance().level;
        var m = event.impact;
        if (level == null || !m.dimension().equals(level.dimension().location())) return;
        if (seen.putIfAbsent(m.id(),level.getGameTime()) != null) return;
        var picture = new ImpactPicture(level,m);
        pictures.put(m.id(),picture);
        int count = 12;
        int preferred = Math.max(0, com.azhi.mushoku.config.VfxPreferences.PARTICLES_PER_FRAME.get() - added);
        int accepted = ParticleBudget.available(Math.min(count,preferred),added,live(),true);
        requested += count;
        clipped += count-accepted;
        for (int i=0;i<accepted;i++) {
            picture.drops.add(picture.shape.velocity(i));
            added++;
        }
        CaptureFrame.impact(m.id());
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof WaterBallEntity ball)
            trails.put(ball, new ArrayDeque<>());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof WaterBallEntity ball) trails.remove(ball);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if (!e.getLevel().isClientSide()) return;
        pictures.clear(); seen.clear(); trails.clear();
        preview = null;
        added = requested = clipped = 0;
        CaptureFrame.clear();
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        long start = System.nanoTime();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = level.getGameTime() + (double)partial;
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var canvas = new WaterCanvas(event.getCamera(),buffers.getBuffer(type));
        int liveBeforeDraw = live();
        int activeSurfaces = 0;
        var entries = pictures.entrySet().iterator();
        while (entries.hasNext()) {
            var picture = entries.next().getValue();
            double age = picture.draw(canvas,level,now);
            if (picture.attached && age < WaterShape.LIFETIME) activeSurfaces++;
            CaptureFrame.rendered(picture.impact.id(),age);
            if (age>=WaterShape.LIFETIME && !CaptureFrame.awaiting(picture.impact.id())) entries.remove();
        }
        boolean local = FirstPersonCastEffects.localView();
        if (local != previousLocalView) trails.values().forEach(ArrayDeque::clear);
        previousLocalView = local;
        for (var player : level.players()) {
            double storm = ClientChant.stormProgress(player,partial);
            if (storm>=0) {
                // 豪雷积雨云 reuses the palm inflow; white-violet arcs crackle round the palm in the last 40 ticks.
                Vec3 palm = player==mc.player && local ? FirstPersonCastEffects.projectedWorldPalm(event,partial)
                        : CastAnchor.hand(player,partial,ClientChant.pose(player,partial));
                drawChant(canvas,palm,storm);
                double remaining = (1-storm) * ClientChant.duration(player);
                if (remaining <= 40) arcs(canvas,palm,level.getGameTime(),player.getId());
                continue;
            }
            double progress = ClientChant.waterProgress(player,partial);
            if (progress<0) continue;
            Vec3 palm = player==mc.player && local ? FirstPersonCastEffects.projectedWorldPalm(event,partial)
                    : CastAnchor.hand(player,partial,ClientChant.pose(player,partial));
            drawChant(canvas,palm,progress);
            double scale = WaterShape.formationScale(progress * Chant.DURATION_TICKS);
            if (scale > 0) {
                // Finish queued water vertices before switching the shared buffer to GeckoLib.
                buffers.endBatch(type);
                if (preview == null) preview = new WaterBallEntity(ModEntities.WATER_BALL.get(), level);
                preview.setPos(palm);
                preview.setDeltaMovement(player.getViewVector(partial));
                preview.tickCount = player.tickCount;
                PoseStack pose = new PoseStack();
                Vec3 relative = palm.subtract(event.getCamera().getPosition());
                pose.translate(relative.x, relative.y, relative.z);
                pose.scale((float)scale, (float)scale, (float)scale);
                mc.getEntityRenderDispatcher().getRenderer(preview).render(preview, 0, partial, pose, buffers,
                        LevelRenderer.getLightColor(level, player.blockPosition()));
                canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
            }
        }
        for (var entry : trails.entrySet()) {
            var ball = entry.getKey();
            if (!ball.isRemoved() && !seen.containsKey(ball.getUUID())) {
                Vec3 displayed = FirstPersonCastEffects.displayed(ball, partial);
                trail(canvas,entry.getValue(),displayed);
                if (entry.getValue().size() > 1) activeSurfaces++;
            }
        }
        buffers.endBatch(type);
        seen.values().removeIf(tick -> level.getGameTime()-tick>80);
        CaptureFrame.measure(added,requested,clipped,liveBeforeDraw,activeSurfaces,System.nanoTime()-start);
        added = requested = clipped = 0;
    }

    private static void drawChant(WaterCanvas c, Vec3 palm, double progress) {
        double elapsed = progress * Chant.DURATION_TICKS;
        for (int stream = 0; stream < WaterShape.streamCount(elapsed); stream++) {
            double phase = WaterShape.streamPhase(stream, elapsed);
            if (phase <= 0 || phase > 1) continue;
            var point = WaterShape.streamPoint(stream, phase);
            Vec3 head = palm.add(c.right.scale(point.x())).add(c.up.scale(point.y()));
            Vec3 previous = head;
            for (int i = 1; i <= 3; i++) {
                point = WaterShape.streamPoint(stream, phase - i * 0.07);
                Vec3 tail = palm.add(c.right.scale(point.x())).add(c.up.scale(point.y()));
                c.line(previous, tail, 0.004, WaterCanvas.WATER, 0.72);
                previous = tail;
            }
            c.drop(head, 0.008, WaterCanvas.EDGE, 0.82);
        }
    }

    private static void arcs(WaterCanvas c, Vec3 palm, long tick, int caster) {
        // A new set every two ticks; each arc lives at most two ticks and is at most 0.3 blocks long.
        var random = new java.util.SplittableRandom((tick / 2) * 0x9E3779B97F4A7C15L ^ caster);
        int count = 2 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, length = 0.12 + random.nextDouble() * 0.18;
            Vec3 dir = c.right.scale(Math.cos(angle)).add(c.up.scale(Math.sin(angle)));
            Vec3 from = palm.add(dir.scale(0.04));
            Vec3 kink = palm.add(dir.scale(length * 0.55)).add(c.right.scale((random.nextDouble() - 0.5) * 0.08))
                    .add(c.up.scale((random.nextDouble() - 0.5) * 0.08));
            Vec3 to = palm.add(dir.scale(length));
            c.line(from, kink, 0.012, ClientStorm.HALO, 0.55);
            c.line(kink, to, 0.012, ClientStorm.HALO, 0.55);
            c.line(from, kink, 0.004, ClientStorm.CORE, 0.95);
            c.line(kink, to, 0.004, ClientStorm.CORE, 0.95);
        }
    }

    private static void trail(WaterCanvas c, ArrayDeque<Vec3> path, Vec3 head) {
        if (path.isEmpty() || path.getFirst().distanceToSqr(head) > 1e-6) path.addFirst(head);
        // The cube has a 5.09117 model-unit edge; start the visible line at its back face.
        double rear = 5.09117 / 32;
        double along = -rear;
        Vec3 last = path.getFirst();
        var points = path.iterator();
        points.next();
        while (points.hasNext()) {
            Vec3 next = points.next();
            if (along >= WaterShape.TRAIL_LENGTH) {
                points.remove();
                continue;
            }
            double segment = last.distanceTo(next);
            for (int dash = 0; dash < WaterShape.TRAIL_DASHES; dash++) {
                double from = Math.max(along, WaterShape.dashStart(dash));
                double to = Math.min(along + segment, WaterShape.dashEnd(dash));
                if (from >= to) continue;
                c.line(last.lerp(next, (from - along) / segment), last.lerp(next, (to - along) / segment),
                        WaterShape.trailWidth(from), WaterCanvas.WATER, WaterShape.trailAlpha(from));
            }
            along += segment;
            last = next;
        }
    }
}
