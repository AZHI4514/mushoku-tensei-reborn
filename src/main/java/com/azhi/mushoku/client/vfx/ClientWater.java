package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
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
    private static boolean previousLocalView;
    private ClientWater() {}

    static int live() { return pictures.values().stream().mapToInt(p -> p.drops.size()).sum(); }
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
            double progress = ClientChant.progress(player,partial);
            if (progress<0) continue;
            Vec3 palm = player==mc.player && local ? FirstPersonCastEffects.projectedWorldPalm(event,partial)
                    : CastAnchor.hand(player,partial,ClientChant.weight(player,partial));
            drawChant(canvas,palm,progress);
        }
        for (var entry : trails.entrySet()) {
            var ball = entry.getKey();
            if (!ball.isRemoved() && !seen.containsKey(ball.getUUID())) {
                Vec3 displayed = ball.tickCount==0 ? ball.position() : ball.getPosition(partial);
                trail(canvas,entry.getValue(),displayed.add(FirstPersonCastEffects.offset(ball)));
                if (entry.getValue().size() > 1) activeSurfaces++;
            }
        }
        buffers.endBatch(type);
        seen.values().removeIf(tick -> level.getGameTime()-tick>80);
        CaptureFrame.measure(added,requested,clipped,liveBeforeDraw,activeSurfaces,System.nanoTime()-start);
        added = requested = clipped = 0;
    }

    private static void drawChant(WaterCanvas c, Vec3 palm, double progress) {
        double radius = WaterShape.chantRadius(progress);
        c.drop(palm,.016,WaterCanvas.EDGE,.9);
        for (int arc=0; arc<3; arc++) {
            Vec3 previous=palm;
            for (int i=0; i<=6; i++) {
                double angle=progress*18 + arc*Math.TAU/3 + i*.18;
                double r=radius*(1-i*.11);
                Vec3 p=palm.add(c.right.scale(Math.cos(angle)*r)).add(c.up.scale(Math.sin(angle)*r));
                if (i>0) c.line(previous,p,.004,WaterCanvas.WATER,.8);
                previous=p;
            }
        }
    }

    private static void trail(WaterCanvas c, ArrayDeque<Vec3> path, Vec3 head) {
        if (path.isEmpty() || path.getFirst().distanceToSqr(head)>1e-6) path.addFirst(head);
        double length=0;
        Vec3 last=null;
        for (var it=path.iterator(); it.hasNext();) {
            Vec3 p=it.next();
            if (length>=WaterShape.TRAIL_LENGTH) { it.remove(); continue; }
            if (last!=null) {
                double segment=last.distanceTo(p);
                double used=Math.min(segment,WaterShape.TRAIL_LENGTH-length);
                Vec3 end=last.lerp(p,used/segment);
                c.line(last.lerp(end,.08),end,.037*(1-length/WaterShape.TRAIL_LENGTH),WaterCanvas.WATER,.65);
                length+=used;
            }
            last=p;
        }
    }
}
