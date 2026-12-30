package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.fire.FlameSlice;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** A curved pressure front, its two trailing surfaces and a rolling, split wake. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class WindBladeMesh extends RenderType {
    private static ShaderInstance shader;
    private static final RenderType TYPE = create("sonic_boom", DefaultVertexFormat.POSITION_TEX,
            VertexFormat.Mode.QUADS, 8192, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private WindBladeMesh() {
        super("wind_unused", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "sonic_boom"), DefaultVertexFormat.POSITION_TEX),
                instance -> shader = instance);
    }

    static Vec3 vec(Vector v) { return new Vec3(v.x(), v.y(), v.z()); }

    static void draw(Vec3 origin, FlameSlice.Edge edge, double scale, double age, int seed,
                     double opacity, double dispersion, double trail) {
        if (shader == null || opacity < .01 || scale < .005) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        shader.safeGetUniform("Motion").set((float) age * .05f, (float) (seed & 255),
                (float) opacity, (float) dispersion);
        var out = buffers.getBuffer(TYPE);
        var forward = vec(edge.forward()).scale(scale);
        var normal = vec(edge.normal()).scale(scale);
        // Taper both ends, with the crest at the swept edge and the filaments rolling behind it.
        for (int layer = 0; layer < 3; layer++) {
            for (int i = 0; i < FlameSlice.SECTIONS; i++) {
                double u = 2.0 * i / FlameSlice.SECTIONS - 1;
                double next = 2.0 * (i + 1) / FlameSlice.SECTIONS - 1;
                var a = origin.add(vec(edge.offset(u)).scale(scale)).add(crest(normal, layer, u));
                var b = origin.add(vec(edge.offset(next)).scale(scale)).add(crest(normal, layer, next));
                var left = wake(forward, normal, layer, u, age, dispersion, trail);
                var right = wake(forward, normal, layer, next, age, dispersion, trail);
                vertex(out, a, left, u, -.36f);
                vertex(out, b, right, next, -.36f);
                vertex(out, b, right, next, 1);
                vertex(out, a, left, u, 1);
            }
        }
        buffers.endBatch(TYPE);
    }

    // Viewed down the line of fire a horizontal arc projects to a straight line.
    // Curl the upper lip over the cutting plane. The lower face stays on the hit line.
    private static Vec3 crest(Vec3 normal, int layer, double u) {
        return layer == 2 ? Vec3.ZERO : normal.scale((.22 + .09 * u) * (1 - u * u));
    }

    private static Vec3 wake(Vec3 forward, Vec3 normal, int layer, double u, double age, double fade, double trail) {
        double width = 1 - .94 * u * u;
        if (layer == 0) return normal.scale(.52 * width).add(forward.scale(-.16 * width));
        double roll = .12 * Math.sin(5 * u - age * .41);
        return forward.scale(-1.58 * trail * width).add(normal.scale(width * (roll
                + (layer == 1 ? .34 : -.34) * (1 + fade))));
    }

    private static void vertex(VertexConsumer out, Vec3 p, Vec3 width, double u, float v) {
        out.addVertex((float) (p.x + width.x * v), (float) (p.y + width.y * v),
                (float) (p.z + width.z * v)).setUv((float) u, v);
    }
}
