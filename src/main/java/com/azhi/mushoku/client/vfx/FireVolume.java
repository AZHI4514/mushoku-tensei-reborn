package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.fire.FireRing;
import com.azhi.mushoku.magic.core.fire.Flamethrower;
import com.azhi.mushoku.magic.runtime.FlamethrowerEntity;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** Fire spells share one half-resolution volume target and composite up to scene depth. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class FireVolume extends RenderType {
    private static final RenderType VOLUME = pass(false), COMPOSITE = pass(true);
    private static ShaderInstance shader;
    private static TextureTarget target;
    private static DynamicTexture profile;
    private static DynamicTexture fanProfile;

    private FireVolume() {
        super("fire_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "burning_place"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    private static RenderType pass(boolean composite) {
        return create("burning_place_" + (composite ? "composite" : "volume"), DefaultVertexFormat.POSITION,
                VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> shader))
                        .setTransparencyState(composite ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    static void release() {
        if (target != null) target.destroyBuffers();
        if (profile != null) profile.close();
        if (fanProfile != null) fanProfile.close();
        fanProfile = null;
        target = null;
        profile = null;
    }

    static void draw(Minecraft mc, Vec3 origin, double radius, double age, FireRing.Flame fire, boolean first,
                     int seed, float[] distances) {
        draw(mc, origin, radius, age, fire, first, seed, distances, distances == null ? 1 : 0, Vec3.ZERO);
    }

    static void warmth(Minecraft mc, Vec3 palm, double radius, double age, double heat, boolean first, int seed) {
        draw(mc, palm, radius, age, new FireRing.Flame(0, heat, heat), first, seed, null, 5, Vec3.ZERO);
    }

    static void orb(Minecraft mc, Vec3 origin, double radius, double age, int seed, Vec3 trail) {
        draw(mc, origin, radius, age, new FireRing.Flame(0, 0, 1), false, seed, null, 2, trail);
    }

    static void fireball(Minecraft mc, Vec3 origin, double radius, double age, int seed, Vec3 trail, double opacity) {
        // Shape 2 uses the unused ring burst channel to select Fireball's hotter core.
        draw(mc, origin, radius, age, new FireRing.Flame(1, 0, opacity), false, seed, null, 2, trail);
    }

    static void plume(Minecraft mc, Vec3 origin, double radius, double age, int seed, float[] distances, double opacity) {
        draw(mc, origin, radius, age, new FireRing.Flame(0, 0, opacity), false, seed, distances, 3, Vec3.ZERO);
    }

    static void fan(Minecraft mc, Vec3 origin, double age, int seed, float[] distances, double opacity,
                    FlamethrowerEntity.Aim axes, boolean first) {
        var forward = axes.forward();
        shader.safeGetUniform("Fan").set((float) forward.x, (float) forward.y, (float) forward.z,
                (float) (Flamethrower.distance(age) / Flamethrower.RANGE));
        var shape = new FireRing.Flame(Flamethrower.HALF_ANGLE, Flamethrower.RISE, opacity);
        draw(mc, origin, Flamethrower.RANGE, age, shape, first, seed, distances, 4, axes.right());
    }

    private static void draw(Minecraft mc, Vec3 origin, double radius, double age, FireRing.Flame fire, boolean first,
                             int seed, float[] distances, int shape, Vec3 trail) {
        var main = mc.getMainRenderTarget();
        int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
        if (target == null || w != target.width || h != target.height) {
            release();
            target = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            target.setClearColor(0, 0, 0, 0);
        }
        int profileId = main.getDepthTextureId();
        if (distances != null) {
            // Radial fields use a single row. The spray samples both azimuth and elevation.
            boolean fan = shape == 4;
            int width = fan ? ClientFlamethrower.COLUMNS : distances.length;
            var map = fan ? fanProfile : profile;
            if (map == null) {
                map = new DynamicTexture(width, distances.length / width, true);
                if (fan) fanProfile = map;
                else profile = map;
            }
            var pixels = map.getPixels();
            for (int i = 0; i < distances.length; ++i)
                pixels.setPixelRGBA(i % width, i / width, 0xff000000 | Math.round(255 * distances[i] / (float) radius));
            map.upload();
            map.setFilter(true, false);
            profileId = map.getId();
        }

        var buffers = mc.renderBuffers().bufferSource();
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.setSampler("Profile", profileId);
        shader.safeGetUniform("Base").set((float) origin.x, (float) origin.y, (float) origin.z, (float) radius);
        shader.safeGetUniform("Flame").set((float) fire.burst(), (float) fire.swell(), (float) fire.strength(), (float) seed);
        shader.safeGetUniform("Motion").set((float) age / 20, (float) shape, first ? 1f : 0f, 0f);
        shader.safeGetUniform("Trail").set((float) trail.x, (float) trail.y, (float) trail.z);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        try {
            quad(buffers, VOLUME);
        } finally {
            var weather = mc.levelRenderer.getWeatherTarget();
            (weather == null ? main : weather).bindWrite(true);
        }
        shader.setSampler("SceneDepth", target.getColorTextureId());
        shader.setSampler("Profile", target.getColorTextureId());
        shader.safeGetUniform("Motion").set(0f, 0f, 0f, 1f);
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
