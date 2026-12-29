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

/** World-space cutting edge. A narrow bevel, two receding faces and the wake share the edge UV. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class SliceMesh extends RenderType {
    private static ShaderInstance shader;
    private static final RenderType TYPE = create("flame_slice", DefaultVertexFormat.POSITION_TEX,
            VertexFormat.Mode.QUADS, 8192, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private SliceMesh() {
        super("slice_unused", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "flame_slice"), DefaultVertexFormat.POSITION_TEX),
                instance -> shader = instance);
    }

    static Vec3 vec(Vector v) { return new Vec3(v.x(), v.y(), v.z()); }

    static void draw(Vec3 origin, FlameSlice.Edge edge, double scale, double age, int seed,
                     double opacity, double cooling, double trail) {
        if (shader == null || opacity < .01 || scale < .005) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        shader.safeGetUniform("Motion").set((float) age * .05f, (float) (seed & 255), (float) opacity, (float) cooling);
        var out = buffers.getBuffer(TYPE);
        var forward = vec(edge.forward()).scale(scale);
        var normal = vec(edge.normal()).scale(scale);
        Vec3 wake = forward.scale(-1.45 * trail);
        var a = origin.add(vec(edge.offset(-1)).scale(scale));
        for (int i = 1; i <= FlameSlice.SECTIONS; i++) {
            float u = 2f * i / FlameSlice.SECTIONS - 1;
            float last = u - 2f / FlameSlice.SECTIONS;
            var b = origin.add(vec(edge.offset(u)).scale(scale));
            // Fold the wake away from the viewer's line of fire. Keep the leading bevel
            // visible even when viewed exactly along the shot or perpendicular to it.
            face(out, a, b, last, u, wake.add(normal.scale(.27)), 0, 1);
            face(out, a, b, last, u, wake.subtract(normal.scale(.24)), 0, 1);
            face(out, a, b, last, u, normal.scale(.62).subtract(forward.scale(.26 * trail)), -.45f, 1);
            a = b;
        }
        buffers.endBatch(TYPE);
    }

    private static void face(VertexConsumer out, Vec3 a, Vec3 b, float u0, float u1, Vec3 side, float low, float high) {
        vertex(out, a, u0, side, low);
        vertex(out, b, u1, side, low);
        vertex(out, b, u1, side, high);
        vertex(out, a, u0, side, high);
    }

    private static void vertex(VertexConsumer out, Vec3 edge, float u, Vec3 side, float v) {
        double width = v * (1 - .91 * u * u);
        out.addVertex((float) (edge.x + width * side.x), (float) (edge.y + width * side.y),
                (float) (edge.z + width * side.z)).setUv(u, v);
    }
}
