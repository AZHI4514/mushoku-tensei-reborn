package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.storm.StormPlan;
import com.azhi.mushoku.magic.core.storm.StormWind;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** Render types of the cumulonimbus. Subclasses vanilla RenderType only to reach its protected state shards. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class StormRenderTypes extends RenderType {
    static final ResourceLocation CLOUD_TEXTURE = texture("cloud");
    static final ResourceLocation SCORCH_TEXTURE = texture("scorch");
    private static ShaderInstance cloudShader;
    private static TextureTarget volume;
    private static ShaderInstance weatherShader;
    private static ShaderInstance gustShader;
    private static VertexBuffer rainCells, leafCells;
    private static final int LEAF_GRID = 48, LEAF_LAYERS = 6;
    private static final int FULL_STEPS = 36, DISTANT_STEPS = 18;

    private StormRenderTypes() {
        super("mushoku_storm_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "textures/storm/" + name + ".png");
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "cumulonimbus_cloud"), DefaultVertexFormat.POSITION),
                shader -> cloudShader = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "storm_weather"), DefaultVertexFormat.POSITION),
                shader -> weatherShader = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "storm_gust"), DefaultVertexFormat.POSITION),
                shader -> gustShader = shader);
    }

    static void releaseVolume() {
        if (volume != null) volume.destroyBuffers();
        volume = null;
        if (rainCells != null) rainCells.close();
        if (leafCells != null) leafCells.close();
        rainCells = leafCells = null;
    }

    static String volumeMetrics() {
        return " volume=" + (volume == null ? "off" : volume.width + "x" + volume.height)
                + " maxSteps=" + FULL_STEPS + "/" + DISTANT_STEPS;
    }

    /** Integrate the deck and the vapour beneath it against the same scene depth. */
    static void cloud(MultiBufferSource.BufferSource buffers, ClientStorm.View v, Vec3 camera,
                      double intensity, boolean full, StormPlan.Cloud cloud, LightningCore core,
                      double elapsed, double age, StormWind wind, double vapour) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        int width = Math.max(1, (main.width + 3) / 4), height = Math.max(1, (main.height + 3) / 4);
        if (volume == null || volume.width != width || volume.height != height) {
            releaseVolume();
            volume = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            volume.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            volume.setClearColor(0, 0, 0, 0);
        }
        var shader = cloudShader;
        windFlow(shader, v, wind, vapour);
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.safeGetUniform("Wind").set((float)wind.deckTurn(), (float)wind.billowTurn(),
                (float)wind.trailTurn(), (float)cloud.windStrength());
        float spread = (float)cloud.spread();
        shader.safeGetUniform("CloudCenter").set((float) (v.cx - camera.x), (float) (v.base - camera.y),
                (float) (v.cz - camera.z), (float) cloud.radius(v.plan.params()));
        shader.safeGetUniform("CloudShape").set((float) (v.top - v.base) * spread,
                (float) ((v.base - v.wall) * cloud.wallDrop()), (float) (cloud.opacity() * v.visibility(camera)), full ? FULL_STEPS : DISTANT_STEPS);
        float convergence = v.state.retiredAt() < 0 ? (float) v.plan.convergence(age) : 0f;
        shader.safeGetUniform("CloudMotion").set((float)elapsed / 20f, (float)(v.state.seed() & 4095) / 4096f,
                v.plan.hush(age) ? 1f - 0.3f * convergence : 1f, 0f);
        float flash = intensity > 0 ? (float) (intensity * v.plan.finale().kind().strength) : 0f;
        shader.safeGetUniform("Finale").set(convergence, flash);
        shader.safeGetUniform("SquallRain").set(v.plan.params().rainOnly() ? (float) v.plan.rain(age) : 0f);
        shader.safeGetUniform("LightningCore").set((float) core.y(), (float) core.radius());
        volume.clear(Minecraft.ON_OSX);
        volume.bindWrite(true);
        try {
            quad(buffers.getBuffer(CLOUD));
            buffers.endBatch(CLOUD);
        } finally {
            var weather = Minecraft.getInstance().levelRenderer.getWeatherTarget();
            (weather == null ? main : weather).bindWrite(true);
        }
        // The depth texture is no longer sampled while its framebuffer is bound for writing.
        shader.setSampler("SceneDepth", volume.getColorTextureId());
        shader.safeGetUniform("CloudMotion").set(0f, 0f, 0f, 1f);
        quad(buffers.getBuffer(COMPOSITE));
        buffers.endBatch(COMPOSITE);
    }

    private static void quad(VertexConsumer out) {
        out.addVertex(-1, -1, 0);
        out.addVertex(1, -1, 0);
        out.addVertex(1, 1, 0);
        out.addVertex(-1, 1, 0);
    }

    /** A single quad integrates only the portion of each ray inside the cloud and in front of terrain. */
    private static final RenderType CLOUD = volumePass("mushoku_cumulonimbus_cloud", false);
    private static final RenderType COMPOSITE = volumePass("mushoku_cumulonimbus_composite", true);

    private static RenderType volumePass(String name, boolean composite) {
        return create(name, DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> cloudShader))
                    .setTextureState(new TextureStateShard(CLOUD_TEXTURE, true, false))
                    .setTransparencyState(composite ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .createCompositeState(false));
    }

    private static final RenderType WEATHER = weatherPass("mushoku_storm_weather", new ShaderStateShard(() -> weatherShader));
    private static final RenderType GUST = weatherPass("mushoku_storm_gust", new ShaderStateShard(() -> gustShader));

    private static RenderType weatherPass(String name, ShaderStateShard shader) {
        return create(name, DefaultVertexFormat.POSITION,
            VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                    .setShaderState(shader)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    }

    private static VertexBuffer weatherCells(int width, int layers, int levels) {
        var mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        try (var bytes = new ByteBufferBuilder(levels * width * width * layers * 4 * 12)) {
            var builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            for (int lod = 0; lod < levels; lod++)
                for (int column = 0; column < width; column++)
                    for (int layer = 0; layer < layers; layer++)
                        for (int row = 0; row < width; row++)
                            for (int corner = 0; corner < 4; corner++)
                                builder.addVertex(column - width / 2, layer - layers / 2, row - width / 2 + lod * width);
            mesh.bind();
            mesh.upload(builder.buildOrThrow());
        } finally {
            VertexBuffer.unbind();
        }
        return mesh;
    }

    static void weather(ClientStorm.View v, Vec3 camera, double age, double rain, double radius, StormWind wind) {
        if (rainCells == null) rainCells = weatherCells(16, 16, 8);
        var shader = weatherShader;
        shader.setSampler("Surface", v.surface.texture());
        WEATHER.setupRenderState();
        rainCells.bind();
        try {
            shader.safeGetUniform("Squall").set(v.plan.params().rainOnly() ? 1f : 0f);
            shader.safeGetUniform("RainFall").set((float)v.plan.rainFall(age));
            shader.safeGetUniform("Center").set((float)(v.cx - camera.x), (float)(v.base - camera.y),
                    (float)(v.cz - camera.z), (float)radius);
            shader.safeGetUniform("Weather").set(v.surface.baseHeight(), (float)(v.ground - v.base),
                    (float)rain, (float)(v.state.seed() & 65535) + (float)wind.travel());
            rainCells.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
        } finally {
            VertexBuffer.unbind();
            WEATHER.clearRenderState();
        }
    }

    private static void windFlow(ShaderInstance shader, ClientStorm.View v, StormWind wind, double intensity) {
        // Far or nearly faded clouds may not have allocated a surface texture.
        boolean active = intensity > 0.002;
        shader.setSampler("Surface", active ? v.surface.texture() : 0);
        shader.safeGetUniform("Ground").set(v.surface.baseHeight(), (float) (v.ground - v.base));
        double heading = StormWind.heading(v.state.seed());
        shader.safeGetUniform("Gust").set(active ? (float) intensity : 0f, (float) wind.travel(),
                (float) Math.cos(heading), (float) -Math.sin(heading));
    }

    static void leaves(ClientStorm.View v, Vec3 camera, double intensity, StormWind wind, double activation) {
        if (leafCells == null) leafCells = weatherCells(LEAF_GRID, LEAF_LAYERS, 2);
        float density = switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0f;
            case DECREASED -> 0.55f;
            case MINIMAL -> 0.25f;
        };
        var shader = gustShader;
        windFlow(shader, v, wind, intensity);
        shader.safeGetUniform("Center").set((float) (v.cx - camera.x), (float) (v.base - camera.y),
                (float) (v.cz - camera.z), (float) v.plan.params().radius());
        GUST.setupRenderState();
        try {
            shader.safeGetUniform("Layer").set((float) LEAF_GRID, density, (float) LEAF_LAYERS, (float) activation);
            leafCells.bind();
            leafCells.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
        } finally {
            VertexBuffer.unbind();
            GUST.clearRenderState();
        }
    }

    /** Translucent scorch marks. */
    static final Function<ResourceLocation, RenderType> SHEET = Util.memoize(texture -> create(
            "mushoku_cumulonimbus_sheet", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1 << 18, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                    .setTextureState(new TextureStateShard(texture, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .createCompositeState(false)));

    /** Additive glow for lightning channels, ground flashes and the shockwave: hidden by what stands in front. */
    static final RenderType GLOW = create("mushoku_cumulonimbus_glow", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 1 << 18, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    /** Screen-filling darkening under the storm: drawn on a small box round the camera, ignoring depth. */
    static final RenderType SHADE = create("mushoku_cumulonimbus_shade", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .createCompositeState(false));

    /** Screen-filling additive flash. */
    static final RenderType FLASH = create("mushoku_cumulonimbus_flash", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .createCompositeState(false));
}
