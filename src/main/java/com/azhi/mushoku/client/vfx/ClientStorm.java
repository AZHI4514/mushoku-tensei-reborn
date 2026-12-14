package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.Bolt;
import com.azhi.mushoku.magic.core.storm.BoltShape;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
import com.azhi.mushoku.magic.runtime.StormStrikes;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Cloud geometry follows the chant clock. Strikes and decals use only confirmed server impacts. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientStorm {
    static final int CORE = 0xf4f2ff, HALO = 0xb9a8ff, RAIN = 0xc6d6d4, WET = 0x152020, SHOCK = 0xcdd6ff;
    static final int MAX_RAIN = 64, FULL_DETAIL = 2;
    private static final int HEIGHT_ROWS_PER_TICK = 4;
    private static final Map<UUID, View> views = new LinkedHashMap<>();
    private static final Map<UUID, View> remnants = new LinkedHashMap<>();
    private static double shade, flash, fogRain;
    private static int volumePasses, rainStrips, visibleBolts, peakCloud, peakRain, peakBolts;
    private static int peakHeightReads, peakParticles;
    private static long peakHeightNanos;
    private static long frameNanos, peakNanos, tickNanos, peakTickNanos;

    private ClientStorm() {}

    /** Client copy of one storm. Survives the entity's removal while its scorch marks are still fading. */
    static final class View {
        final UUID id;
        CumulonimbusEntity entity;
        final StormPlan plan;
        final double cx, cz, base, wall, top, ground;
        long activated;
        int retiredAt;
        final Map<Bolt, BoltShape> shapes = new HashMap<>();
        final Map<Bolt, Vec3> feet = new HashMap<>();
        final Set<UUID> lightning = new HashSet<>();
        final Set<Bolt> shocked = new HashSet<>();
        int[] heights;
        int nextRow;
        long heightsAt = Long.MIN_VALUE;

        View(CumulonimbusEntity e) {
            id = e.getUUID();
            entity = e;
            plan = e.plan();
            cx = e.getX();
            cz = e.getZ();
            base = e.base();
            wall = e.wall();
            top = e.top();
            ground = e.ground();
            for (var strike : e.strikes()) accept(strike);
            retiredAt = e.retiredAt();
        }

        void accept(StormStrikes batch) {
            for (var strike : batch.strikes()) {
                if (strike.index() >= 0 && strike.index() < plan.bolts().size()
                        && plan.bolts().get(strike.index()).tick() == batch.age()) accept(strike);
            }
        }

        private void accept(StormStrikes.Strike strike) {
            if (strike.index() < 0 || strike.index() >= plan.bolts().size()) return;
            var bolt = plan.bolts().get(strike.index());
            if (feet.putIfAbsent(bolt, Vec3.atBottomCenterOf(strike.foot())) != null) return;
            lightning.add(strike.lightning());
            shapes.remove(bolt);
        }

        double age(ClientLevel level, float partial) {
            return entity == null ? level.getGameTime() - activated + (double) partial : entity.age(partial);
        }
        double fade(double age) { return plan.retireFade(age, retiredAt); }
        boolean struck(Bolt b) { return feet.containsKey(b); }
        boolean finaleLanded() { return struck(plan.bolts().getLast()); }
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

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof CumulonimbusEntity storm) track(storm);
    }

    /** Spawn data arrives in a packet after the entity joins the level, so storms are also picked up on the tick. */
    private static void track(CumulonimbusEntity storm) {
        if (storm.plan() == null || storm.isRemoved() || views.containsKey(storm.getUUID())) return;
        var old = remnants.remove(storm.getUUID());
        var view = new View(storm);
        if (old != null) {
            view.feet.putAll(old.feet);
            view.lightning.addAll(old.lightning);
            view.shocked.addAll(old.shocked);
        }
        pending.removeIf(message -> {
            if (!message.batch().cloud().equals(view.id)) return false;
            view.accept(message.batch());
            return true;
        });
        views.put(storm.getUUID(), view);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() || !(event.getEntity() instanceof CumulonimbusEntity storm)) return;
        var view = views.remove(storm.getUUID());
        if (view == null) return;
        view.retiredAt = storm.retiredAt();
        view.activated = storm.level().getGameTime() - storm.ageTicks();
        view.heights = null;
        view.shapes.clear();
        view.entity = null;
        if (!view.feet.isEmpty()) remnants.put(view.id, view);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            pending.clear();
            views.clear();
            remnants.clear();
            StormRenderTypes.releaseVolume();
            shade = flash = fogRain = 0;
        }
    }

    // ---- Per-tick: particles of the thunderclap and rain sound ----

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.isPaused()) return;
        long start = System.nanoTime();
        pending.removeIf(message -> level.getGameTime() >= message.expires());
        remnants.values().removeIf(v -> v.age(level, 0) >= v.plan.params().scorchEnd());
        for (var entity : level.entitiesForRendering()) if (entity instanceof CumulonimbusEntity storm) track(storm);
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        for (var view : views.values()) {
            if (view.entity != null) view.retiredAt = view.entity.retiredAt();
            double age = view.age(level, 0);
            if (age < 0) continue;
            var p = view.plan.params();
            for (var bolt : view.plan.bolts()) {
                if (bolt.kind() != Bolt.Kind.FINALE || age < bolt.tick() || age > bolt.tick() + 3 || !view.struck(bolt) || !view.shocked.add(bolt)) continue;
                Vec3 impact = view.feet.get(bolt);
                int accepted = ClientWater.budget(72);
                peakParticles = Math.max(peakParticles, accepted);
                var random = new SplittableRandom(view.plan.bolts().size() ^ bolt.seed());
                for (int i = 0; i < accepted; i++) {
                    double angle = Math.PI * 2 * i / Math.max(1, accepted);
                    double speed = 0.35 + random.nextDouble() * 0.4;
                    var type = i % 3 == 0 ? ParticleTypes.SPLASH : ParticleTypes.CLOUD;
                    level.addParticle(type, impact.x + Math.cos(angle) * 2.5, impact.y + 0.3, impact.z + Math.sin(angle) * 2.5,
                            Math.cos(angle) * speed, 0.05 + random.nextDouble() * 0.12, Math.sin(angle) * speed);
                }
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
        double t = 0;
        for (var view : views.values()) {
            var p = view.plan.params();
            double since = view.age(level, (float) event.getPartialTick()) - p.finale();
            if (!view.finaleLanded() || since < 0 || since > 20 || view.retiredAt >= 0) continue;
            double distance = Math.hypot(cam.x - view.cx, cam.z - view.cz);
            if (distance > 48) continue;
            // At most 0.6° at the centre: with 0.25 cycles a tick that is under 1° per tick, inside 1h's 8°/tick.
            amplitude = Math.max(amplitude, 0.6 * (1 - distance / 48) * (1 - since / 20));
            t = since;
        }
        if (amplitude <= 0) return;
        event.setPitch((float) (event.getPitch() + amplitude * Math.sin(t * Math.PI * 0.5)));
        event.setYaw((float) (event.getYaw() + amplitude * 0.7 * Math.sin(t * Math.PI * 0.5 + 1.3)));
        event.setRoll((float) (event.getRoll() + amplitude * 0.5 * Math.sin(t * Math.PI * 0.5 + 2.1)));
    }

    // ---- Rendering ----

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (views.isEmpty()) StormRenderTypes.releaseVolume();
        if (level == null || (views.isEmpty() && remnants.isEmpty())) {
            shade = flash = fogRain = 0;
            return;
        }
        long start = System.nanoTime();
        volumePasses = rainStrips = visibleBolts = 0;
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
            double proximity = 1 - StormPlanCurves.smooth((Math.hypot(cam.x - view.cx, cam.z - view.cz) - view.plan.params().radius())
                    / (view.plan.params().radius() * 1.2));
            newShade = Math.max(newShade, view.entity.cloud(partial).darkness() * proximity);
            newFogRain = Math.max(newFogRain, view.plan.rain(age) * fade * proximity * 0.75);
        }
        // Darken the world under the storm before the storm itself is drawn on top.
        if (newShade > 0.002) box(buffers.getBuffer(StormRenderTypes.SHADE), 0x000000, 0.55 * newShade);
        buffers.endBatch(StormRenderTypes.SHADE);

        for (var view : remnants.values()) scorch(buffers, level, view, view.age(level, partial), cam);
        for (int i = 0; i < nearest.size(); i++) {
            var view = nearest.get(i);
            double age = view.age(level, partial);
            boolean full = i < FULL_DETAIL;
            if (full) wetGround(buffers, level, view, age, cam);
            scorch(buffers, level, view, age, cam);
            var glows = new ArrayList<double[]>();
            if (age >= 0) {
                boltsAndGlows(view, age, glows);
                newFlash = Math.max(newFlash, flashOf(view, age, cam));
            }
            StormRenderTypes.cloud(buffers, view, partial, cam, glows, full);
            volumePasses++;
            if (age < 0) continue;
            if (full) rain(buffers.getBuffer(StormRenderTypes.SHEET.apply(StormRenderTypes.RAIN_TEXTURE)), level, view, age, cam);
            buffers.endBatch(StormRenderTypes.SHEET.apply(StormRenderTypes.RAIN_TEXTURE));
            // Channels last so the additive glow lies over the cloud and rain round it.
            drawBolts(buffers.getBuffer(StormRenderTypes.GLOW), level, view, age, cam, full);
            shockwave(buffers.getBuffer(StormRenderTypes.GLOW), level, view, age, cam);
            buffers.endBatch(StormRenderTypes.GLOW);
        }
        if (newFlash > 0.002) box(buffers.getBuffer(StormRenderTypes.FLASH), CORE, newFlash);
        buffers.endBatch(StormRenderTypes.FLASH);
        shade = newShade;
        flash = newFlash;
        fogRain = newFogRain;
        frameNanos = System.nanoTime() - start;
        peakCloud = Math.max(peakCloud, volumePasses);
        peakRain = Math.max(peakRain, rainStrips);
        peakBolts = Math.max(peakBolts, visibleBolts);
        peakNanos = Math.max(peakNanos, frameNanos);
    }

    /** Metrics for the capture report since the last reset. */
    public static String metrics() {
        return "storms=" + views.size() + " remnants=" + remnants.size() + " volumePassPeak=" + peakCloud + " rainStripPeak=" + peakRain
                + StormRenderTypes.volumeMetrics() + " boltPeak=" + peakBolts + " boltLast=" + visibleBolts
                + " heightReadsPeak=" + peakHeightReads + " heightMsPeak=" + peakHeightNanos / 1e6 + " shockParticlesPeak=" + peakParticles
                + " stormMsPeak=" + peakNanos / 1e6 + " stormMsLast=" + frameNanos / 1e6
                + " tickMsPeak=" + peakTickNanos / 1e6 + " tickMsLast=" + tickNanos / 1e6;
    }

    public static void resetMetrics() {
        peakCloud = peakRain = peakBolts = peakHeightReads = peakParticles = 0;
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
    static boolean owns(net.minecraft.world.entity.LightningBolt lightning) {
        for (var view : views.values()) if (view.lightning.contains(lightning.getUUID())) return true;
        for (var message : pending) for (var strike : message.batch().strikes())
            if (strike.lightning().equals(lightning.getUUID())) return true;
        return false;
    }

    // Refresh a few interleaved scan lines per tick. Unloaded columns stay invisible.
    private static int[] heights(ClientLevel level, View view) {
        long now = level.getGameTime();
        if (view.heightsAt == now) return view.heights;
        long start = System.nanoTime();
        int r = (int) view.plan.params().radius(), size = 2 * r + 1;
        if (view.heights == null) {
            view.heights = new int[size * size];
            java.util.Arrays.fill(view.heights, Integer.MIN_VALUE);
        }
        int ox = Mth.floor(view.cx), oz = Mth.floor(view.cz);
        int rows = view.nextRow < size ? HEIGHT_ROWS_PER_TICK : 1;
        for (int n = 0; n < rows; n++) {
            int row = (view.nextRow++ * 17) % size;
            for (int dx = -r; dx <= r; dx++) {
                int x = ox + dx, z = oz + row - r;
                view.heights[row * size + dx + r] = level.hasChunk(x >> 4, z >> 4)
                        ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : Integer.MIN_VALUE;
            }
        }
        view.heightsAt = now;
        peakHeightReads = Math.max(peakHeightReads, rows * size);
        peakHeightNanos = Math.max(peakHeightNanos, System.nanoTime() - start);
        return view.heights;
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

    // -- Rain curtains under the deck, denser towards the middle, plus a few round a camera standing under it. --

    private static void rain(VertexConsumer out, ClientLevel level, View view, double age, Vec3 cam) {
        double rain = view.plan.rain(age) * view.fade(age);
        if (rain < 0.02) return;
        var p = view.plan.params();
        int count = (int) Math.round((MAX_RAIN - 12) * rain);
        var random = new SplittableRandom(view.plan.bolts().getFirst().seed() ^ 0x7A1L);
        double scroll = age * 0.09;
        for (int i = 0; i < count; i++) {
            double r = p.radius() * 0.88 * random.nextDouble(), angle = random.nextDouble() * Math.PI * 2;
            double width = 6 + random.nextDouble() * 6;
            curtain(out, level, cam, view, view.cx + Math.cos(angle) * r, view.cz + Math.sin(angle) * r, width, scroll + i * 0.31, 0.45 * rain);
        }
        double inside = Math.hypot(cam.x - view.cx, cam.z - view.cz);
        if (inside < p.radius() * 0.9) {
            int cell = 7;
            int gx = Mth.floor(cam.x / cell), gz = Mth.floor(cam.z / cell);
            int near = 0;
            for (int dx = -2; dx <= 2 && near < 12; dx++)
                for (int dz = -2; dz <= 2 && near < 12; dz++) {
                    var cellRandom = new SplittableRandom((gx + dx) * 73856093L ^ (gz + dz) * 19349663L);
                    double x = (gx + dx + cellRandom.nextDouble()) * cell, z = (gz + dz + cellRandom.nextDouble()) * cell;
                    double d = Math.hypot(x - cam.x, z - cam.z);
                    if (d < 3 || d > 15 || Math.hypot(x - view.cx, z - view.cz) > p.radius() * 0.95) continue;
                    curtain(out, level, cam, view, x, z, 3 + cellRandom.nextDouble() * 3, scroll * 1.6 + near * 0.21, 0.4 * rain);
                    near++;
                }
        }
    }

    private static void curtain(VertexConsumer out, ClientLevel level, Vec3 cam, View view, double x, double z, double width, double v0, double alpha) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        double ground = level.hasChunk(bx >> 4, bz >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) : view.ground;
        double top = view.base - 0.5;
        if (top <= ground + 1) return;
        double fx = cam.z - z, fz = -(cam.x - x);
        double len = Math.max(1e-6, Math.hypot(fx, fz));
        fx = fx / len * width / 2;
        fz = fz / len * width / 2;
        double windX = 1.8, windZ = 0.9; // the curtain leans: its top is upwind of its foot
        double vTop = -v0, vBottom = vTop + (top - ground) / 22.0, u = width / 9.0;
        vertex(out, cam, x - fx, ground, z - fz, 0, vBottom, RAIN, alpha);
        vertex(out, cam, x + fx, ground, z + fz, u, vBottom, RAIN, alpha);
        vertex(out, cam, x + fx + windX, top, z + fz + windZ, u, vTop, RAIN, alpha * 0.1);
        vertex(out, cam, x - fx + windX, top, z - fz + windZ, 0, vTop, RAIN, alpha * 0.1);
        rainStrips++;
    }

    private static void wetGround(MultiBufferSource.BufferSource buffers, ClientLevel level, View view, double age, Vec3 cam) {
        double rain = view.plan.rain(age) * view.fade(age);
        if (rain < 0.02) return;
        var out = buffers.getBuffer(StormRenderTypes.WET);
        int r = (int) view.plan.params().radius();
        int size = 2 * r + 1;
        int[] h = heights(level, view);
        int ox = Mth.floor(view.cx), oz = Mth.floor(view.cz);
        for (int dz = -r; dz <= r; dz++) {
            int limit = (int) Math.sqrt(Math.max(0, r * r * 0.97 * 0.97 - dz * dz));
            if (limit == 0) continue;
            int solid = (int) Math.sqrt(Math.max(0, r * r * 0.75 * 0.75 - dz * dz));
            int chunkEnd = -limit - 1;
            for (int dx = -limit; dx <= limit; dx++) {
                if (dx > chunkEnd) {
                    chunkEnd = Math.min(limit, dx + 15 - ((ox + dx) & 15));
                    if (!level.hasChunk((ox + dx) >> 4, (oz + dz) >> 4)) {
                        dx = chunkEnd;
                        continue;
                    }
                }
                int y = h[(dz + r) * size + dx + r];
                if (y == Integer.MIN_VALUE) continue;
                double d = Math.sqrt(dx * dx + dz * dz) / r;
                double a = 0.24 * rain * (1 - StormPlanCurves.smooth((d - 0.75) / 0.22));
                double x0 = ox + dx, z0 = oz + dz, yy = y + 0.015;
                // Contiguous flat blocks in the uniformly wet interior share one quad.
                if (dx >= -solid) {
                    while (dx < solid && dx < chunkEnd && h[(dz + r) * size + dx + r + 1] == y) dx++;
                }
                double x1 = ox + dx + 1;
                vertex(out, cam, x0, yy, z0, WET, a);
                vertex(out, cam, x0, yy, z0 + 1, WET, a);
                vertex(out, cam, x1, yy, z0 + 1, WET, a);
                vertex(out, cam, x1, yy, z0, WET, a);
            }
        }
        buffers.endBatch(StormRenderTypes.WET);
    }

    private static void scorch(MultiBufferSource.BufferSource buffers, ClientLevel level, View view, double age, Vec3 cam) {
        var type = StormRenderTypes.SHEET.apply(StormRenderTypes.SCORCH_TEXTURE);
        var out = buffers.getBuffer(type);
        for (var bolt : view.plan.bolts()) {
            if (age < bolt.tick() || !view.struck(bolt)) continue;
            double alpha = view.plan.scorch(age - bolt.tick(), age) * 0.9;
            if (alpha <= 0.01) continue;
            Vec3 point = view.feet.get(bolt);
            if (!level.hasChunkAt(BlockPos.containing(point))) continue;
            double half = bolt.kind() == Bolt.Kind.FINALE ? 3.5 : 1.5;
            double x = point.x, z = point.z, yy = point.y + 0.025;
            vertex(out, cam, x - half, yy, z - half, 0, 0, 0xffffff, alpha);
            vertex(out, cam, x - half, yy, z + half, 0, 1, 0xffffff, alpha);
            vertex(out, cam, x + half, yy, z + half, 1, 1, 0xffffff, alpha);
            vertex(out, cam, x + half, yy, z - half, 1, 0, 0xffffff, alpha);
        }
        buffers.endBatch(type);
    }

    // -- Lightning --

    private static double[] root(View view, Bolt bolt) {
        var random = new SplittableRandom(bolt.seed() ^ 0x2C1L);
        if (bolt.kind() == Bolt.Kind.FINALE) return new double[] {view.cx, view.wall, view.cz};
        double pull = bolt.kind() == Bolt.Kind.CONVERGE ? 0.6 : 0.85;
        return new double[] {view.cx + bolt.dx() * pull + (random.nextDouble() - 0.5) * 6, view.base - 0.8,
                view.cz + bolt.dz() * pull + (random.nextDouble() - 0.5) * 6};
    }

    private static BoltShape shape(ClientLevel level, View view, Bolt bolt) {
        var shape = view.shapes.get(bolt);
        if (shape != null) return shape;
        double[] root = root(view, bolt);
        Vec3 point = view.feet.get(bolt);
        if (point == null) {
            // Keep the leader above the ground until the server confirms the safe landing column.
            point = bolt.kind() == Bolt.Kind.FINALE ? new Vec3(view.cx, Mth.lerp(0.65, view.wall, view.ground), view.cz)
                    : new Vec3(root[0], root[1] - 4, root[2]);
        }
        double[] foot = {point.x, point.y, point.z};
        if (bolt.kind() == Bolt.Kind.RING) {
            // The ring snaps into the thunderclap's channel: it leaves the main channel a third of the way down.
            var finale = view.plan.bolts().stream().filter(b -> b.kind() == Bolt.Kind.FINALE).findFirst().orElseThrow();
            var main = shape(level, view, finale).main();
            root = main.get(main.size() / 3);
        }
        int forks = bolt.kind() == Bolt.Kind.FINALE ? 5 : bolt.kind() == Bolt.Kind.RING ? 1 : 3 + (int) Math.floorMod(bolt.seed(), 3);
        shape = BoltShape.of(root, foot, bolt.seed(), forks);
        view.shapes.put(bolt, shape);
        return shape;
    }

    /** Collects the light the visible bolts and in-cloud flickers throw on the cloud this frame. */
    private static void boltsAndGlows(View view, double age, List<double[]> glows) {
        var p = view.plan.params();
        for (var bolt : view.plan.bolts()) {
            if (!view.struck(bolt) || age < bolt.tick() || age > bolt.tick() + BoltShape.lifetime(bolt)) continue;
            double i = BoltShape.intensity(bolt, age);
            double[] r = root(view, bolt);
            glows.add(new double[] {r[0], view.base, r[2], i * bolt.kind().strength});
        }
        if (view.plan.hush(age) || age < p.flurryStart() || age >= p.finale() || view.retiredAt >= 0) return;
        // Flickers inside the cloud between the bolts.
        int slot = (int) Math.floor(age / 9);
        var random = new SplittableRandom(slot * 0x9E3779B97F4A7C15L ^ view.id.getLeastSignificantBits());
        if (random.nextDouble() < 0.45) {
            double since = age - slot * 9 - random.nextDouble() * 4;
            if (since >= 0 && since < 3) {
                double r = p.radius() * 0.7 * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2;
                glows.add(new double[] {view.cx + Math.cos(a) * r, view.base + 6 + random.nextDouble() * 8, view.cz + Math.sin(a) * r,
                        0.55 * (1 - since / 3)});
            }
        }
    }

    private static double flashOf(View view, double age, Vec3 cam) {
        double flash = 0;
        for (var bolt : view.plan.bolts()) {
            double since = age - bolt.tick();
            boolean finale = bolt.kind() == Bolt.Kind.FINALE;
            if (!view.struck(bolt) || since < 0 || since >= (finale ? 12 : 3)) continue;
            double distance = cam.distanceTo(view.feet.get(bolt));
            double near = 1 - StormPlanCurves.smooth((distance - 16) / (finale ? 144 : 112));
            // 2c relaxes 1h's limits for this spell only: 0.5 a bolt for at most 3 ticks, 0.8 for the thunderclap's 12.
            double peak = finale ? (since < 2 ? 0.6 : 0.32) : 0.24 * bolt.kind().strength;
            double decay = finale ? (since < 8 ? 1 : 1 - (since - 8) / 4) : 1 - since / 3;
            flash = Math.max(flash, Math.min(finale ? 0.8 : 0.5, peak * near * decay * BoltShape.intensity(bolt, age)));
        }
        return flash;
    }

    private static void drawBolts(VertexConsumer out, ClientLevel level, View view, double age, Vec3 cam, boolean full) {
        var p = view.plan.params();
        for (var bolt : view.plan.bolts()) {
            if (!view.struck(bolt) && (view.retiredAt >= 0 || age >= bolt.tick() || bolt.kind() == Bolt.Kind.RING)) continue;
            boolean finale = bolt.kind() == Bolt.Kind.FINALE;
            double leaderFrom = finale ? p.convergeEnd() : bolt.tick() - BoltShape.LEADER;
            if (age < leaderFrom || age > bolt.tick() + BoltShape.lifetime(bolt)) continue;
            var shape = shape(level, view, bolt);
            double w = bolt.kind().strength;
            visibleBolts++;
            if (age < bolt.tick()) {
                // The stepped leader creeping down, faint; in the hush it is the thunderclap's slow leader.
                double fraction = finale ? (age - leaderFrom) / (bolt.tick() - leaderFrom) : BoltShape.leader(bolt, age);
                channel(out, cam, shape.main(), fraction, w * 0.45, 0.35, true);
                continue;
            }
            double i = BoltShape.intensity(bolt, age);
            if (i < 0.02) continue;
            channel(out, cam, shape.main(), 1, w, i, false);
            if (full || finale) for (var fork : shape.forks()) channel(out, cam, fork.points(), 1, w * 0.55, i * 0.65, true);
            var foot = shape.main().getLast();
            groundFlash(out, cam, foot, 3.5 * w, 0.55 * i);
        }
        spider(out, view, age, cam, full);
    }

    /** Thin white-violet core in a wide bloom, as camera-facing ribbons. */
    private static void channel(VertexConsumer out, Vec3 cam, List<double[]> points, double fraction, double width, double intensity, boolean taper) {
        int last = Math.max(1, (int) Math.round((points.size() - 1) * Math.clamp(fraction, 0, 1)));
        for (int k = 0; k < last; k++) {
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

    /** Spider lightning crawling along the cloud base during the waves. */
    private static void spider(VertexConsumer out, View view, double age, Vec3 cam, boolean full) {
        var p = view.plan.params();
        if (!full || age < p.flurryEnd() || age >= p.waveEnd() || view.retiredAt >= 0) return;
        int slot = (int) Math.floor(age / 14);
        var random = new SplittableRandom(slot * 0xBF58476D1CE4E5B9L ^ view.id.getMostSignificantBits());
        if (random.nextDouble() > 0.6) return;
        double since = age - slot * 14 - random.nextDouble() * 6;
        if (since < 0 || since > 5) return;
        double r = p.radius() * 0.6 * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2;
        double length = 14 + random.nextDouble() * 10, heading = random.nextDouble() * Math.PI * 2;
        double[] from = {view.cx + Math.cos(a) * r, view.base - 0.4, view.cz + Math.sin(a) * r};
        double[] to = {from[0] + Math.cos(heading) * length, view.base - 0.6, from[2] + Math.sin(heading) * length};
        var shape = BoltShape.of(from, to, random.nextLong(), 3);
        double i = 0.6 * (1 - since / 5);
        channel(out, cam, shape.main(), Math.min(1, since / 1.5 + 0.2), 0.5, i, false);
        for (var fork : shape.forks()) {
            var flat = fork.points().stream().map(q -> new double[] {q[0], view.base - 0.5, q[2]}).toList();
            channel(out, cam, flat, 1, 0.3, i * 0.6, true);
        }
    }

    /** The thunderclap's ring running out over the ground. */
    private static void shockwave(VertexConsumer out, ClientLevel level, View view, double age, Vec3 cam) {
        var p = view.plan.params();
        double since = age - p.finale();
        if (!view.finaleLanded() || since < 0 || since > 40 || view.retiredAt >= 0) return;
        Vec3 impact = view.feet.get(view.plan.bolts().getLast());
        double radius = 2 + since * 1.15, band = 2.5 + since * 0.05;
        double alpha = 0.55 * (1 - since / 40);
        int n = 64;
        int[] h = heights(level, view);
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
            double y0 = cached(h, view, impact.x - view.cx + Math.cos(a0) * radius, impact.z - view.cz + Math.sin(a0) * radius) + 0.08;
            double y1 = cached(h, view, impact.x - view.cx + Math.cos(a1) * radius, impact.z - view.cz + Math.sin(a1) * radius) + 0.08;
            vertex(out, cam, impact.x + Math.cos(a0) * (radius - band), y0, impact.z + Math.sin(a0) * (radius - band), SHOCK, 0);
            vertex(out, cam, impact.x + Math.cos(a0) * radius, y0, impact.z + Math.sin(a0) * radius, SHOCK, alpha);
            vertex(out, cam, impact.x + Math.cos(a1) * radius, y1, impact.z + Math.sin(a1) * radius, SHOCK, alpha);
            vertex(out, cam, impact.x + Math.cos(a1) * (radius - band), y1, impact.z + Math.sin(a1) * (radius - band), SHOCK, 0);
        }
    }

    /** Surface height from the per-storm cache, offsets relative to the centre; outside it, the storm ground. */
    private static double cached(int[] h, View view, double dx, double dz) {
        int r = (int) view.plan.params().radius(), size = 2 * r + 1;
        int ix = Mth.floor(view.cx + dx) - Mth.floor(view.cx) + r, iz = Mth.floor(view.cz + dz) - Mth.floor(view.cz) + r;
        if (ix < 0 || iz < 0 || ix >= size || iz >= size || h[iz * size + ix] == Integer.MIN_VALUE) return view.ground;
        return h[iz * size + ix];
    }

    /** Small helpers shared with the curves in core. */
    static final class StormPlanCurves {
        static double smooth(double x) {
            x = Math.clamp(x, 0, 1);
            return x * x * (3 - 2 * x);
        }
    }
}
