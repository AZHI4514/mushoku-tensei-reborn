package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ClientChant;
import com.azhi.mushoku.client.FirstPersonCastEffects;
import com.azhi.mushoku.magic.core.CastingPose;
import com.azhi.mushoku.magic.core.Tornado;
import com.azhi.mushoku.magic.runtime.CastAnchor;
import com.azhi.mushoku.magic.runtime.TornadoView;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Local palm preview and the single Overworld funnel. Both use scene depth, including in first person. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ClientTornado extends RenderType {
    private static final double RADIUS = 19;
    private static ShaderInstance shader;
    private static TextureTarget target;
    private static final RenderType VOLUME = pass(false), COMPOSITE = pass(true);
    private static Wind wind;

    private ClientTornado() {
        super("tornado_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "tornado"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        if (wind != null) Minecraft.getInstance().getSoundManager().stop(wind);
        wind = null;
        release();
    }

    private static final class Wind extends AbstractTickableSoundInstance {
        private Wind() {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = .01f;
        }

        @Override public void tick() {
            var mc = Minecraft.getInstance();
            var sky = TornadoView.of(mc.level);
            if (!sky.active()) {
                stop();
                return;
            }
            double age = mc.level.getGameTime() - sky.born();
            double dist = mc.gameRenderer.getMainCamera().getPosition().distanceTo(sky.origin().add(0, 6, 0));
            volume = (float) (.51 * CastingPose.smooth(1 - dist / 64) * fade(age));
            pitch = (float) (.79 + .065 * Math.sin(age * .071));
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (TornadoView.of(mc.level).active() && (wind == null || wind.isStopped())) {
            wind = new Wind();
            mc.getSoundManager().play(wind);
        }
    }

    private static double fade(double age) {
        return CastingPose.smooth(age / 15) * CastingPose.smooth((Tornado.LIFETIME - age) / 32);
    }

    // The sign of style distinguishes a preview from a paid cast.
    private record Cloud(Vec3 base, double radius, double height, double age, float style, float fade) {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || shader == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = event.getCamera();
        var eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var clouds = new ArrayList<Cloud>();
        for (var player : mc.level.players()) {
            double progress = ClientChant.tornadoProgress(player, partial);
            if (progress <= 0 || player.isInvisibleTo(mc.player) || player.isSpectator()) continue;
            boolean first = player == camera.getEntity() && !camera.isDetached();
            if (first && !FirstPersonCastEffects.localView()) continue;
            var palm = first ? FirstPersonCastEffects.projectedWorldPalm(event, partial)
                    : CastAnchor.hand(player, partial, ClientChant.pose(player, partial));
            double radius = (first ? .14 : .24) * CastingPose.smooth(progress * 6);
            if (radius < .003) continue;
            var up = first ? new Vec3(camera.getUpVector()) : new Vec3(0, 1, 0);
            var base = palm.add(player.getViewVector(partial).scale(radius)).add(up.scale(radius * 1.17))
                    .subtract(0, radius, 0);
            clouds.add(new Cloud(base, radius, radius * 2, progress * ClientChant.duration(player), -1, 1));
        }
        var sky = TornadoView.of(mc.level);
        if (sky.active() && sky.origin().closerThan(eye, 160)) {
            double age = mc.level.getGameTime() - sky.born() + partial;
            float alpha = (float) (fade(age) * CastingPose.smooth((160 - sky.origin().distanceTo(eye)) / 32));
            float style = switch (sky.mode()) {
                case CLEAR -> 1;
                case THUNDER -> 2;
                case SNOW -> 3;
                default -> 0;
            };
            if (alpha > 0) clouds.add(new Cloud(sky.origin(), RADIUS, 24, age, style, alpha));
        }
        if (clouds.isEmpty()) {
            if (target != null) release();
            return;
        }
        clouds.sort(Comparator.comparingDouble((Cloud c) -> c.base.distanceToSqr(eye)).reversed());
        for (var cloud : clouds) {
            double r = cloud.radius;
            var bounds = new AABB(cloud.base.add(-r, 0, -r), cloud.base.add(r, cloud.height, r));
            if (event.getFrustum().isVisible(bounds)) volume(mc, eye, cloud);
        }
    }

    private static RenderType pass(boolean composite) {
        return create("tornado_" + (composite ? "composite" : "volume"), DefaultVertexFormat.POSITION,
                VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> shader))
                        .setTransparencyState(composite ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    private static void release() {
        if (target != null) target.destroyBuffers();
        target = null;
    }

    private static void volume(Minecraft mc, Vec3 camera, Cloud cloud) {
        var main = mc.getMainRenderTarget();
        int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
        if (target == null || w != target.width || h != target.height) {
            release();
            target = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            target.setClearColor(0, 0, 0, 0);
        }
        var buffers = mc.renderBuffers().bufferSource();
        var origin = cloud.base.subtract(camera);
        float light = cloud.style < 0 ? 1 : .57f + .43f * mc.level.getMaxLocalRawBrightness(
                BlockPos.containing(cloud.base).above(2)) / 15f;
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.safeGetUniform("Vortex").set((float) origin.x, (float) origin.y, (float) origin.z, (float) cloud.radius);
        shader.safeGetUniform("Wind").set((float) (cloud.age / 20), (float) cloud.height, cloud.style, light);
        shader.safeGetUniform("Opacity").set(cloud.fade);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        try {
            quad(buffers, VOLUME);
        } finally {
            var weather = mc.levelRenderer.getWeatherTarget();
            (weather == null ? main : weather).bindWrite(true);
        }
        shader.setSampler("SceneDepth", target.getColorTextureId());
        shader.safeGetUniform("Opacity").set(-1f);
        quad(buffers, COMPOSITE);
    }

    private static void quad(MultiBufferSource.BufferSource buffers, RenderType type) {
        var out = buffers.getBuffer(type);
        out.addVertex(-1, -1, 0);
        out.addVertex(1, -1, 0);
        out.addVertex(1, 1, 0);
        out.addVertex(-1, 1, 0);
        buffers.endBatch(type);
    }
}
