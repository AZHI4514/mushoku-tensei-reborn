package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;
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

/** A closed surface around the launch axis, with an independent, moving water texture. */
@EventBusSubscriber(modid = Mushoku.MOD_ID, value = Dist.CLIENT)
public final class WaterJetMesh extends RenderType {
    private static ShaderInstance shader;
    private static final RenderType TYPE = create("water_cannon", DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS, 131072, false, false, CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private WaterJetMesh() {
        super("jet_unused", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Mushoku.MOD_ID, "water_cannon"), DefaultVertexFormat.POSITION_TEX_COLOR),
                instance -> shader = instance);
    }

    private static final int SIDES = 20;
    private static final double DA = Math.PI * 2 / SIDES;

    static Vec3 cross(Vec3 axis) {
        return axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
    }

    /** Coordinates relative to the camera. The same material wraps the compressing palm and released jet. */
    static void draw(Vec3 start, Vec3 tip, double radius, double age, double opacity, boolean palm, boolean local) {
        double length = start.distanceTo(tip);
        if (shader == null || opacity < .01 || radius < .005 || length < .01) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        shader.safeGetUniform("Motion").set((float) age * .05f, (float) opacity, local ? 1f : 0f, palm ? 1f : 0f);
        var out = buffers.getBuffer(TYPE);
        var axis = tip.subtract(start).normalize();
        var x = cross(axis);
        var y = axis.cross(x);
        Vec3[] radial = new Vec3[SIDES], last = new Vec3[SIDES], ring = new Vec3[SIDES];
        for (int i = 0; i < SIDES; ++i)
            radial[i] = x.scale(Math.cos(i * DA)).add(y.scale(Math.sin(i * DA)));
        int sections = Math.max(12, (int) Math.ceil(length * 5));
        double previous = 0, oldFoam = 0;
        for (int k = 0; k <= sections; ++k) {
            double t = (double) k / sections, s = t * length;
            double nozzle = smooth(s / (local ? 2.3 : 1.15));
            double cap = Math.clamp((length - s) / radius, 0, 1);
            double profile = palm ? Math.sqrt(4 * t * (1 - t))
                    : (.16 + .84 * nozzle) * Math.sqrt(cap * (2 - cap));
            double foam = palm ? .36 * Math.sin(Math.PI * t) : 1 - smooth(cap);
            Vec3 center = start.add(axis.scale(s));
            for (int i = 0; i < SIDES; i++) {
                double a = i * DA;
                double swell = .052 * Math.sin(3*a + 3*s - age * .82)
                        + .035 * Math.cos(5*a - 4.3*s + age * 1.28);
                ring[i] = center.add(radial[i].scale(radius * profile * (1 + swell)));
            }
            if (k > 0) for (int i = 0; i < SIDES; ++i) {
                int next = (i + 1) % SIDES;
                vertex(out, last[i], previous, i, radial[i], oldFoam);
                vertex(out, ring[i], s, i, radial[i], foam);
                vertex(out, ring[next], s, i + 1, radial[next], foam);
                vertex(out, last[next], previous, i + 1, radial[next], oldFoam);
            }
            var temp = last;
            last = ring;
            ring = temp;
            previous = s;
            oldFoam = foam;
        }
        buffers.endBatch(TYPE);
    }

    private static void vertex(VertexConsumer out, Vec3 p, double s, int i, Vec3 n, double foam) {
        out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv((float) s, (float) (DA * i))
                .setColor((int) (127.5 * (1 + n.x)), (int) (127.5 * (1 + n.y)), (int) (127.5 * (1 + n.z)),
                        (int) (255 * foam));
    }
}
