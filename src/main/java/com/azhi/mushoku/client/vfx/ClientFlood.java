package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.Flood;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.FloodFront;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** A breaking lip on top of the vanilla water mesh. No client-side prediction of flooded terrain. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientFlood {
    private static final List<FloodFront> FRONTS = new ArrayList<>();
    private static final int DEEP = 0x135682, SURF = 0x289fcb, LIGHT = 0x86daed, FOAM = 0xe5ffff;

    private ClientFlood() {}

    @SubscribeEvent public static void receive(FloodFront.Received event) {
        var level = Minecraft.getInstance().level;
        var front = event.front;
        if (level == null || !front.dimension().equals(level.dimension().location())
                || level.getGameTime() - front.born() >= Flood.FOAM_TICKS) return;
        FRONTS.add(front);
        int count = ClientWater.budget(front.tops().size() * 2);
        for (int i = 0; i < count; i++) {
            var pos = front.tops().get(i % front.tops().size());
            level.addParticle(ParticleTypes.SPLASH, pos.getX() + level.random.nextDouble(),
                    pos.getY() + .94, pos.getZ() + level.random.nextDouble(), 0, .3, 0);
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) FRONTS.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) FRONTS.removeIf(f -> level.getGameTime() - f.born() >= Flood.FOAM_TICKS);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.debugQuads();
        var canvas = new WaterCanvas(event.getCamera(), buffers.getBuffer(type));
        for (var p : mc.level.players()) {
            double progress = ClientChant.floodProgress(p, partial);
            if (progress <= 0 || p.isInvisibleTo(mc.player)) continue;
            boolean local = p == mc.player && FirstPersonCastEffects.localView();
            Vec3 hand = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(p, partial, ClientChant.pose(p, partial));
            gather(canvas, hand, progress, local ? .13 : .29 * p.getScale());
        }
        for (var front : FRONTS) {
            double age = mc.level.getGameTime() - front.born() + (double) partial;
            double angle = Math.toRadians(front.yaw());
            var dir = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
            var side = new Vec3(dir.z, 0, -dir.x);
            for (var pos : front.tops()) {
                if (!mc.level.hasChunkAt(pos) || !mc.level.getBlockState(pos.above()).isAir()) continue;
                Vec3 center = Vec3.atBottomCenterOf(pos).add(0, .89, 0);
                crest(canvas, center, dir, side, age);
            }
        }
        buffers.endBatch(type);
    }

    private static void gather(WaterCanvas c, Vec3 hand, double progress, double radius) {
        double scale = radius * smooth(progress * 4);
        for (int i = 0; i < 3; i++) {
            Vec3 last = hand;
            for (int j = 0; j <= 20; j++) {
                double t = j / 20.0;
                double a = progress * 19 + 2.094 * i - t * 4.3;
                double r = scale * (.22 + .76 * t);
                var point = hand.add(r * Math.cos(a), scale * (.4 - t * t + .22 * Math.sin(a)), r * Math.sin(a));
                if (j > 0) c.line(last, point, scale * (.11 - .085 * t), i == 0 ? LIGHT : SURF, .86 - .42 * t);
                if (j % 7 == 0) c.drop(point, scale * .075, FOAM, .94);
                last = point;
            }
        }
    }

    private static void crest(WaterCanvas c, Vec3 center, Vec3 dir, Vec3 side, double age) {
        double u = center.dot(side);
        double seed = center.dot(dir) * .19;
        double wave = Flood.crest(age, u, seed);
        if (wave <= 0) return;
        // Cross-section from the dark shoulder to a folded, foaming lip.
        Vec3 left = center.add(side.scale(-.56)).add(dir.scale(-.52));
        Vec3 right = left.add(side.scale(1.12));
        for (int i = 1; i <= 5; i++) {
            double t = i / 5.0;
            double reach = -.52 + t * 1.12 + .16 * wave * t * t;
            double h = wave * (.82 + .21 * Math.sin(u * 2.4 + seed)) * Math.sin(t * 2.13);
            var spine = center.add(dir.scale(reach)).add(0, h, 0);
            var a = spine.add(side.scale(-.56)).add(0, .13 * wave * Math.sin(u * 3 + age), 0);
            var b = spine.add(side.scale(.56)).add(0, .13 * wave * Math.sin(u * 3 + 3 + age), 0);
            int color = i == 5 ? FOAM : i == 4 ? LIGHT : i == 1 ? DEEP : SURF;
            c.quad(left, right, b, a, color, wave * .8);
            if (i == 4) c.line(a, b, .056 * wave, FOAM, wave);
            left = a;
            right = b;
        }
        for (int i = 0; i < 5; i++) {
            double k = i * 2.4 + u * 4.3 + seed;
            double t = Math.clamp((age - 1 + Math.cos(k)) / 7, 0, 1);
            var p = center.add(side.scale(.53 * Math.sin(k))).add(dir.scale(.3 + t * (.5 + .31 * Math.cos(k))))
                    .add(0, .34 + t * (3.5 + Math.sin(k)) - 4.5 * t * t, 0);
            c.drop(p, (.063 + .037 * Math.cos(k)) * wave, i % 2 == 0 ? FOAM : LIGHT, wave);
        }
    }
}
