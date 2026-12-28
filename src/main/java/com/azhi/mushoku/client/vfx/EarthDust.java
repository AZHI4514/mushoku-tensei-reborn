package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.earth.EarthMotion;
import com.azhi.mushoku.magic.core.earth.FortressPlan.Column;
import com.azhi.mushoku.magic.core.earth.LancePlan;
import com.azhi.mushoku.magic.runtime.EarthRise;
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

/** A half-resolution volume around the actual rising edges, depth-clipped before composition. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class EarthDust extends RenderType {
    private static final int HALF = 11, SIDE = 2 * HALF + 1;
    private static DynamicTexture terrain;
    private static TextureTarget target;
    private static ShaderInstance shader;
    private static final RenderType VOLUME = pass(false), COMPOSITE = pass(true);

    private EarthDust() {
        super("earth_unused", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "earth_dust"), DefaultVertexFormat.POSITION),
                instance -> shader = instance);
    }

    private static RenderType pass(boolean composite) {
        return create("earth_dust_" + (composite ? "composite" : "volume"), DefaultVertexFormat.POSITION,
                VertexFormat.Mode.QUADS, 1024, false, false, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> shader))
                        .setTransparencyState(composite ? TRANSLUCENT_TRANSPARENCY : NO_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    /** Precompute the closest grounded column at each grid point once per view. */
    static final class Surface {
        private final Column[] nearest = new Column[SIDE * SIDE];
        private final int[] profile = new int[SIDE * SIDE];

        Surface(EarthRise rise) {
            var right = rise.facing().getClockWise();
            for (int i = 0; i < nearest.length; i++) {
                int x = i % SIDE - HALF, z = i / SIDE - HALF;
                double best = Double.MAX_VALUE;
                for (var c : rise.columns()) {
                    if (c.roof()) continue;
                    int dx = x * right.getStepX() + z * right.getStepZ() - c.x();
                    int dz = x * rise.facing().getStepX() + z * rise.facing().getStepZ() - c.z();
                    int sq = dx * dx + dz * dz;
                    if (sq < best) {
                        nearest[i] = c;
                        best = sq;
                    }
                }
                // ABGR bytes: ground and horizontal distance in sixteenths of a block.
                profile[i] = 0xff000000 | (Math.min(255, (int) Math.round(Math.sqrt(best) * 16)) << 8)
                        | ((nearest[i].bottom() + 4) * 16);
            }
        }

        void upload(EarthRise rise, double progress) {
            if (terrain == null) terrain = new DynamicTexture(SIDE, SIDE, true);
            var pixels = terrain.getPixels();
            for (int i = 0; i < nearest.length; i++) {
                var c = nearest[i];
                double height = Math.min(7, rise.stem() + rise.lift(c, progress));
                pixels.setPixelRGBA(i % SIDE, i / SIDE, profile[i] | ((int) Math.round(height * 16) << 16));
            }
            terrain.upload();
            terrain.setFilter(true, false);
        }
    }

    static void release() {
        if (terrain != null) terrain.close();
        if (target != null) target.destroyBuffers();
        terrain = null;
        target = null;
    }

    static void draw(Minecraft mc, Vec3 camera, EarthRise rise, Surface surface, double age, double fade) {
        var dust = EarthMotion.dust(age, rise.motionTicks());
        if ((dust.force() + dust.haze()) * fade < .002 && (rise.stem() == 0 || age >= 10)) return;
        var main = mc.getMainRenderTarget();
        int w = Math.max(1, main.width / 2), h = Math.max(1, main.height / 2);
        if (target == null || w != target.width || h != target.height) {
            release();
            target = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            target.setClearColor(0, 0, 0, 0);
        }
        surface.upload(rise, rise.progress(age) * fade);
        var foot = rise.origin().below(rise.stem());
        Vec3 origin = Vec3.atBottomCenterOf(foot).subtract(camera);
        var buffers = mc.renderBuffers().bufferSource();
        shader.setSampler("Terrain", terrain.getId());
        shader.setSampler("SceneDepth", main.getDepthTextureId());
        shader.safeGetUniform("Base").set((float) origin.x, (float) origin.y, (float) origin.z, (float) HALF);
        double force = dust.force(), growth = dust.growth();
        if (rise.stem() > 0) {
            // Blend the previous kick through the seam. Keep the wind and noise in
            // the same coordinate system instead of restarting at each seam.
            double blend = Math.clamp(1 - age / 10, 0, 1);
            force += EarthMotion.dust(rise.motionTicks(), rise.motionTicks()).force() * blend;
            growth = Math.max(growth, .7 * blend);
        }
        shader.safeGetUniform("Dust").set((float) (force * fade * (rise.lance() ? .62 : 1)), (float) growth,
                (float) dust.front(), (float) (dust.haze() * fade));
        float light = .34f + .66f * mc.level.getMaxLocalRawBrightness((rise.lance() ? foot.west() : foot).above(8)) / 15f;
        long seed = rise.lance() ? foot.asLong() : rise.id().getLeastSignificantBits();
        double elapsed = age + rise.stem() / LancePlan.HEIGHT * rise.motionTicks();
        shader.safeGetUniform("Motion").set((float) elapsed / 20, (float) (seed & 255), light, 0f);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        try {
            quad(buffers, VOLUME);
        } finally {
            var weather = mc.levelRenderer.getWeatherTarget();
            (weather == null ? main : weather).bindWrite(true);
        }
        shader.setSampler("SceneDepth", target.getColorTextureId());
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
