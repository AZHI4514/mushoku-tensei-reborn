package com.azhi.mushoku.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Rock and chips use the same mineral texture. Adjacent cube faces share displaced edge positions. */
final class PillarMesh {
    static final PillarMesh ROCK = new PillarMesh(5);
    static final PillarMesh CHIP = new PillarMesh(1);
    private final List<Facet> facets = new ArrayList<>();

    private record Facet(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, float u, float v, float step) {}

    private PillarMesh(int n) {
        for (int axis = 0; axis < 3; axis++) {
            for (int sign : new int[]{-1, 1}) {
                for (int i = 0; i < n; ++i) for (int k = 0; k < n; ++k) {
                    double u = (2.0 * i - n) / n, v = (2.0 * k - n) / n;
                    double x = (2.0 * (i + 1) - n) / n, y = (2.0 * (k + 1) - n) / n;
                    var a = point(axis, sign, u, v);
                    var b = point(axis, sign, x, v);
                    var c = point(axis, sign, x, y);
                    var d = point(axis, sign, u, y);
                    var normal = c.subtract(a).cross(d.subtract(b)).normalize();
                    facets.add(new Facet(a, b, c, d, normal, (float) i / n, (float) k / n, 1f / n));
                }
            }
        }
    }

    private static Vec3 point(int axis, int sign, double u, double v) {
        var p = switch (axis) {
            case 0 -> new Vec3(sign, sign * u, v);
            case 1 -> new Vec3(v, sign, sign * u);
            default -> new Vec3(sign * u, v, sign);
        };
        double ripple = Math.sin(7 * p.x + 3 * p.y - 9 * p.z) * Math.cos(2 * p.x - 4 * p.y + 7 * p.z);
        return p.normalize().scale(.947 + .08 * ripple);
    }

    void draw(PoseStack.Pose pose, VertexConsumer out, int light) {
        for (Facet f : facets) {
            vertex(pose, out, light, f.a, f.normal, f.u, f.v);
            vertex(pose, out, light, f.b, f.normal, f.u + f.step, f.v);
            vertex(pose, out, light, f.c, f.normal, f.u + f.step, f.v + f.step);
            vertex(pose, out, light, f.d, f.normal, f.u, f.v + f.step);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, int light, Vec3 p, Vec3 n, float u, float v) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
