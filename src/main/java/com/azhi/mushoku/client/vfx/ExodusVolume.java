package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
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

/** Depth-clipped fire. In the sea pass the profile stores the height of real, synchronized fire cells. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class ExodusVolume extends RenderType {
    private static final RenderType VOLUME = pass(false), COMPOSITE = pass(true);
    private static ShaderInstance shader;
    private static TextureTarget target;

    private ExodusVolume() {
        super("exodus_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "exodus_flame"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    private static RenderType pass(boolean composite) {
        return create("exodus_flame_" + (composite ? "composite" : "volume"), DefaultVertexFormat.POSITION,
                VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> shader))
                        .setTransparencyState(composite ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    static void release() {
        if (target != null) target.destroyBuffers();
        target = null;
    }

    static void draw(Minecraft mc, Vec3 origin, double radius, double age, Vec3 axis, double tail,
                     int seed, double strength, DynamicTexture surface) {
        if (shader == null || strength <= .001 || radius <= .001) return;
        var main = mc.getMainRenderTarget();
        int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
        if (target == null || w != target.width || h != target.height) {
            release();
            target = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            target.setClearColor(0, 0, 0, 0);
        }
        var buffers = mc.renderBuffers().bufferSource();
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.setSampler("Profile", surface == null ? main.getDepthTextureId() : surface.getId());
        shader.safeGetUniform("Base").set((float) origin.x, (float) origin.y, (float) origin.z, (float) radius);
        shader.safeGetUniform("Axis").set((float) axis.x, (float) axis.y, (float) axis.z, (float) tail);
        shader.safeGetUniform("Motion").set((float) age / 20, (float) seed, (float) strength, 0f);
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
