package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.Bolt;
import com.azhi.mushoku.magic.core.storm.BoltShape;
import com.azhi.mushoku.magic.core.storm.StormParams;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.magic.runtime.CumulonimbusEntity;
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

/**
 * Draws every cumulonimbus the client knows about by replaying its {@link StormPlan}: the cloud deck and wall
 * cloud, rain curtains, wet ground, lightning channels, the thunderclap's shockwave and the scorch marks left behind.
 * The vanilla lightning entities the server spawns draw and sound themselves; these channels wrap round them.
 */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientStorm {
    // Colours from the module's §10 cumulonimbus table.
    static final int CORE = 0xf4f2ff, HALO = 0xb9a8ff, UNDERSIDE = 0x1f2a2a, LIT_TOP = 0x9aa5a3, RAIN = 0xc6d6d4;
    /** The deck is drawn darker than the module colours; the shader noise lifts it back by up to 20%. */
    static final double BODY = 0.72;
    static final int WALL_DARK = 0x172020, WET = 0x152020, SHOCK = 0xcdd6ff;
    static final int DECK_LAYERS = 16, WALL_LAYERS = 8, RINGS = 6, SEGMENTS = 28, MAX_RAIN = 64, FULL_DETAIL = 2;
    private static final Map<UUID, View> views = new LinkedHashMap<>();
    private static final Map<UUID, View> remnants = new LinkedHashMap<>();
    private static double shade, flash, fogRain;
    private static int cloudQuads, rainStrips, visibleBolts, peakCloud, peakRain, peakBolts;
    private static long frameNanos, peakNanos, tickNanos, peakTickNanos;

    private ClientStorm() {}

    /** Client copy of one storm. Survives the entity's removal while its scorch marks are still fading. */
    static final class View {
        final UUID id;
        CumulonimbusEntity entity;
        final StormPlan plan;
        final double cx, cz, base, wall, top, ground;
        final long born;
        int retiredAt;
        final Map<Bolt, BoltShape> shapes = new HashMap<>();
        final Map<Bolt, Double> feet = new HashMap<>();
        final Set<Bolt> shocked = new HashSet<>();
        int[] heights;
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
            born = e.level().getGameTime() - e.ageTicks();
            retiredAt = e.retiredAt();
        }

        double age(ClientLevel level, float partial) { return level.getGameTime() - born + (double) partial; }
        double fade(double age) { return plan.retireFade(age, retiredAt); }
        boolean struck(Bolt b) { return retiredAt < 0 || b.tick() < retiredAt; }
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
        if (old != null) view.feet.putAll(old.feet);
        views.put(storm.getUUID(), view);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() || !(event.getEntity() instanceof CumulonimbusEntity storm)) return;
        var view = views.remove(storm.getUUID());
        meshes.remove(storm.getUUID());
        if (view == null) return;
        view.retiredAt = storm.retiredAt();
        view.entity = null;
        if (!view.feet.isEmpty()) remnants.put(view.id, view);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            views.clear();
            remnants.clear();
            meshes.clear();
            shade = flash = fogRain = 0;
        }
    }

    // ---- Per-tick: particles of the thunderclap and rain sound ----

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.isPaused()) return;
        remnants.values().removeIf(v -> v.age(level, 0) >= v.plan.params().scorchEnd());
        for (var entity : level.entitiesForRendering()) if (entity instanceof CumulonimbusEntity storm) track(storm);
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        for (var view : views.values()) {
            if (view.entity != null) view.retiredAt = view.entity.retiredAt();
            double age = view.age(level, 0);
            var p = view.plan.params();
            for (var bolt : view.plan.bolts()) {
                if (bolt.kind() != Bolt.Kind.FINALE || age < bolt.tick() || !view.struck(bolt) || !view.shocked.add(bolt)) continue;
                double y = foot(level, view, bolt);
                int accepted = ClientWater.budget(72);
                var random = new SplittableRandom(view.plan.bolts().size() ^ bolt.seed());
                for (int i = 0; i < accepted; i++) {
                    double angle = Math.PI * 2 * i / Math.max(1, accepted);
                    double speed = 0.35 + random.nextDouble() * 0.4;
                    var type = i % 3 == 0 ? ParticleTypes.SPLASH : ParticleTypes.CLOUD;
                    level.addParticle(type, view.cx + Math.cos(angle) * 2.5, y + 0.3, view.cz + Math.sin(angle) * 2.5,
                            Math.cos(angle) * speed, 0.05 + random.nextDouble() * 0.12, Math.sin(angle) * speed);
                }
            }
            double rain = view.plan.rain(age) * view.fade(age);
            if (rain > 0.3 && level.getGameTime() % 15 == 0 && Math.hypot(cam.x - view.cx, cam.z - view.cz) < p.radius()) {
                level.playLocalSound(cam.x, cam.y, cam.z, SoundEvents.WEATHER_RAIN, SoundSource.WEATHER,
                        (float) (0.35 * rain), 0.9f, false);
            }
        }
        // Geometry is prepared here, once a tick, so render frames only emit vertices.
        long start = System.nanoTime();
        var nearest = views.values().stream()
                .sorted(Comparator.comparingDouble(v -> Math.hypot(cam.x - v.cx, cam.z - v.cz))).toList();
        for (int i = 0; i < nearest.size(); i++) {
            var view = nearest.get(i);
            double age = view.age(level, 0);
            for (var bolt : view.plan.bolts())
                if (view.struck(bolt) && bolt.tick() >= age - 3 && bolt.tick() <= age + 30) shape(level, view, bolt);
            var glows = new ArrayList<double[]>();
            boltsAndGlows(null, level, view, age, cam, i < FULL_DETAIL, glows);
            var mesh = meshes.computeIfAbsent(view.id, id -> new CloudMesh());
            build(mesh, view, Math.floor(age), glows, i < FULL_DETAIL);
            mesh.tick = level.getGameTime();
            mesh.full = i < FULL_DETAIL;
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
            if (since < 0 || since > 20 || view.retiredAt >= 0) continue;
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
        if (level == null || (views.isEmpty() && remnants.isEmpty())) {
            shade = flash = fogRain = 0;
            return;
        }
        long start = System.nanoTime();
        cloudQuads = rainStrips = visibleBolts = 0;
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
            newShade = Math.max(newShade, view.plan.darkness(age) * fade * proximity);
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
            boltsAndGlows(buffers, level, view, age, cam, full, glows);
            newFlash = Math.max(newFlash, flashOf(level, view, age, cam));
            cloud(buffers.getBuffer(StormRenderTypes.CLOUD), level, view, age, cam, glows, full);
            buffers.endBatch(StormRenderTypes.CLOUD);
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
        peakCloud = Math.max(peakCloud, cloudQuads);
        peakRain = Math.max(peakRain, rainStrips);
        peakBolts = Math.max(peakBolts, visibleBolts);
        peakNanos = Math.max(peakNanos, frameNanos);
    }

    /** Metrics for the capture report since the last reset. */
    public static String metrics() {
        return "storms=" + views.size() + " remnants=" + remnants.size() + " cloudQuadPeak=" + peakCloud + " rainStripPeak=" + peakRain
                + " boltPeak=" + peakBolts + " stormMsPeak=" + peakNanos / 1e6 + " stormMsLast=" + frameNanos / 1e6
                + " tickMsPeak=" + peakTickNanos / 1e6 + " tickMsLast=" + tickNanos / 1e6;
    }

    public static void resetMetrics() { peakCloud = peakRain = peakBolts = 0; peakNanos = peakTickNanos = 0; }

    /** Age of the client storm with this entity id, or -1. */
    public static double age(UUID id, float partial) {
        var level = Minecraft.getInstance().level;
        var view = views.get(id);
        if (view == null) view = remnants.get(id);
        return level == null || view == null ? -1 : view.age(level, partial);
    }

    private static final Map<Integer, Boolean> owned = new HashMap<>();

    /**
     * Whether a vanilla lightning entity is one of a storm's bolts: it stands on a scheduled foot within a block,
     * and that bolt was due within the last two seconds. Tags are not synced, so the client matches the plan.
     */
    static boolean owns(net.minecraft.world.entity.LightningBolt lightning) {
        var level = Minecraft.getInstance().level;
        if (level == null || views.isEmpty()) return false;
        if (owned.size() > 512) owned.clear();
        if (owned.containsKey(lightning.getId())) return true;
        // The client clock can trail the server by a few ticks when the bolt arrives, so the window is generous.
        for (var view : views.values()) {
            double age = view.age(level, 0);
            for (var bolt : view.plan.bolts()) {
                if (age < bolt.tick() - 10 || age > bolt.tick() + 40) continue;
                double x = Mth.floor(view.cx + bolt.dx()) + 0.5, z = Mth.floor(view.cz + bolt.dz()) + 0.5;
                if (Math.abs(lightning.getX() - x) < 1 && Math.abs(lightning.getZ() - z) < 1) {
                    owned.put(lightning.getId(), true);
                    return true;
                }
            }
        }
        return false;
    }

    // ---- Pieces ----

    private static double foot(ClientLevel level, View view, Bolt bolt) {
        Double known = view.feet.get(bolt);
        if (known != null) return known;
        int x = Mth.floor(view.cx + bolt.dx()), z = Mth.floor(view.cz + bolt.dz());
        if (!level.hasChunk(x >> 4, z >> 4)) return Double.NaN;
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        view.feet.put(bolt, y);
        return y;
    }

    private static int[] heights(ClientLevel level, View view) {
        long now = level.getGameTime();
        if (view.heights != null && now - view.heightsAt < 100) return view.heights;
        int r = (int) view.plan.params().radius();
        int size = 2 * r + 1;
        int[] h = new int[size * size];
        int ox = Mth.floor(view.cx), oz = Mth.floor(view.cz);
        for (int dz = -r; dz <= r; dz++)
            for (int dx = -r; dx <= r; dx++) {
                int x = ox + dx, z = oz + dz;
                h[(dz + r) * size + dx + r] = level.hasChunk(x >> 4, z >> 4)
                        ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : Integer.MIN_VALUE;
            }
        view.heights = h;
        view.heightsAt = now;
        return h;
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

    static int mix(int a, int b, double t) {
        t = Math.clamp(t, 0, 1);
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255),
                bl = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    private static int scale(int rgb, double k) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * k), g = (int) Math.min(255, (rgb >> 8 & 255) * k),
                b = (int) Math.min(255, (rgb & 255) * k);
        return r << 16 | g << 8 | b;
    }

    // -- The cloud: a flat deck of noise-thresholded slices, rim skirts for its side silhouette, a turning wall
    //    cloud hanging under the middle. The mesh is rebuilt once a game tick and only re-emitted per frame. --

    /** One translucent piece of the cloud: a slice or a skirt, drawn far to near. */
    private record Piece(double y, float[] xyzuv, int[] rgba) {}

    private static final class CloudMesh {
        long tick = Long.MIN_VALUE;
        boolean full;
        final List<Piece> skirts = new ArrayList<>(), slices = new ArrayList<>();
    }

    private static final Map<UUID, CloudMesh> meshes = new HashMap<>();

    private static void cloud(VertexConsumer out, ClientLevel level, View view, double age, Vec3 cam, List<double[]> glows, boolean full) {
        var mesh = meshes.computeIfAbsent(view.id, id -> new CloudMesh());
        long tick = level.getGameTime();
        if (mesh.tick < tick - 1 || mesh.full != full) { // only before the first tick build
            build(mesh, view, Math.floor(age), glows, full);
            mesh.tick = tick;
            mesh.full = full;
        }
        for (var piece : mesh.skirts) emit(out, view, piece, cam, 1);
        var sorted = new ArrayList<>(mesh.slices);
        sorted.sort(Comparator.comparingDouble(s -> -Math.abs(s.y() - cam.y)));
        double across = Math.max(1, Math.hypot(cam.x - view.cx, cam.z - view.cz) - view.plan.params().radius() * 0.5);
        for (var piece : sorted) {
            // A slice seen edge-on shows its noise as streaks; fade it and let the rim skirts draw the side.
            double grazing = Math.abs(piece.y() - cam.y) / Math.hypot(piece.y() - cam.y, across);
            emit(out, view, piece, cam, 0.25 + 0.75 * StormPlanCurves.smooth((grazing - 0.04) / 0.3));
        }
    }

    private static void emit(VertexConsumer out, View view, Piece piece, Vec3 cam, double alpha) {
        float[] d = piece.xyzuv();
        int[] c = piece.rgba();
        for (int i = 0, v = 0; i < d.length; i += 5, v++) {
            int rgba = c[v];
            out.addVertex((float) (view.cx + d[i] - cam.x), (float) (d[i + 1] - cam.y), (float) (view.cz + d[i + 2] - cam.z))
                    .setUv(d[i + 3], d[i + 4]).setColor(rgba >> 16 & 255, rgba >> 8 & 255, rgba & 255, (int) ((rgba >>> 24) * alpha));
        }
        cloudQuads += d.length / 20;
    }

    private record Ring(double y, double radius, double cover, int rgb, double rotation, double uvShift) {}

    /** Lumps on the outline: the radius at this angle and height, so the side silhouette billows. */
    private static double lump(View view, double theta, double y, double rotation) {
        long s = view.id.getLeastSignificantBits();
        double a = theta + rotation;
        double h = y * 0.06;
        return 1 + 0.10 * Math.sin(3 * a + (s & 7) + h) + 0.07 * Math.sin(7 * a + (s >> 3 & 7) - 1.7 * h)
                + 0.045 * Math.sin(13 * a + (s >> 6 & 7) + 2.3 * h);
    }

    private static void build(CloudMesh mesh, View view, double age, List<double[]> glows, boolean full) {
        mesh.skirts.clear();
        mesh.slices.clear();
        var plan = view.plan;
        var p = plan.params();
        double spread = plan.spread(age), fade = view.fade(age);
        if (spread * fade < 0.01) return;
        double dissolve = plan.dissolve(age);
        double dim = plan.hush(age) ? 0.7 : 1;
        double deckRot = age / 2400.0 * Math.PI * 2, wallRot = age / 800.0 * Math.PI * 2;
        double height = (view.top - view.base) * (0.25 + 0.75 * spread);
        var deck = new ArrayList<Ring>();
        for (int i = 0; i < DECK_LAYERS; i++) {
            double h = i / (double) (DECK_LAYERS - 1);
            // A broad, flat deck: full width up to two thirds of its depth, then a gently rounded top.
            double profile = h < 0.45 ? 1 - 0.05 * h : 0.977 - 0.5 * Math.pow((h - 0.45) / 0.55, 1.6);
            double cover = (0.62 + 0.3 * Math.sin(Math.PI * (h * 0.8 + 0.1))) * (1 - 0.85 * dissolve) * fade;
            int rgb = scale(mix(UNDERSIDE, LIT_TOP, Math.pow(h, 1.3)), dim * BODY);
            deck.add(new Ring(view.base + height * h, p.radius() * spread * profile, cover, rgb, deckRot, i * 0.137));
        }
        for (var ring : deck) mesh.slices.add(disc(view, ring, glows, 1.15 - 0.8 * (ring.y() - view.base) / Math.max(1, view.top - view.base)));
        if (full) {
            // Rim skirts give the deck its side silhouette; a ragged fringe hangs a little below the base.
            for (double at : new double[] {0.97, 0.84, 0.66}) {
                for (int i = 0; i + 1 < DECK_LAYERS; i++) {
                    var lo = deck.get(i);
                    var hi = deck.get(i + 1);
                    double keep = at > 0.9 ? 0.9 : at > 0.8 ? 0.7 : 0.6;
                    mesh.skirts.add(skirt(view, scaled(lo, at, keep), scaled(hi, at, keep), glows, 0.8));
                }
            }
            var base = deck.getFirst();
            mesh.skirts.add(skirt(view, new Ring(base.y() - 3.5, base.radius() * 0.9, base.cover() * 0.45, base.rgb(), base.rotation(), 0.4),
                    scaled(base, 0.95, 0.9), glows, 0.6));
            double wallDrop = plan.wallDrop(age) * fade;
            if (wallDrop > 0.05) {
                double bottom = view.base - (view.base - view.wall) * wallDrop;
                var wall = new ArrayList<Ring>();
                for (int i = 0; i < WALL_LAYERS; i++) {
                    double t = i / (double) (WALL_LAYERS - 1);
                    double slope = Math.sqrt(t);
                    wall.add(new Ring(Mth.lerp(t, bottom, view.base + 0.5), p.wallRadius() * (0.55 + 0.6 * slope) * Math.max(0.3, spread),
                            0.75 * fade * (1 - dissolve), scale(mix(WALL_DARK, UNDERSIDE, t), dim * BODY), wallRot, 0.71 + i * 0.29));
                }
                for (var ring : wall) mesh.slices.add(disc(view, ring, glows, 0.6));
                for (int i = 0; i + 1 < wall.size(); i++)
                    mesh.skirts.add(skirt(view, scaled(wall.get(i), 0.95, 0.5), scaled(wall.get(i + 1), 0.95, 0.5), glows, 0.6));
            }
        }
    }

    private static Ring scaled(Ring r, double radius, double cover) {
        return new Ring(r.y(), r.radius() * radius, r.cover() * cover, r.rgb(), r.rotation(), r.uvShift());
    }

    private static int lit(int rgb, double x, double y, double z, List<double[]> glows, double weight) {
        double light = 0;
        for (double[] g : glows) {
            double d2 = (g[0] - x) * (g[0] - x) + (g[1] - y) * (g[1] - y) * 2 + (g[2] - z) * (g[2] - z);
            if (d2 < 2025) light += g[3] * Math.exp(-d2 / (2 * 15.0 * 15.0));
        }
        return light <= 0.002 ? rgb : mix(rgb, 0x8a86b0, Math.min(0.5, light * weight * 0.6));
    }

    private static int rgba(int rgb, double alpha) {
        return (int) (Math.clamp(alpha, 0, 1) * 255) << 24 | (rgb & 0xffffff);
    }

    private static Piece disc(View view, Ring s, List<double[]> glows, double light) {
        if (s.radius() < 0.5 || s.cover() < 0.01) return new Piece(s.y(), new float[0], new int[0]);
        // Grid of (RINGS + 1) x (SEGMENTS + 1) points, each computed once, then emitted as quads.
        int w = SEGMENTS + 1;
        float[] gx = new float[(RINGS + 1) * w * 5];
        int[] gc = new int[(RINGS + 1) * w];
        double cos = Math.cos(s.rotation()), sin = Math.sin(s.rotation());
        double[] lumps = new double[SEGMENTS + 1], cs = new double[SEGMENTS + 1], sn = new double[SEGMENTS + 1];
        for (int k = 0; k <= SEGMENTS; k++) {
            double theta = Math.PI * 2 * k / SEGMENTS;
            lumps[k] = lump(view, theta, s.y(), s.rotation()) - 1;
            cs[k] = Math.cos(theta);
            sn[k] = Math.sin(theta);
        }
        for (int j = 0; j <= RINGS; j++) {
            double r = j / (double) RINGS * 1.06, edge = j / (double) RINGS;
            double cover = s.cover() * (1 - StormPlanCurves.smooth((r - 0.62) / 0.44));
            for (int k = 0; k <= SEGMENTS; k++) {
                double bulge = 1 + lumps[k] * edge * edge;
                double dx = cs[k] * r * bulge * s.radius(), dz = sn[k] * r * bulge * s.radius();
                int g = j * w + k, o = g * 5;
                gx[o] = (float) dx;
                gx[o + 1] = (float) s.y();
                gx[o + 2] = (float) dz;
                gx[o + 3] = (float) ((view.cx + dx * cos - dz * sin) / 48.0 + s.uvShift());
                gx[o + 4] = (float) ((view.cz + dx * sin + dz * cos) / 48.0 + s.uvShift() * 0.7);
                gc[g] = rgba(lit(s.rgb(), view.cx + dx, s.y(), view.cz + dz, glows, light), cover);
            }
        }
        return quads(s.y(), gx, gc, RINGS, w);
    }

    private static Piece skirt(View view, Ring lower, Ring upper, List<double[]> glows, double light) {
        if (lower.radius() < 0.5 || lower.cover() < 0.01) return new Piece(lower.y(), new float[0], new int[0]);
        int w = SEGMENTS + 1;
        float[] gx = new float[2 * w * 5];
        int[] gc = new int[2 * w];
        Ring[] rows = {lower, upper};
        for (int j = 0; j < 2; j++) {
            var s = rows[j];
            for (int k = 0; k <= SEGMENTS; k++) {
                double theta = Math.PI * 2 * k / SEGMENTS;
                double radius = s.radius() * lump(view, theta, s.y(), s.rotation());
                double dx = Math.cos(theta) * radius, dz = Math.sin(theta) * radius;
                int g = j * w + k, o = g * 5;
                gx[o] = (float) dx;
                gx[o + 1] = (float) s.y();
                gx[o + 2] = (float) dz;
                // Arc length and height on the same scale, so the noise is not stretched round the rim.
                gx[o + 3] = (float) ((theta + s.rotation()) * Math.max(4, s.radius()) / 22.0 + s.uvShift());
                gx[o + 4] = (float) (s.y() / 22.0);
                gc[g] = rgba(lit(s.rgb(), view.cx + dx, s.y(), view.cz + dz, glows, light), s.cover());
            }
        }
        return quads(lower.y(), gx, gc, 1, w);
    }

    private static Piece quads(double y, float[] gx, int[] gc, int rows, int w) {
        int count = rows * (w - 1);
        float[] d = new float[count * 4 * 5];
        int[] c = new int[count * 4];
        int i = 0, v = 0;
        for (int j = 0; j < rows; j++)
            for (int k = 0; k + 1 < w; k++)
                for (int g : new int[] {j * w + k, (j + 1) * w + k, (j + 1) * w + k + 1, j * w + k + 1}) {
                    System.arraycopy(gx, g * 5, d, i, 5);
                    i += 5;
                    c[v++] = gc[g];
                }
        return new Piece(y, d, c);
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
        for (int dz = -r; dz <= r; dz++)
            for (int dx = -r; dx <= r; dx++) {
                double d = Math.hypot(dx, dz) / r;
                if (d > 0.97) continue;
                int y = h[(dz + r) * size + dx + r];
                if (y == Integer.MIN_VALUE) continue;
                double a = 0.24 * rain * (1 - StormPlanCurves.smooth((d - 0.75) / 0.22));
                double x0 = ox + dx, z0 = oz + dz, yy = y + 0.015;
                vertex(out, cam, x0, yy, z0, WET, a);
                vertex(out, cam, x0, yy, z0 + 1, WET, a);
                vertex(out, cam, x0 + 1, yy, z0 + 1, WET, a);
                vertex(out, cam, x0 + 1, yy, z0, WET, a);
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
            double y = foot(level, view, bolt);
            if (Double.isNaN(y)) continue;
            double half = bolt.kind() == Bolt.Kind.FINALE ? 3.5 : 1.5;
            double x = Mth.floor(view.cx + bolt.dx()) + 0.5, z = Mth.floor(view.cz + bolt.dz()) + 0.5, yy = y + 0.025;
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
        double y = foot(level, view, bolt);
        if (Double.isNaN(y)) y = view.ground;
        double[] foot = {Mth.floor(view.cx + bolt.dx()) + 0.5, y, Mth.floor(view.cz + bolt.dz()) + 0.5};
        double[] root = root(view, bolt);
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
    private static void boltsAndGlows(MultiBufferSource.BufferSource buffers, ClientLevel level, View view, double age, Vec3 cam,
                                      boolean full, List<double[]> glows) {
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

    private static double flashOf(ClientLevel level, View view, double age, Vec3 cam) {
        double flash = 0;
        for (var bolt : view.plan.bolts()) {
            double since = age - bolt.tick();
            boolean finale = bolt.kind() == Bolt.Kind.FINALE;
            if (!view.struck(bolt) || since < 0 || since >= (finale ? 12 : 3)) continue;
            double y = view.feet.getOrDefault(bolt, view.ground);
            double distance = cam.distanceTo(new Vec3(view.cx + bolt.dx(), y, view.cz + bolt.dz()));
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
            if (!view.struck(bolt)) continue;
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
        if (since < 0 || since > 40 || view.retiredAt >= 0) return;
        double radius = 2 + since * 1.15, band = 2.5 + since * 0.05;
        double alpha = 0.55 * (1 - since / 40);
        int n = 64;
        int[] h = heights(level, view);
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
            double y0 = cached(h, view, Math.cos(a0) * radius, Math.sin(a0) * radius) + 0.08;
            double y1 = cached(h, view, Math.cos(a1) * radius, Math.sin(a1) * radius) + 0.08;
            vertex(out, cam, view.cx + Math.cos(a0) * (radius - band), y0, view.cz + Math.sin(a0) * (radius - band), SHOCK, 0);
            vertex(out, cam, view.cx + Math.cos(a0) * radius, y0, view.cz + Math.sin(a0) * radius, SHOCK, alpha);
            vertex(out, cam, view.cx + Math.cos(a1) * radius, y1, view.cz + Math.sin(a1) * radius, SHOCK, alpha);
            vertex(out, cam, view.cx + Math.cos(a1) * (radius - band), y1, view.cz + Math.sin(a1) * (radius - band), SHOCK, 0);
        }
    }

    /** Surface height from the per-storm cache, offsets relative to the centre; outside it, the storm ground. */
    private static double cached(int[] h, View view, double dx, double dz) {
        int r = (int) view.plan.params().radius(), size = 2 * r + 1;
        int ix = Mth.floor(view.cx + dx) - Mth.floor(view.cx) + r, iz = Mth.floor(view.cz + dz) - Mth.floor(view.cz) + r;
        if (ix < 0 || iz < 0 || ix >= size || iz >= size || h[iz * size + ix] == Integer.MIN_VALUE) return view.ground;
        return h[iz * size + ix];
    }

    private static double surface(ClientLevel level, View view, double x, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        return level.hasChunk(bx >> 4, bz >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) : view.ground;
    }

    /** Small helpers shared with the curves in core. */
    static final class StormPlanCurves {
        static double smooth(double x) {
            x = Math.clamp(x, 0, 1);
            return x * x * (3 - 2 * x);
        }
    }

    static StormParams params() { return StormParams.DEFAULT; }
}
