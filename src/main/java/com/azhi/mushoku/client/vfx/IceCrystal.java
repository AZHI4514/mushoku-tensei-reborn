package com.azhi.mushoku.client.vfx;

import net.minecraft.world.phys.Vec3;

/** Shared six-facet Crystal Bloom frame. See META-INF/licenses/orbital-laser.txt. */
final class IceCrystal {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 LIGHT = new Vec3(-.47, .82, .32).normalize();

    private IceCrystal() {}

    static void draw(WaterCanvas c, Vec3 tip, Vec3 axis, double length, double roll, double opacity) {
        if (length < .004) return;
        double width = length * (.18 + .04 * Math.sin(roll * .23));
        var side = axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1, 0, 0) : UP).normalize();
        var across = side.cross(axis);
        var shoulder = tip.subtract(axis.scale(.69 * length));
        var butt = tip.subtract(axis.scale(length)).add(across.scale(width * .29));
        Vec3 previous = null;
        for (int i = 0; i <= 6; i++) {
            double angle = roll + i * Math.PI / 3;
            var ridge = shoulder.add(side.scale(Math.cos(angle) * width)).add(across.scale(Math.sin(angle) * width * .83));
            if (previous != null) {
                facet(c, tip, previous, ridge, opacity, false);
                facet(c, butt, ridge, previous, opacity, true);
            }
            previous = ridge;
        }
    }

    private static void facet(WaterCanvas c, Vec3 peak, Vec3 a, Vec3 b, double alpha, boolean root) {
        Vec3 n = b.subtract(peak).cross(a.subtract(peak)).normalize();
        if (n.dot(c.camera.subtract(peak)) <= 0) return;
        double light = n.dot(LIGHT);
        int rgb = light > .67 ? 0xf2ffff : light > .28 ? 0xbcebf9 : light > -.15 ? 0x79bdd8
                : light > -.58 ? 0x548daf : 0x355879;
        c.quad(peak, b, a, peak, rgb, alpha);
        if (!root && light > -.18) {
            c.quad(peak, b, b.lerp(a, .105), peak, 0xf6ffff, alpha);
        }
    }
}
