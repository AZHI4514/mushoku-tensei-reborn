package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A split basalt-like core and tapered ochre spines. One opaque batch for the whole thicket. */
record HedgehogMesh(PoseStack.Pose pose, VertexConsumer out, int light) {
    static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/entity/earth_hedgehog.png");
    static final RenderType TYPE = RenderType.entityCutoutNoCull(SKIN);

    void stone(Vec3 centre, double radius, double turn) {
        if (radius < .002) return;
        Vec3 top = centre.add(.13 * radius, radius, 0);
        Vec3 bottom = centre.add(-.1 * radius, -.95 * radius, 0);
        Vec3 a = null, b = null;
        for (int j = 0; j <= 7; j++) {
            int i = j % 7;
            double angle = turn + Math.TAU * i / 7;
            double r = radius * (.94 + .09 * Math.sin(i * 2.6));
            Vec3 hi = centre.add(r * Math.cos(angle), radius * (.39 + .14 * Math.cos(4 * i)), r * Math.sin(angle));
            Vec3 lo = centre.add(.94 * r * Math.cos(angle + .23), -radius * (.46 + .13 * Math.sin(3 * i)),
                    .94 * r * Math.sin(angle + .23));
            if (a != null) {
                face(a, top, top, hi, .34f, .03f, 255);
                face(b, a, hi, lo, .72f, .34f, 210 + i % 3 * 19);
                face(bottom, b, lo, bottom, .99f, .72f, 190);
            }
            a = hi;
            b = lo;
        }
    }

    void spike(Vec3 root, Vec3 axis, double radius, double growth, double roll) {
        if (growth < .005) return;
        Vec3 tip = root.add(axis.scale(growth));
        Vec3 shoulder = root.lerp(tip, .32);
        Vec3 base = root.add(0, -.045, 0);
        double width = radius * Math.sqrt(growth);
        Vec3 lastBase = null, lastEdge = null;
        for (int i = 0; i <= 6; i++) {
            double angle = roll + i * Math.PI / 3;
            double r = width * (i % 2 == 0 ? 1 : .89);
            Vec3 spoke = new Vec3(r * Math.cos(angle), 0, r * Math.sin(angle));
            var edge = shoulder.add(spoke.scale(.69 + .12 * Math.cos(2 * angle)));
            var corner = base.add(spoke);
            if (lastBase != null) {
                int shade = 222 + (i % 3) * 15;
                face(lastBase, lastEdge, edge, corner, .99f, .65f, shade - 24);
                face(lastEdge, tip, tip, edge, .65f, .01f, shade);
            }
            lastBase = corner;
            lastEdge = edge;
        }
    }

    private void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float v, float w, int tint) {
        // The sides use degenerate quads at each point. The diagonals still span the facet.
        Vec3 normal = c.subtract(a).cross(d.subtract(b)).normalize();
        vertex(a, normal, .01f, v, tint);
        vertex(b, normal, .01f, w, tint);
        vertex(c, normal, .99f, w, tint);
        vertex(d, normal, .99f, v, tint);
    }

    private void vertex(Vec3 p, Vec3 n, float u, float v, int tint) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(tint, tint, tint, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
