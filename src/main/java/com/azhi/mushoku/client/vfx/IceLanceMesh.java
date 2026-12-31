package com.azhi.mushoku.client.vfx;

import net.minecraft.world.phys.Vec3;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** The same six ridges run from the broken crust all the way to the point. */
final class IceLanceMesh {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 LIGHT = new Vec3(-.52, .72, -.46).normalize();

    private IceLanceMesh() {}

    private static Vec3 radial(double angle) {
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    /** Dendrites grow from a patch of frost. None of this geometry changes the ground. */
    static void frost(WaterCanvas c, Vec3 base, double progress, double fade) {
        if (progress <= 0 || fade <= 0) return;
        var center = base.add(0, .012, 0);
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * i / 12;
            var out = radial(angle);
            var side = out.cross(UP);
            double spread = smooth(progress * 1.35 - .15 * (i % 3));
            double length = spread * (.86 + .17 * Math.cos(7 * i) + (i % 4 == 0 ? .25 : 0));
            var stem = out.scale(length);
            var end = center.add(stem);
            var edge = radial(angle + Math.PI / 12).scale(spread * .58);
            c.quad(center, center.add(edge), center.add(stem.scale(.72)), center, 0x9adaef, .58 * fade);
            var vein = center.add(0, .004, 0);
            c.line(vein, end, length * .026, 0xe4faff, .96 * fade);
            for (int j = 0; j < 3; j++) {
                double u = .33 + j * .18;
                var root = vein.add(stem.scale(u));
                for (int sign = -1; sign <= 1; sign += 2) {
                    var twig = out.add(side.scale(sign * .7)).scale(length * (.25 - j * .05));
                    c.line(root, root.add(twig), length * .014, 0xb9eaff, fade * .94);
                }
            }
        }
    }

    static void spire(WaterCanvas c, Vec3 base, double height, double radius, double crack) {
        if (height < .001) return;
        var tip = base.add(0, height, 0);
        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3 + .21;
            var a = base.add(radial(angle).scale(radius));
            var b = base.add(radial(angle + Math.PI / 3).scale(radius));
            var normal = tip.subtract(a).cross(b.subtract(a)).normalize();
            if (normal.dot(c.camera.subtract(a)) <= 0) continue;
            double sun = normal.dot(LIGHT);
            int color = sun > .6 ? 0xe1fdff : sun > .24 ? 0x9de7ff
                    : sun > -.15 ? 0x66bce2 : sun > -.5 ? 0x4588bb : 0x2e5989;
            c.quad(a, tip, b, a, color, .98);
            // Secondary internal plane, edge bevel and a fracture branching up each face.
            var lift = normal.scale(.002);
            var left = a.add(lift);
            var right = b.add(lift);
            var peak = tip.add(lift);
            c.quad(left.lerp(peak, .08), left.lerp(peak, .42), right.lerp(peak, .66),
                    right.lerp(peak, .43), 0xdafaff, .31);
            c.quad(left, peak, left.lerp(right, .092), left, 0xf1ffff, .95);
            double seam = .17 + .05 * (i % 3);
            var split = left.lerp(right, .54).lerp(peak, seam);
            c.line(left.lerp(peak, seam + .08), split, radius * .018, 0xe2f9ff, .72);
            c.line(split, right.lerp(peak, seam + .03), radius * .018, 0xd2faff, .72);
            if (crack > 0) {
                var fork = split.lerp(peak, .38);
                c.line(split, fork, radius * .042 * crack, 0xffffff, crack);
                c.line(fork, right.lerp(peak, .62), radius * .022 * crack, 0xf2ffff, crack);
                c.line(fork, left.lerp(peak, .56), radius * .018 * crack, 0xdffaff, crack);
            }
        }
    }

    // Adapted from Orbital Laser cb_piece_at / cb_piece_scale. See META-INF/licenses/orbital-laser.txt.
    // Each chip starts inside its own cross-section and falls from there, with no central blast.
    static void shatter(WaterCanvas c, Vec3 base, double height, double radius, double age, double lifetime) {
        if (age < 0 || age >= lifetime || height < .01) return;
        for (int i = 0; i < 42; i++) {
            double layer = (i + .5) / 42;
            double start = height * layer;
            double angle = i * 2.399963;
            double drift = .028 + .012 * (i % 5);
            double gravity = .055;
            double land = Math.sqrt(2 * start / gravity);
            double time = Math.min(age, land);
            double scale = 1 - .5 * smooth(time / land);
            double fade = 1 - smooth((age - .38 * lifetime) / (.62 * lifetime));
            double size = Math.min(radius, .28) * (.44 + .13 * (i % 5)) * (1 - .45 * layer) * scale;
            double y = Math.max(size * .6, start - .5 * gravity * time * time);
            var pos = base.add(radial(angle).scale(radius * (1 - layer) * .64 + time * drift)).add(0, y, 0);
            double turn = angle + time * (.18 + .07 * (i % 6));
            if (i % 3 != 0) {
                IceMesh.chip(c, pos, size, turn, fade);
            } else {
                var axis = radial(angle).scale(Math.sin(turn)).add(0, Math.cos(turn), 0);
                IceCrystal.draw(c, pos.add(axis.scale(size)), axis, size * 2.6, turn, fade);
            }
        }
    }
}
