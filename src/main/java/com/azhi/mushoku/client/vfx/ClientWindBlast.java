package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.runtime.WindGust;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** A pressure curl behind the caster opens into long blue-white bands along the actual flight. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientWindBlast {
    private static final int LIFE = 18;
    private record Wake(WindGust gust, long start, int count) {}
    private static final List<Wake> WAKES = new ArrayList<>();

    private ClientWindBlast() {}

    @SubscribeEvent public static void receive(WindGust.Received event) {
        var level = Minecraft.getInstance().level;
        var gust = event.gust;
        if (level == null || !level.dimension().location().equals(gust.dimension())) return;
        long now = level.getGameTime();
        if (now - gust.tick() >= LIFE || level.getEntity(gust.caster()) == null) return;
        int bands = ClientWater.budget(14, true);
        if (bands > 0) WAKES.add(new Wake(gust, Math.min(now, gust.tick()), bands));
    }

    static int live() { return WAKES.stream().mapToInt(Wake::count).sum(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        WAKES.removeIf(w -> level == null || level.getGameTime() - w.start >= LIFE
                || level.getEntity(w.gust.caster()) == null);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) WAKES.clear();
    }

    // Orbital Laser hurricane.wgsl, hu_spin_int and hu_omega, compressed to one gust.
    // Integrate the piecewise linear speed so the angle stays continuous as it dies out.
    private static final double[] TIME = {0, 8, 26, 44, 50, 58, 64};
    private static final double[] SPIN = {.04, .15, 1, 1, .35, .08, 0};

    private static double phase(double t) {
        double integral = 0;
        for (int i = 0; i + 1 < TIME.length && TIME[i] < t; i++) {
            double span = TIME[i + 1] - TIME[i];
            double dt = Math.min(span, t - TIME[i]);
            double end = SPIN[i] + (SPIN[i + 1] - SPIN[i]) * dt / span;
            integral += .5 * dt * (SPIN[i] + end);
        }
        return integral * .16;
    }

    private static double omega(double r) {
        return r < 1 ? 1 : Math.pow(1 / r, .55) / r;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (WAKES.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        for (var wake : WAKES) {
            var gust = wake.gust;
            var caster = mc.level.getEntity(gust.caster());
            if (caster == null || !caster.isAlive() || caster.isSpectator() || caster.isInvisibleTo(mc.player)) continue;
            double age = mc.level.getGameTime() - wake.start + partial;
            if (age < 0 || age >= LIFE || eye.distanceToSqr(gust.centre()) > 64 * 64) continue;
            var axis = gust.axis();
            var side = SonicWaveRenderer.right(axis);
            var up = axis.cross(side);
            var origin = gust.centre().subtract(eye).subtract(axis.scale(.62));
            var body = caster.getPosition(partial).add(0, caster.getBbHeight() * .5, 0).subtract(eye);
            boolean first = caster == camera.getEntity() && !camera.isDetached();
            var stream = new Stream(buffers.getBuffer(StormRenderTypes.GLOW), origin, axis, side, up);
            stream.draw(age / LIFE, Math.clamp(body.subtract(origin).dot(axis), .6, 10), wake.count, first);
            if (first) stream.slipstream(age / LIFE, wake.count, caster.getEyePosition(partial).subtract(eye));
        }
        buffers.endBatch(StormRenderTypes.GLOW);
    }

    private record Stream(VertexConsumer out, Vec3 origin, Vec3 axis, Vec3 side, Vec3 up) {
        void draw(double t, double length, int count, boolean first) {
            double turn = phase(64 * t);
            double fade = 1 - smooth((t - .3) / .7);
            for (int i = 0; i < count; i++) {
                boolean curl = i < 4;
                double seed = i * 2.4;
                double radius = curl ? .32 + .78 * smooth(t * 2.4) + i * .18 : .42 + .26 * Math.sin(seed);
                double start = seed + turn * omega(radius);
                int steps = curl ? 24 : 14;
                Vec3 a = null, b = null;
                double last = 0;
                for (int n = 0; n <= steps; n++) {
                    double u = n / (double) steps;
                    double taper = Math.sin(Math.PI * u);
                    double angle = start + u * (curl ? 4.2 : 1.3) + .12 * Math.sin(seed + 7 * u - turn);
                    Vec3 radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                    double along = curl ? .45 * u - .28 * t : length * (u - .12 * t);
                    double r = radius * (curl ? .62 + .48 * u : 1.6 - .86 * u + t);
                    var centre = origin.add(axis.scale(along)).add(radial.scale(r));
                    Vec3 normal = curl ? radial : axis.cross(radial);
                    double width = (.012 + (i % 3 == 0 ? .14 : .061)) * taper * (1 - .48 * t);
                    var offset = normal.scale(width);
                    var left = centre.subtract(offset);
                    var right = centre.add(offset);
                    double alpha = fade * taper * (curl ? .69 : .51);
                    if (first) alpha *= smooth((centre.length() - .32) / .5);
                    if (n > 0) {
                        vertex(a, 0x68cadf, last * .34);
                        vertex(b, 0xe2fff8, last);
                        vertex(right, 0xe2fff8, alpha);
                        vertex(left, 0x68cadf, alpha * .34);
                    }
                    a = left;
                    b = right;
                    last = alpha;
                }
            }
        }

        // At eye level the main curl is behind the camera. Let its narrow leading
        // edges overtake the shoulders, leaving the centre of the view unobstructed.
        void slipstream(double t, int count, Vec3 eye) {
            if (t >= .5) return;
            for (int i = 0; i < count; i++) {
                double u = t * 2 - (i % 4) * .075;
                if (u <= 0 || u >= .76) continue;
                double angle = .6 * Math.sin(i * 2.4) + u * .38 + (i % 2) * Math.PI;
                var radial = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                var normal = axis.cross(radial);
                double a = Math.sin(u * Math.PI / .76);
                var tail = eye.add(radial.scale(.83)).add(axis.scale(.38 + u * .86));
                var head = eye.add(radial.scale(.91)).add(axis.scale(.71 + u * .96));
                var mid = tail.lerp(head, .41).add(normal.scale(.03 * a));
                vertex(tail, 0x72bfff, 0);
                vertex(mid.subtract(normal.scale(.021 * a)), 0x90deff, a * .38);
                vertex(head, 0xbafff3, 0);
                vertex(mid.add(normal.scale(.014 * a)), 0xe2fff8, a * .69);
            }
        }

        private void vertex(Vec3 p, int color, double alpha) {
            out.addVertex((float) p.x, (float) p.y, (float) p.z)
                    .setColor(color >> 16, color >> 8 & 255, color & 255, (int) (255 * alpha));
        }
    }
}
