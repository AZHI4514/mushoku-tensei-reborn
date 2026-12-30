package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.Mushoku;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Axial mesh for the rotating rock, its broken pressure rings and the air peeling off its flutes. */
record StoneCannonMesh(PoseStack.Pose pose, VertexConsumer out, int light, Vec3 axis, Vec3 right, Vec3 up) {
    static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/entity/earth_stone_cannon.png");
    static final RenderType STONE = RenderType.entityCutoutNoCull(SKIN);
    static final RenderType AIR = RenderType.entityTranslucent(SKIN);
    private static final int SIDES = 12;

    static StoneCannonMesh along(PoseStack.Pose pose, VertexConsumer out, int light, Vec3 axis) {
        var reference = Math.abs(axis.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        var right = reference.cross(axis).normalize();
        return new StoneCannonMesh(pose, out, light, axis, right, axis.cross(right));
    }

    Vec3 radial(double angle) {
        return right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
    }

    // Six raised ridges twist toward a hard point. The nose stays at the leading collision surface.
    void stone(Vec3 centre, double radius, double turn, double taper) {
        if (radius < .002) return;
        var nose = centre.add(axis.scale(radius));
        var back = centre.subtract(axis.scale(radius * (1 + taper)));
        Vec3 lastRim = null, lastWaist = null, lastBase = null;
        for (int i = 0; i <= SIDES; i++) {
            int side = i % SIDES;
            double angle = turn + side * Math.TAU / SIDES;
            double r = radius * (side % 2 == 0 ? 1 : .79);
            var rim = centre.add(radial(angle).scale(r * (.9 - .23 * taper)))
                    .add(axis.scale(radius * (.45 - .18 * taper)));
            var waist = centre.add(radial(angle - .54 * taper).scale(r))
                    .subtract(axis.scale(radius * (.29 + .48 * taper)));
            var base = back.add(radial(angle - .81 * taper).scale(r * .78)).add(axis.scale(.22 * radius));
            if (i > 0) {
                int tint = side % 2 == 0 ? 242 : 192;
                facet(lastRim, rim, nose, nose, .36f, .01f, tint + 12);
                facet(lastWaist, waist, rim, lastRim, .69f, .36f, tint);
                facet(lastBase, base, waist, lastWaist, .87f, .69f, tint - 20);
                facet(back, back, base, lastBase, .84f, .69f, tint - 34);
            }
            lastRim = rim;
            lastWaist = waist;
            lastBase = base;
        }
    }

    private void facet(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float bottom, float top, int shade) {
        var n = c.subtract(a).cross(d.subtract(b)).normalize();
        int colour = 0xff000000 | shade * 0x010101;
        vertex(a, n, .02f, bottom, colour, light);
        vertex(b, n, .98f, bottom, colour, light);
        vertex(c, n, .98f, top, colour, light);
        vertex(d, n, .02f, top, colour, light);
    }

    void ring(Vec3 centre, double r, double width, double roll, double intensity) {
        if (intensity <= 0 || r < .01) return;
        Vec3 a = null, b = null;
        for (int i = 0; i <= 36; ++i) {
            var spoke = radial(roll + i * Math.TAU / 36);
            var inner = centre.add(spoke.scale(r));
            double wave = Math.sin(Math.PI * (i % 12) / 12);
            var outer = centre.add(spoke.scale(r + width * wave)).subtract(axis.scale(width * .65));
            if (i % 12 > 1) ribbon(a, b, outer, inner, intensity * wave);
            a = inner;
            b = outer;
        }
    }

    void wake(Vec3 centre, double length, double roll) {
        if (length <= .15) return;
        for (int i = 0; i < 6; i++) {
            double angle = roll + i * Math.TAU / 6;
            var nose = centre.add(radial(angle).scale(.21));
            var tail = centre.subtract(axis.scale(length * (1 - .09 * i)));
            Vec3 a = nose, b = nose;
            for (int k = 1; k <= 8; k++) {
                double t = k / 8.;
                var ray = radial(angle - 1.25 * t);
                var p = centre.lerp(tail, t).add(ray.scale(.22 + .38 * t));
                var q = p.add(axis.cross(ray).scale(.1 * (1 - t)));
                ribbon(a, b, q, p, .72 * (1 - t));
                a = p;
                b = q;
            }
        }
    }

    private void ribbon(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double opacity) {
        int ink = (int) (210 * opacity) << 24 | 0xebf9fa;
        vertex(a, axis, .5f, .96f, ink, LightTexture.FULL_BRIGHT);
        vertex(b, axis, .5f, .96f, 0xffe4be, LightTexture.FULL_BRIGHT);
        vertex(c, axis, .5f, .96f, 0xffe4be, LightTexture.FULL_BRIGHT);
        vertex(d, axis, .5f, .96f, ink, LightTexture.FULL_BRIGHT);
    }

    private void vertex(Vec3 p, Vec3 n, float u, float v, int colour, int brightness) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(brightness).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
