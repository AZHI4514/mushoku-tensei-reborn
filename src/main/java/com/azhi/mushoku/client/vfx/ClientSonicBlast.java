package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.SonicBlast;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.SonicBlastEntity;
import com.azhi.mushoku.registry.ModEntities;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Refract the scene into a separate target. No sampling from the active draw attachment. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientSonicBlast extends RenderType {
    private static final int GRID = 25;
    private static final Map<SonicBlastEntity, Cover> FRONTS = new LinkedHashMap<>();
    private static final RenderType SHELL = pass(false), BLEND = pass(true);
    private static ShaderInstance shader;
    private static TextureTarget buffer;

    private ClientSonicBlast() {
        super("sonic_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    private static RenderType pass(boolean blend) {
        return create(blend ? "sonic_blend" : "sonic_shell", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS,
                1024, false, false, CompositeState.builder().setShaderState(new ShaderStateShard(() -> shader))
                        .setTransparencyState(blend ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "sonic_blast"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    @SubscribeEvent public static void renderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SONIC_BLAST.get(), NoopRenderer::new);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof SonicBlastEntity wave)
            FRONTS.putIfAbsent(wave, new Cover());
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof SonicBlastEntity wave) {
            var cover = FRONTS.remove(wave);
            if (cover != null) cover.close();
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        FRONTS.values().forEach(Cover::close);
        FRONTS.clear();
        if (buffer != null) buffer.destroyBuffers();
        buffer = null;
    }

    private static Vec3 right(Vec3 axis) {
        return axis.cross(Math.abs(axis.y) > .98 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0)).normalize();
    }

    // Scene depth hides the wave behind a wall. This mask also hides its shadow
    // when looking back from the opposite side, and reopens freshly broken holes.
    private static final class Cover {
        private DynamicTexture map;
        private int tick = -1, debrisTick = -1;

        int sample(SonicBlastEntity wave, Vec3 axis, Vec3 right) {
            if (map == null) map = new DynamicTexture(GRID, GRID, false);
            if (tick == wave.age()) return map.getId();
            tick = wave.age();
            var up = right.cross(axis);
            double distance = SonicBlast.distance(tick);
            double radius = SonicBlast.radius(distance);
            var center = wave.position().add(axis.scale(distance));
            var pixels = map.getPixels();
            for (int i = 0; i < GRID; i++) for (int k = 0; k < GRID; k++) {
                double x = 2.0 * i / (GRID - 1) - 1, y = 2.0 * k / (GRID - 1) - 1;
                var point = center.add(right.scale(x * radius)).add(up.scale(y * radius));
                pixels.setPixelRGBA(i, k, x*x + y*y < 1.16 && wave.clearTo(point, null) ? -1 : 0);
            }
            map.upload();
            map.setFilter(true, false);
            return map.getId();
        }

        void debris(SonicBlastEntity wave, Vec3 axis, Vec3 side, Vec3 up) {
            if (debrisTick == wave.impactTick() || wave.material().isAir() || wave.age() - wave.impactTick() > 6) return;
            debrisTick = wave.impactTick();
            var material = new BlockParticleOption(ParticleTypes.BLOCK, wave.material());
            var impact = Vec3.atCenterOf(wave.impact()).subtract(axis.scale(.42));
            int count = ClientWater.budget(18);
            for (int i = 0; i < count; i++) {
                double angle = i * 2.399963;
                Vec3 dir = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 p = impact.add(dir.scale(.38));
                Vec3 velocity = dir.scale(.22 + .08 * (i % 4)).add(axis.scale(.15 - .13 * (i % 5)));
                wave.level().addParticle(i % 3 == 0 ? ParticleTypes.POOF : material,
                        p.x, p.y, p.z, velocity.x, velocity.y + .14, velocity.z);
            }
        }

        void close() {
            if (map != null) map.close();
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
        for (var wave : FRONTS.keySet()) {
            if (wave.level() != mc.level || wave.age() < 1
                    || wave.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > 48 * 48) continue;
            Vec3 axis = wave.forward(), right = right(axis), up = right.cross(axis);
            double distance = SonicBlast.distance(wave.age()), radius = SonicBlast.radius(distance);
            FRONTS.get(wave).debris(wave, axis, right, up);
            if (wave.age() > SonicBlast.FLIGHT) continue;
            int count = ClientWater.budget(4);
            for (int i = 0; i < count; i++) {
                double angle = wave.age() * 2.4 + i * Math.PI / 2;
                Vec3 radial = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 p = wave.position().add(axis.scale(distance)).add(radial.scale(radius * .88));
                if (!wave.clearTo(p, null)) continue;
                Vec3 velocity = axis.scale(.19).add(radial.scale(.06));
                mc.level.addParticle(ParticleTypes.POOF, p.x, p.y, p.z, velocity.x, velocity.y, velocity.z);
            }
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (shader == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var player : mc.level.players()) {
            if (!ClientChant.sonicBlast(player) || player.isSpectator() || player.isInvisibleTo(mc.player)) continue;
            double p = ClientChant.progress(player, partial);
            if (p <= .04) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            Vec3 axis = player.getViewVector(partial);
            Vec3 hand = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            double radius = (first ? .135 : .48) * (.2 + .86 * smooth(p) - .24 * smooth((p - .85) / .15));
            var center = hand.subtract(eye).add(axis.scale(radius * 1.12)).add(0, radius * .32, 0);
            draw(mc, center, axis, radius, p * ClientChant.duration(player), smooth(p * 3), first, null, null);
        }
        FRONTS.forEach((wave, mask) -> {
            if (wave.level() != mc.level || wave.age() < 1 || wave.distanceToSqr(eye) > 80 * 80) return;
            double age = wave.age() - 1 + partial;
            double distance = SonicBlast.distance(age);
            if (distance < .45) return;
            Vec3 axis = wave.forward();
            Vec3 center = wave.position().subtract(eye).add(axis.scale(distance));
            double opacity = 1 - smooth((age - SonicBlast.FLIGHT) / SonicBlast.FADE);
            draw(mc, center, axis, SonicBlast.radius(distance), age, opacity,
                    wave.getOwner() == camera.getEntity() && !camera.isDetached(), wave, mask);
        });
    }

    private static void draw(Minecraft mc, Vec3 center, Vec3 axis, double radius, double age, double intensity,
                             boolean first, SonicBlastEntity wave, Cover mask) {
        var main = mc.getMainRenderTarget();
        int width = Math.max(1, main.width / 2), height = Math.max(1, main.height / 2);
        if (buffer == null || buffer.width != width || buffer.height != height) {
            if (buffer != null) buffer.destroyBuffers();
            buffer = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            buffer.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            buffer.setClearColor(0, 0, 0, 0);
        }
        var side = right(axis);
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.setSampler("SceneColor", main.getColorTextureId());
        shader.setSampler("Cover", mask == null ? main.getDepthTextureId() : mask.sample(wave, axis, side));
        shader.safeGetUniform("Base").set((float) center.x, (float) center.y, (float) center.z, (float) radius);
        shader.safeGetUniform("Axis").set((float) axis.x, (float) axis.y, (float) axis.z, first ? 1f : 0f);
        shader.safeGetUniform("Right").set((float) side.x, (float) side.y, (float) side.z);
        shader.safeGetUniform("Motion").set((float) age, (float) intensity, wave == null ? 1f : 0f, 0f);
        buffer.clear(Minecraft.ON_OSX);
        buffer.bindWrite(true);
        try {
            quad(mc, SHELL);
        } finally {
            var weather = mc.levelRenderer.getWeatherTarget();
            (weather == null ? main : weather).bindWrite(true);
        }
        shader.setSampler("SceneDepth", buffer.getColorTextureId());
        shader.setSampler("SceneColor", buffer.getColorTextureId());
        shader.setSampler("Cover", buffer.getColorTextureId());
        shader.safeGetUniform("Motion").set(0f, 0f, 0f, 1f);
        quad(mc, BLEND);
    }

    private static void quad(Minecraft mc, RenderType type) {
        var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(type);
        out.addVertex(-1, -1, 0);
        out.addVertex(1, -1, 0);
        out.addVertex(1, 1, 0);
        out.addVertex(-1, 1, 0);
        buffers.endBatch(type);
    }
}
