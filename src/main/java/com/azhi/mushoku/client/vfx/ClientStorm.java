package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.BoltShape;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.magic.core.storm.StormWind;
import com.azhi.mushoku.magic.runtime.StormStrikes;
import com.azhi.mushoku.magic.runtime.StormView;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Cloud geometry follows the chant clock; Lightning adds a prelude and a confirmed finale impact. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientStorm {
    static final int CORE = 0xf4f2ff, HALO = 0xb9a8ff, SHOCK = 0xcdd6ff;
    static final int FULL_DETAIL = 2;
    private static final Map<UUID, View> views = new LinkedHashMap<>();
    private static final Map<UUID, View> remnants = new LinkedHashMap<>();
    private static double shade, fogRain;
    private static int volumePasses, weatherPasses, gustPasses, visibleBolts, peakCloud, peakWeather, peakGust, peakBolts;
    private static int peakHeightReads, peakParticles;
    private static long peakHeightNanos;
    private static long frameNanos, peakNanos, tickNanos, peakTickNanos;

    private ClientStorm() {}

    /** Client copy of one storm. Survives the entity's removal while its scorch marks are still fading. */
    static final class View {
        final UUID id;
        final StormSurface surface = new StormSurface();
        StormView state;
        final StormPlan plan;
        final double cx, cz, base, wall, top, ground;
        UUID lightning;
        Vec3 impact;
        BoltShape shape;
        boolean shocked;

        View(StormView snapshot) {
            id = snapshot.id();
            plan = new StormPlan(snapshot.seed(), snapshot.lightning() ? StormParams.LIGHTNING : StormParams.DEFAULT);
            cx = snapshot.foot().getX() + 0.5;
            cz = snapshot.foot().getZ() + 0.5;
            base = snapshot.base();
            wall = snapshot.wall();
            top = snapshot.top();
            ground = snapshot.foot().getY();
            state = snapshot;
        }

        void accept(StormStrikes batch) {
            if (batch.age() == plan.finale().tick() && batch.strikes().size() == 1) accept(batch.strikes().getFirst());
        }

        private void accept(StormStrikes.Strike strike) {
            if (lightning != null || strike.index() != 0 || !strike.foot().equals(state.foot())) return;
            lightning = strike.lightning();
            impact = Vec3.atBottomCenterOf(strike.foot());
        }

        double age(ClientLevel level, float partial) {
            return state.age(level.getGameTime(), partial);
        }
        double visibility(Vec3 camera) {
            return plan.visibility(Math.hypot(camera.x - cx, camera.z - cz));
        }
        double fade(double age) { return plan.retireFade(age, state.retiredAt()); }
        boolean landed(double age) { return impact != null && state.retiredAt() < 0 && age >= plan.finale().tick(); }
    }

    private record Pending(StormStrikes batch, long expires) {}
    private static final List<Pending> pending = new ArrayList<>();

    @SubscribeEvent public static void receive(StormStrikes.Received event) {
        var level = Minecraft.getInstance().level;
        var batch = event.batch;
        if (level == null || !level.dimension().location().equals(batch.dimension())) return;
        var view = views.get(batch.cloud());
        if (view != null) view.accept(batch);
        else pending.add(new Pending(batch, level.getGameTime() + 40));
    }

    // ---- Lifecycle ----

    @SubscribeEvent public static void receiveView(StormView.Received event) {
        var level = Minecraft.getInstance().level;
        var snapshot = event.view;
        if (level == null || !level.dimension().location().equals(snapshot.dimension())) return;
        var view = views.computeIfAbsent(snapshot.id(), id -> {
            var old = remnants.remove(id);
            return old == null ? new View(snapshot) : old;
        });
        view.state = snapshot;
        for (var strike : snapshot.strikes()) view.accept(strike);
        pending.removeIf(message -> {
            if (!message.batch().cloud().equals(view.id)) return false;
            view.accept(message.batch());
            return true;
        });
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            pending.clear();
            views.values().forEach(view -> view.surface.close());
            views.clear();
            remnants.clear();
            StormRenderTypes.releaseVolume();
            shade = fogRain = 0;
        }
    }

    // ---- Per-tick: the thunderclap impact and rain bed ----

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.isPaused()) return;
        long start = System.nanoTime();
        pending.removeIf(message -> level.getGameTime() >= message.expires());
        remnants.values().removeIf(v -> v.age(level, 0) >= v.plan.params().scorchEnd());
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        views.values().removeIf(view -> {
            if (level.getGameTime() < view.state.expiresAt() && view.visibility(cam) > 0) return false;
            view.shape = null;
            view.surface.close();
            if (view.impact != null) remnants.put(view.id, view);
            return true;
        });
        for (var view : views.values()) {
            double age = view.age(level, 0);
            if (age < 0) continue;
            var p = view.plan.params();
            if (!view.shocked && view.landed(age) && age < p.finale() + BoltShape.FINALE_HOLD) {
                view.shocked = true;
                impactEffects(level, view);
            }
            if (view.state.lightning() && (view.state.forming() || age >= 0 && age < p.finale())
                    && level.getGameTime() % 4 == 0 && view.visibility(cam) > 0.02) {
                lightningPreludeParticles(level, view, age);
            }
            double rain = view.plan.rain(age) * view.fade(age);
            if (rain > 0.3 && level.getGameTime() % 15 == 0 && Math.hypot(cam.x - view.cx, cam.z - view.cz) < p.radius()) {
                level.playLocalSound(cam.x, cam.y, cam.z, SoundEvents.WEATHER_RAIN, SoundSource.WEATHER,
                        (float) (0.35 * rain), 0.9f, false);
            }
        }
        tickNanos = System.nanoTime() - start;
        peakTickNanos = Math.max(peakTickNanos, tickNanos);
    }

    private static void lightningPreludeParticles(ClientLevel level, View view, double age) {
        double gather = view.state.forming()
                ? view.state.cloud(view.plan, level.getGameTime(), 0).spread()
                : 0.25 + 0.75 * view.plan.convergence(age);
        int count = ClientWater.budget(4);
        peakParticles = Math.max(peakParticles, count);
        var random = new SplittableRandom(view.state.seed() ^ level.getGameTime() * 0x9E3779B97F4A7C15L);
        double radius = 1.5 + 4.5 * gather;
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double y = view.base + (random.nextDouble() - 0.5) * Math.max(1, view.top - view.base) * 0.32;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, view.cx + Math.cos(angle) * radius, y,
                    view.cz + Math.sin(angle) * radius, (random.nextDouble() - 0.5) * 0.08,
                    0.04 + random.nextDouble() * 0.12, (random.nextDouble() - 0.5) * 0.08);
        }
    }

    private static void impactEffects(ClientLevel level, View view) {
        Vec3 impact = view.impact;
        int particles = ClientWater.budget(28);
        peakParticles = Math.max(peakParticles, particles);
        var random = new SplittableRandom(view.plan.finale().seed() ^ 0x5DEECE66DL);
        level.addParticle(ParticleTypes.FLASH, impact.x, impact.y + 0.8, impact.z, 0, 0, 0);
        for (int i = 0; i < particles; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, particles);
            double speed = 0.18 + random.nextDouble() * 0.35;
            level.addParticle(ParticleTypes.SMOKE, impact.x + Math.cos(angle) * 1.2, impact.y + 0.2,
                    impact.z + Math.sin(angle) * 1.2, Math.cos(angle) * speed, 0.08 + random.nextDouble() * 0.12,
                    Math.sin(angle) * speed);
        }
        if (view.state.lightning()) {
            int sparks = ClientWater.budget(40);
            for (int i = 0; i < sparks; i++) {
                double angle = Math.PI * 2 * i / Math.max(1, sparks);
                double speed = 0.25 + random.nextDouble() * 0.8;
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, impact.x, impact.y + 0.5 + random.nextDouble() * 1.5,
                        impact.z, Math.cos(angle) * speed, 0.18 + random.nextDouble() * 0.35, Math.sin(angle) * speed);
            }
            level.addParticle(ParticleTypes.EXPLOSION_EMITTER, impact.x, impact.y + 0.8, impact.z, 0, 0, 0);
        }
        level.playLocalSound(impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER,
                2.5f, 0.82f, false);
        level.playLocalSound(impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER,
                10.0f, 0.78f, false);
    }

    // ---- Viewport: darker, closer fog under the storm; the thunderclap's jolt ----

    @SubscribeEvent public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (shade <= 0) return;
        double keep = 1 - 0.65 * shade;
        event.setRed((float) Mth.lerp(shade * 0.4, event.getRed() * keep, 0.16));
        event.setGreen((float) Mth.lerp(shade * 0.4, event.getGreen() * keep, 0.20));
        event.setBlue((float) Mth.lerp(shade * 0.4, event.getBlue() * keep, 0.20));
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        if (fogRain <= 0 || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
        float far = event.getFarPlaneDistance();
        float target = Math.max(40, far * 0.45f);
        event.setFarPlaneDistance((float) Mth.lerp(fogRain, far, target));
        event.setNearPlaneDistance((float) Math.min(event.getNearPlaneDistance(), Mth.lerp(fogRain, event.getNearPlaneDistance(), target * 0.15)));
        event.setCanceled(true);
    }

    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles event) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Vec3 cam = event.getCamera().getPosition();
        double amplitude = 0;
        double elapsed = 0;
        for (var view : views.values()) {
            double age = view.age(level, (float) event.getPartialTick());
            if (!view.landed(age)) continue;
            double strength = view.plan.shake(age, cam.distanceTo(view.impact));
            if (strength <= amplitude) continue;
            amplitude = strength;
            elapsed = age - view.plan.finale().tick();
        }
        if (amplitude <= 0) return;
        event.setPitch((float) (event.getPitch() - amplitude * Math.cos(elapsed * 2.1)));
        event.setYaw((float) (event.getYaw() + amplitude * 0.55 * Math.sin(elapsed * 1.6)));
        event.setRoll((float) (event.getRoll() + amplitude * 0.35 * Math.sin(elapsed * 2.6)));
    }

    // ---- Rendering ----

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (views.isEmpty()) StormRenderTypes.releaseVolume();
        if (level == null || (views.isEmpty() && remnants.isEmpty())) {
            shade = fogRain = 0;
            return;
        }
        long start = System.nanoTime();
        volumePasses = weatherPasses = gustPasses = visibleBolts = 0;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        var nearest = views.values().stream()
                .sorted(Comparator.comparingDouble(v -> Math.hypot(cam.x - v.cx, cam.z - v.cz))).toList();
        double newShade = 0, newFlash = 0, newFogRain = 0;
        for (var view : nearest) {
            double age = view.age(level, partial);
            double fade = view.fade(age);
            double proximity = view.visibility(cam);
            var cloud = view.state.cloud(view.plan, level.getGameTime(), partial);
            newShade = Math.max(newShade, cloud.darkness() * proximity);
            double condensation = view.state.forming()
                    ? view.plan.formingRain(view.state.formationAge(level.getGameTime(), partial), view.state.chantTicks(),
                            view.state.cancelled() == StormView.UNSET ? 0 : level.getGameTime() - view.state.cancelled())
                    : view.plan.rain(age) * fade;
            newFogRain = Math.max(newFogRain, Math.max(condensation, cloud.windStrength() * (view.state.forming() ? 0.12 : 0))
                    * proximity * 0.75);
        }
        // Darken the world under the storm before the storm itself is drawn on top.
        if (newShade > 0.002) box(buffers.getBuffer(StormRenderTypes.SHADE), 0x000000, 0.55 * newShade);
        buffers.endBatch(StormRenderTypes.SHADE);

        for (var view : remnants.values()) scorch(buffers, level, view, view.age(level, partial), cam);
        for (int i = 0; i < nearest.size(); i++) {
            var view = nearest.get(i);
            double age = view.age(level, partial);
            boolean full = i < FULL_DETAIL;
            scorch(buffers, level, view, age, cam);
            double intensity = view.landed(age) ? BoltShape.intensity(view.plan.finale(), age) : 0;
            if (intensity > 0) newFlash = Math.max(newFlash, flashOf(view, age, cam) * intensity);
            var cloud = view.state.cloud(view.plan, level.getGameTime(), partial);
            double elapsed = level.getGameTime() - view.state.born() + (double) partial;
            var wind = StormWind.at(view.state.seed(), elapsed);
            // The column grows and recedes with the deck, even during an interrupted chant.
            // A forming storm gets a restrained condensation curtain and a few lifted blades before activation.
            double proximity = view.visibility(cam);
            double vapour = cloud.windStrength() * proximity;
            double visibility = view.fade(age) * proximity;
            boolean forming = view.state.forming();
            // Lightning compresses its deck into a visible cloud core during the final words.
            // Keep the full forming deck for the lead-in, then shrink the rendered volume instead
            // of drawing separate spiral lines that read as three disconnected curves.
            var renderCloud = cloud;
            if (view.state.lightning() && !forming && age >= view.plan.params().convergeEnd()) {
                double convergence = view.plan.convergence(age);
                double compact = 1.0 - 0.88 * convergence;
                renderCloud = new StormPlan.Cloud(cloud.spread() * compact, cloud.wallDrop() * compact,
                        cloud.opacity() * (0.78 + 0.22 * compact), cloud.darkness());
            }
            double cancelAge = view.state.cancelled() == StormView.UNSET ? 0
                    : level.getGameTime() - view.state.cancelled() + partial;
            double gust = (forming
                    ? 0.16 * cloud.windStrength() * (1 - 0.35 * Math.min(cancelAge / view.plan.params().cancelTicks(), 1))
                    : view.plan.gust(age) * visibility);
            double rain = (forming
                    ? view.plan.formingRain(view.state.formationAge(level.getGameTime(), partial), view.state.chantTicks(), cancelAge)
                    : view.plan.rain(age) * visibility);
            if (vapour > 0.002 || gust > 0.002 || rain > 0) view.surface.refresh(level, view, cam);
            StormRenderTypes.cloud(buffers, view, cam, intensity, full, renderCloud, elapsed, age, wind, vapour);
            volumePasses++;
            if (gust > 0.002) {
                StormRenderTypes.leaves(view, cam, gust, wind, forming);
                gustPasses++;
            }
            if (rain > 0) {
                StormRenderTypes.weather(view, cam, forming ? 0 : age, rain, wind);
                weatherPasses++;
            }
            if (view.state.lightning() && (forming || age < view.plan.finale().tick())) {
                double gather = forming ? cloud.spread() : 0.25 + 0.75 * view.plan.convergence(age);
                if (gather > 0.01) {
                    drawLightningPrelude(buffers.getBuffer(StormRenderTypes.GLOW), view, cam, elapsed, gather);
                    buffers.endBatch(StormRenderTypes.GLOW);
                }
            }
            if (!view.landed(age) || age >= view.plan.finale().tick() + 40) continue;
            if (intensity >= 0.02) drawFinale(buffers.getBuffer(StormRenderTypes.GLOW), view, intensity, cam);
            shockwave(buffers.getBuffer(StormRenderTypes.GLOW), level, view, age, cam);
            buffers.endBatch(StormRenderTypes.GLOW);
        }
        if (newFlash > 0.002) box(buffers.getBuffer(StormRenderTypes.FLASH), CORE, newFlash);
        buffers.endBatch(StormRenderTypes.FLASH);
        shade = newShade;
        fogRain = newFogRain;
        frameNanos = System.nanoTime() - start;
        peakCloud = Math.max(peakCloud, volumePasses);
        peakWeather = Math.max(peakWeather, weatherPasses);
        peakGust = Math.max(peakGust, gustPasses);
        peakBolts = Math.max(peakBolts, visibleBolts);
        peakNanos = Math.max(peakNanos, frameNanos);
    }

    /** Metrics for the capture report since the last reset. */
    public static String metrics() {
        return "storms=" + views.size() + " remnants=" + remnants.size() + " volumePassPeak=" + peakCloud + " weatherPassPeak=" + peakWeather
                + " gustPassPeak=" + peakGust
                + StormRenderTypes.volumeMetrics() + " boltPeak=" + peakBolts + " boltLast=" + visibleBolts
                + " heightReadsPeak=" + peakHeightReads + " heightMsPeak=" + peakHeightNanos / 1e6 + " shockParticlesPeak=" + peakParticles
                + " stormMsPeak=" + peakNanos / 1e6 + " stormMsLast=" + frameNanos / 1e6
                + " tickMsPeak=" + peakTickNanos / 1e6 + " tickMsLast=" + tickNanos / 1e6;
    }

    public static void resetMetrics() {
        peakCloud = peakWeather = peakGust = peakBolts = peakHeightReads = peakParticles = 0;
        peakNanos = peakTickNanos = peakHeightNanos = 0;
    }

    /** Age of the client storm with this entity id, or -1. */
    public static double age(UUID id, float partial) {
        var level = Minecraft.getInstance().level;
        var view = views.get(id);
        if (view == null) view = remnants.get(id);
        return level == null || view == null ? -1 : view.age(level, partial);
    }

    /** Match the vanilla entity UUID, including when a natural bolt lands on the same block. */
    static boolean owns(LightningBolt lightning) {
        for (var view : views.values()) if (lightning.getUUID().equals(view.lightning)) return true;
        for (var view : remnants.values()) if (lightning.getUUID().equals(view.lightning)) return true;
        for (var message : pending) for (var strike : message.batch().strikes())
            if (strike.lightning().equals(lightning.getUUID())) return true;
        return false;
    }

    @SubscribeEvent public static void suppressVanillaReplay(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof LightningBolt bolt && bolt.level().isClientSide() && owns(bolt)) {
            event.setCanceled(true);
        }
    }

    private static void box(VertexConsumer out, int rgb, double alpha) {
        float s = 1;
        float[][] faces = {
                {-s, -s, -s, s, -s, -s, s, s, -s, -s, s, -s}, {-s, -s, s, -s, s, s, s, s, s, s, -s, s},
                {-s, -s, -s, -s, s, -s, -s, s, s, -s, -s, s}, {s, -s, -s, s, -s, s, s, s, s, s, s, -s},
                {-s, -s, -s, -s, -s, s, s, -s, s, s, -s, -s}, {-s, s, -s, s, s, -s, s, s, s, -s, s, s}};
        int a = (int) (Math.clamp(alpha, 0, 1) * 255);
        for (float[] f : faces)
            for (int i = 0; i < 12; i += 3) out.addVertex(f[i], f[i + 1], f[i + 2]).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a);
    }

    private static void vertex(VertexConsumer out, Vec3 cam, double x, double y, double z, int rgb, double alpha) {
        out.addVertex((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z))
                .setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (Math.clamp(alpha, 0, 1) * 255));
    }

    private static void vertex(VertexConsumer out, Vec3 cam, double x, double y, double z, double u, double v, int rgb, double alpha) {
        out.addVertex((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).setUv((float) u, (float) v)
                .setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (Math.clamp(alpha, 0, 1) * 255));
    }

    private static void scorch(MultiBufferSource.BufferSource buffers, ClientLevel level, View view, double age, Vec3 cam) {
        if (!view.landed(age)) return;
        double alpha = view.plan.scorch(age - view.plan.finale().tick(), age) * 0.9;
        if (alpha <= 0.01 || !level.hasChunkAt(BlockPos.containing(view.impact))) return;
        var type = StormRenderTypes.SHEET.apply(StormRenderTypes.SCORCH_TEXTURE);
        var out = buffers.getBuffer(type);
        double half = 3.5;
        double left = view.impact.x - half, right = view.impact.x + half;
        double near = view.impact.z - half, far = view.impact.z + half, height = view.impact.y + 0.025;
        vertex(out, cam, left, height, near, 0, 0, 0xffffff, alpha);
        vertex(out, cam, left, height, far, 0, 1, 0xffffff, alpha);
        vertex(out, cam, right, height, far, 1, 1, 0xffffff, alpha);
        vertex(out, cam, right, height, near, 1, 0, 0xffffff, alpha);
        buffers.endBatch(type);
    }

    private static double flashOf(View view, double age, Vec3 cam) {
        double since = age - view.plan.finale().tick();
        if (since >= 12) return 0;
        double near = 1 - StormPlanCurves.smooth((cam.distanceTo(view.impact) - 16) / 144);
        double peak = since < 2 ? 0.6 : 0.32;
        return peak * near * (1 - StormPlanCurves.smooth((since - 8) / 4));
    }

    private static void drawFinale(VertexConsumer out, View view, double intensity, Vec3 cam) {
        var bolt = view.plan.finale();
        if (view.shape == null) {
            double[] root = {view.cx, view.wall, view.cz};
            double[] foot = {view.impact.x, view.impact.y, view.impact.z};
            view.shape = BoltShape.of(root, foot, bolt.seed(), 7);
        }
        visibleBolts++;
        double width = bolt.kind().strength;
        channel(out, cam, view.shape.main(), width, intensity, false);
        for (var fork : view.shape.forks()) channel(out, cam, fork.points(), width * 0.55, intensity * 0.65, true);
        groundFlash(out, cam, view.shape.main().getLast(), 3.5 * width, 0.55 * intensity);
    }

    /** Low-frequency wind funnels and a compacting cloud core unique to Lightning. */
    private static void drawLightningPrelude(VertexConsumer out, View view, Vec3 cam,
                                             double elapsed, double gather) {
        double floor = view.ground + 0.25;
        double ceiling = Math.max(floor + 4, view.wall);
        double height = ceiling - floor;
        double ballRadius = 2.0 + 5.0 * gather;
        for (int ring = 0; ring < 2; ring++) {
            var points = new ArrayList<double[]>();
            for (int i = 0; i <= 16; i++) {
                double angle = elapsed * 0.08 + i * Math.PI * 2 / 16 + ring * Math.PI;
                points.add(new double[] {view.cx + Math.cos(angle) * ballRadius,
                        view.base + Math.sin(angle) * ballRadius * 0.35,
                        view.cz + Math.sin(angle) * ballRadius});
            }
            channel(out, cam, points, 0.35 + 0.3 * gather, 0.18 * gather, false);
        }
    }

    /** Thin white-violet core in a wide bloom, as camera-facing ribbons. */
    private static void channel(VertexConsumer out, Vec3 cam, List<double[]> points, double width, double intensity, boolean taper) {
        for (int k = 0; k + 1 < points.size(); k++) {
            double t = taper ? 1 - k / (double) points.size() : 1;
            double[] a = points.get(k), b = points.get(k + 1);
            // Keep about a pixel of core and a few of halo at any distance.
            double far = Math.max(1, Math.sqrt((a[0] - cam.x) * (a[0] - cam.x) + (a[1] - cam.y) * (a[1] - cam.y) + (a[2] - cam.z) * (a[2] - cam.z)) / 35);
            ribbon(out, cam, a, b, 1.6 * width * far, HALO, 0.5 * intensity * t, true);
            ribbon(out, cam, a, b, 0.16 * width * far, CORE, 1.0 * intensity * t, false);
        }
    }

    private static void ribbon(VertexConsumer out, Vec3 cam, double[] a, double[] b, double width, int rgb, double alpha, boolean soft) {
        // side = (b - a) x (cam - a), normalised to half the width
        double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        double vx = cam.x - a[0], vy = cam.y - a[1], vz = cam.z - a[2];
        double sx = uy * vz - uz * vy, sy = uz * vx - ux * vz, sz = ux * vy - uy * vx;
        double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (len < 1e-9) return;
        double k = width / 2 / len;
        sx *= k;
        sy *= k;
        sz *= k;
        if (!soft) {
            vertex(out, cam, a[0] - sx, a[1] - sy, a[2] - sz, rgb, alpha);
            vertex(out, cam, b[0] - sx, b[1] - sy, b[2] - sz, rgb, alpha);
            vertex(out, cam, b[0] + sx, b[1] + sy, b[2] + sz, rgb, alpha);
            vertex(out, cam, a[0] + sx, a[1] + sy, a[2] + sz, rgb, alpha);
            return;
        }
        // Two halves fading from the centre line to nothing at the edges, so wide glows have no box outline.
        for (int sign = -1; sign <= 1; sign += 2) {
            vertex(out, cam, a[0], a[1], a[2], rgb, alpha);
            vertex(out, cam, b[0], b[1], b[2], rgb, alpha);
            vertex(out, cam, b[0] + sign * sx, b[1] + sign * sy, b[2] + sign * sz, rgb, 0);
            vertex(out, cam, a[0] + sign * sx, a[1] + sign * sy, a[2] + sign * sz, rgb, 0);
        }
    }

    /** A soft disc of light on the ground round a bolt's foot: bright centre, edges fading to nothing. */
    private static void groundFlash(VertexConsumer out, Vec3 cam, double[] foot, double radius, double alpha) {
        int n = 12;
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
            double y = foot[1] + 0.06;
            vertex(out, cam, foot[0], y, foot[2], CORE, alpha);
            vertex(out, cam, foot[0], y, foot[2], CORE, alpha);
            vertex(out, cam, foot[0] + Math.cos(a1) * radius, y, foot[2] + Math.sin(a1) * radius, HALO, 0);
            vertex(out, cam, foot[0] + Math.cos(a0) * radius, y, foot[2] + Math.sin(a0) * radius, HALO, 0);
        }
    }

    /** The finale's impact ring running out over the ground. */
    private static void shockwave(VertexConsumer out, ClientLevel level, View view, double age, Vec3 cam) {
        var p = view.plan.params();
        double since = age - p.finale();
        Vec3 impact = view.impact;
        double radius = 2 + since * 1.15, band = 2.5 + since * 0.05;
        double alpha = 0.55 * (1 - since / 40);
        int n = 64;
        long started = System.nanoTime();
        double first = ringHeight(level, impact, radius, 0, view.ground);
        double y0 = first;
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
            double y1 = k + 1 == n ? first : ringHeight(level, impact, radius, a1, view.ground);
            vertex(out, cam, impact.x + Math.cos(a0) * (radius - band), y0, impact.z + Math.sin(a0) * (radius - band), SHOCK, 0);
            vertex(out, cam, impact.x + Math.cos(a0) * radius, y0, impact.z + Math.sin(a0) * radius, SHOCK, alpha);
            vertex(out, cam, impact.x + Math.cos(a1) * radius, y1, impact.z + Math.sin(a1) * radius, SHOCK, alpha);
            vertex(out, cam, impact.x + Math.cos(a1) * (radius - band), y1, impact.z + Math.sin(a1) * (radius - band), SHOCK, 0);
            y0 = y1;
        }
        peakHeightReads = Math.max(peakHeightReads, n);
        peakHeightNanos = Math.max(peakHeightNanos, System.nanoTime() - started);
    }

    // Sample just the shockwave rim. Never paint the ground in scan lines.
    private static double ringHeight(ClientLevel level, Vec3 impact, double radius, double angle, double fallback) {
        int x = Mth.floor(impact.x + Math.cos(angle) * radius);
        int z = Mth.floor(impact.z + Math.sin(angle) * radius);
        return .08 + (level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : fallback);
    }

    /** Small helpers shared with the curves in core. */
    static final class StormPlanCurves {
        static double smooth(double x) {
            x = Math.clamp(x, 0, 1);
            return x * x * (3 - 2 * x);
        }
    }
}
