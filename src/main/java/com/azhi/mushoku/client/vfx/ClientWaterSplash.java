package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.Flood;
import com.azhi.mushoku.magic.core.WaterSplash;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.SplashBurst;
import com.azhi.mushoku.magic.runtime.WaterFilm;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientWaterSplash extends RenderType {
    private static final int SECTORS = 80, LIFE = 22;
    private static final double TURN = Math.PI * 2;
    private static final List<Wave> WAVES = new ArrayList<>();
    private static final List<Entity> COATED = new ArrayList<>();
    private static ShaderInstance shader;
    private static final RenderType WATER = create("water_splash", DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS, 65536, false, true, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private ClientWaterSplash() {
        super("splash_unused", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 0,
                false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water_splash"),
                DefaultVertexFormat.POSITION_TEX_COLOR), instance -> shader = instance);
    }

    static int live() { return WAVES.stream().mapToInt(Wave::drops).sum(); }

    @SubscribeEvent public static void receive(SplashBurst.Received event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        var burst = event.burst;
        if (level == null || mc.player == null || !level.dimension().location().equals(burst.dimension())
                || level.getGameTime() - burst.born() >= LIFE) return;
        Vec3 center = Vec3.atBottomCenterOf(burst.center()).add(0, .1, 0);
        // Clip once on arrival. The wave cannot reappear on the far side of a thin wall.
        var limits = new double[SECTORS];
        for (int i = 0; i < SECTORS; i++) {
            double angle = TURN * i / SECTORS;
            var end = center.add(Math.cos(angle) * WaterSplash.RADIUS, 0, Math.sin(angle) * WaterSplash.RADIUS);
            var hit = level.clip(new ClipContext(center, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            limits[i] = center.distanceTo(hit.getLocation());
        }
        WAVES.add(new Wave(burst.born(), center, limits, ClientWater.budget(144, true)));
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        WAVES.clear();
        COATED.clear();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        COATED.clear();
        if (level == null) return;
        WAVES.removeIf(wave -> level.getGameTime() - wave.born() >= LIFE);
        for (var entity : level.entitiesForRendering())
            if (entity instanceof net.minecraft.world.entity.LivingEntity
                    && (WaterFilm.wet(entity) || WaterFilm.frozen(entity))) COATED.add(entity);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || shader == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera();
        var eye = camera.getPosition();
        double time = mc.level.getGameTime() % 24000 + partial;
        var buffers = mc.renderBuffers().bufferSource();
        var mesh = new SplashMesh(buffers.getBuffer(WATER), new Vec3(camera.getLeftVector()).scale(-1),
                new Vec3(camera.getUpVector()));
        for (var player : mc.level.players()) {
            double p = ClientChant.splashProgress(player, partial);
            if (p <= 0 || player.isInvisibleTo(mc.player) || player.isSpectator()) continue;
            boolean local = player == mc.player && FirstPersonCastEffects.localView();
            var palm = local ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            mesh.gather(palm.subtract(eye), p, time, local ? .115 : .25 * player.getScale());
        }
        for (var wave : WAVES) wave.draw(mesh, eye, mc.level.getGameTime() - wave.born() + (double) partial);
        for (var entity : COATED) {
            if (!WaterFilm.wet(entity) || entity.isRemoved() || entity.isInvisibleTo(mc.player) || entity.distanceToSqr(eye) > 48 * 48
                    || (entity == camera.getEntity() && !camera.isDetached())) continue;
            mesh.coat(entity, entity.getPosition(partial).subtract(eye), time);
        }
        buffers.endBatch(WATER);
        if (COATED.isEmpty()) return;
        var crystal = RenderType.debugQuads();
        var ice = new WaterCanvas(camera, buffers.getBuffer(crystal));
        for (var entity : COATED) {
            if (!WaterFilm.frozen(entity) || entity.isRemoved() || entity.isInvisibleTo(mc.player) || entity.distanceToSqr(eye) > 48 * 48
                    || entity == camera.getEntity() && !camera.isDetached()) continue;
            var foot = entity.getPosition(partial);
            double size = Math.min(.82, entity.getBbHeight() * .38);
            for (int i = 0; i < 9; i++) {
                double a = TURN * i / 9;
                var axis = new Vec3(.38 * Math.cos(a), 1, .38 * Math.sin(a)).normalize();
                var base = foot.add(Math.cos(a) * entity.getBbWidth() * .42, 0, Math.sin(a) * entity.getBbWidth() * .42);
                double length = size * (.68 + .18 * (i % 3));
                IceCrystal.draw(ice, base.add(axis.scale(length)), axis, length, a, .93);
            }
        }
        buffers.endBatch(crystal);
    }

    private record Wave(long born, Vec3 center, double[] limits, int drops) {
        void draw(SplashMesh mesh, Vec3 eye, double age) {
            if (age < 0 || age >= LIFE) return;
            var origin = center.subtract(eye);
            double fade = smooth((LIFE - age) / 8);
            double radius = WaterSplash.RADIUS * (1 - Math.pow(1 - Math.min(1, (age + .5) / 15), 2));
            SplashMesh.Point[] last = null;
            for (int i = 0; i <= SECTORS; i++) {
                double angle = TURN * i / SECTORS;
                double phase = .42 * Math.sin(7 * angle + age * .19) + .23 * Math.cos(13 * angle - age * .22);
                // Use the same staggered Orbital Laser crest as Flood Flush, around the circumference.
                double lip = Flood.crest(1 + age * .43, 6 * Math.sin(angle), Math.cos(angle));
                double height = (.22 + 2.14 * lip) * (1 + phase);
                double edge = Math.min(limits[i % SECTORS], radius * (.95 + .07 * phase));
                var row = new SplashMesh.Point[10];
                for (int k = 0; k < row.length; k++) {
                    double t = k / 9.0;
                    double r = edge * (.14 + .86 * Math.sqrt(t) - .05 * Math.sin(t * Math.PI * 2));
                    double y = height * Math.pow(t, 3) + .08 * Math.sin(t * 11 - age + 3 * angle) - .03;
                    var pos = origin.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
                    double foam = .09 + .76 * smooth((t - .72) * 4) + .14 * Math.sin(t * 18 + phase * 3 - age);
                    row[k] = new SplashMesh.Point(pos, i * 6.0 + 5 * phase, t * 60 - 3 * age,
                            foam, .24 + .7 * t, fade * smooth(edge * 2) * (.38 + .62 * t));
                }
                if (last != null) mesh.strip(last, row);
                last = row;
            }
            for (int i = 0; i < drops; i++) {
                int sector = i * 31 % SECTORS;
                double a = TURN * sector / SECTORS;
                double f = (i * 37 % 97) / 97.0;
                double t = (age - i % 4) / (11 + i % 8);
                if (t <= 0 || t >= 1) continue;
                double r = (.2 + .8 * t) * WaterSplash.RADIUS * (.68 + .32 * f);
                if (r > limits[sector]) continue;
                double y = (1.7 + f * 2.1) * 4 * t * (1 - t);
                var pos = origin.add(Math.cos(a) * r, y, Math.sin(a) * r);
                mesh.drop(pos, .033 + .063 * (1 - f), 1.1 + Math.abs(t - .5) * 2, fade * smooth((1 - t) * 5));
            }
        }
    }
}
