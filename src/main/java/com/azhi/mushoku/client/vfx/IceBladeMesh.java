package com.azhi.mushoku.client.vfx;

import net.minecraft.world.phys.Vec3;

/** Faceted hand-held blade geometry. The mesh is separate from the flying Icicle Edge. */
final class IceBladeMesh {
    private IceBladeMesh() {}

    static void draw(WaterCanvas c, Vec3 base, Vec3 forward, Vec3 right, Vec3 up,
                     double length, double width, double alpha) {
        if (length < .01 || alpha <= .01) return;
        // Closed diamond section with a contrasting ridge, two bevels and a crystalline guard.
        Vec3 ridge = up.scale(width * .23);
        Vec3 heel = base.add(forward.scale(length * .075));
        Vec3 shoulder = base.add(forward.scale(length * .22));
        Vec3 neck = base.add(forward.scale(length * .77));
        Vec3 tip = base.add(forward.scale(length));
        Vec3 mid = shoulder.lerp(neck, .48);
        for (int sign : new int[]{-1, 1}) {
            Vec3 side = right.scale(sign * width);
            Vec3 guard = heel.add(side.scale(1.18)).add(forward.scale(length * .085));
            Vec3 root = heel.add(side.scale(.44));
            Vec3 edge = shoulder.add(side.scale(.61));
            Vec3 point = neck.add(side.scale(.40));
            for (int face : new int[]{-1, 1}) {
                Vec3 raised = ridge.scale(face);
                Vec3 a = heel.add(raised);
                Vec3 b = mid.add(raised);
                Vec3 d = neck.add(raised.scale(.7));
                boolean light = sign * face < 0;
                c.quad(base, guard, root, a, light ? 0x8eeaff : 0x4281b2, alpha);
                c.quad(a, root, edge, b, light ? 0x74caef : 0x35699c, alpha);
                c.quad(b, edge, point, d, light ? 0xbcefff : 0x559fce, alpha);
                c.quad(d, point, tip, d, light ? 0xf1ffff : 0x8edef8, alpha);
                c.quad(b, edge, edge.lerp(point, .57), b, light ? 0x90daf5 : 0x68bce3, alpha);
                c.line(a, b, width * .027, 0xe8fcff, alpha);
                c.line(b, tip, width * .021, 0xdbfaff, alpha);
            }
            c.line(base, guard, width * .045, 0xc2faff, alpha);
            c.line(guard, root, width * .045, 0xf4ffff, alpha);
            c.line(root, edge, width * .036, 0xc0f7ff, alpha);
            c.line(edge, point, width * .042, 0xe9ffff, alpha);
            c.line(point, tip, width * .035, 0xf5ffff, alpha);
        }
    }

    static void fragment(WaterCanvas c, Vec3 centre, Vec3 right, Vec3 up, double age, int index, double alpha) {
        double a = index * 2.399963;
        double distance = .035 + age * (.046 + index % 5 * .014);
        Vec3 offset = right.scale(Math.cos(a) * distance)
                .add(up.scale(Math.sin(a * 1.7) * distance))
                .add(0, age * .025 - .014 * age * age, 0);
        a += age * (.25 + index % 3 * .08);
        double size = (.05 + index % 4 * .025) * Math.max(.35, 1 - age / 8);
        IceCrystal.draw(c, centre.add(offset).add(up.scale(size)), up.scale(.25 + .1 * Math.sin(a)).add(right.scale(Math.cos(a))).normalize(),
                size * (1.2 + index % 3 * .3), a, alpha);
    }
}
