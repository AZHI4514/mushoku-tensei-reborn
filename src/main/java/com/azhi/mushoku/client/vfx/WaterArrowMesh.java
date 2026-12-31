package com.azhi.mushoku.client.vfx;

import com.azhi.mushoku.magic.core.WaterArrow;
import net.minecraft.world.phys.Vec3;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** A fluted broadhead with swept barbs. All vertices follow the actual flight axis. */
final class WaterArrowMesh {
    private static final int DEEP = 0x196583, TEAL = 0x32b9c3, SURF = 0x8bebe3, FOAM = 0xdffff7;
    private static final int[] FACETS = {SURF, TEAL, DEEP, TEAL, SURF, FOAM, TEAL, DEEP};

    private WaterArrowMesh() {}

    static void gather(WaterCanvas c, Vec3 palm, Vec3 forward, double progress, int seed) {
        // Show the length across the palm, then turn the point into the line of sight.
        double ready = smooth((progress - .81) / .19);
        Vec3 right = perpendicular(forward);
        Vec3 axis = forward.add(right.scale(1.35 * (1 - ready))).add(0, .58 * (1 - ready), 0).normalize();
        Vec3 centre = palm.add(0, .105 * (1 - ready), 0);
        double growth = smooth((progress - .075) / .65);
        Vec3 tip = centre.add(axis.scale(.5 * WaterArrow.LENGTH * growth * (1 - ready)));
        if (growth > 0) draw(c, tip, axis, growth, progress * 24);
        if (progress > .89) return;
        // Orbital Laser, strike.wgsl debris_angle and bh_fall (see META-INF/licenses).
        // Accelerate individual drops into successive points along the growing shaft.
        Vec3 u = perpendicular(axis), v = axis.cross(u);
        int count = ClientWater.budget(14);
        for (int i = 0; i < count; ++i) {
            double t = Math.clamp((progress - .027 * (i % 6)) / .75, 0, 1);
            if (t <= 0 || t >= 1) continue;
            double angle = (i * .381966 + seed * .1137) * Math.TAU + 5 * t;
            double radius = (.135 + .017 * (i % 4)) * Math.pow(1 - t * t, .6667);
            Vec3 radial = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
            Vec3 point = centre.add(radial.scale(radius)).add(axis.scale(.015 * (i % 11 - 5)));
            double alpha = smooth(t * 6) * (1 - t * t);
            c.drop(point, .005 + .0015 * (i % 4), SURF, .95 * alpha);
            c.line(point, point.add(axis.cross(radial).scale(-.024)), .002, TEAL, .73 * alpha);
        }
    }

    static void flight(WaterCanvas c, Vec3 tip, Vec3 axis, double age) {
        draw(c, tip, axis, 1, age * 1.2);
        Vec3 tail = tip.subtract(axis.scale(WaterArrow.LENGTH));
        double length = .12 * smooth(age);
        if (length > 0) {
            c.line(tail, tail.subtract(axis.scale(length * .62)), .003, SURF, .62);
            c.line(tail.subtract(axis.scale(length * .72)), tail.subtract(axis.scale(length)), .002, TEAL, .43);
        }
    }

    private static Vec3 perpendicular(Vec3 axis) {
        return axis.cross(Math.abs(axis.y) > .98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
    }

    private static void draw(WaterCanvas c, Vec3 tip, Vec3 axis, double growth, double phase) {
        Vec3 u = perpendicular(axis), v = axis.cross(u);
        double length = WaterArrow.LENGTH * growth;
        double width = Math.sqrt(growth);
        Vec3 neck = tip.subtract(axis.scale(.275 * length));
        Vec3 tail = tip.subtract(axis.scale(length));
        // Radial folds alternate long points and deep notches. A head-on view reads as a four-ray star.
        Vec3 lastBarb = null, lastNeck = null, lastTail = null;
        for (int i = 0; i <= 8; ++i) {
            double a = Math.PI * i / 4 + .18;
            Vec3 radial = u.scale(Math.cos(a)).add(v.scale(Math.sin(a))).scale(width);
            boolean barb = i % 2 == 0;
            Vec3 edge = tip.subtract(axis.scale(length * (barb ? .38 : .235)))
                    .add(radial.scale(barb ? .037 : .012));
            Vec3 shaft = neck.add(radial.scale(.009));
            Vec3 end = tail.add(radial.scale(.0065));
            if (i > 0) {
                int tint = FACETS[i % 8];
                c.quad(lastNeck, shaft, end, lastTail, tint, .90);
                c.quad(tip, lastBarb, edge, tip, tint, .96);
                c.quad(lastBarb, lastNeck, shaft, edge, barb ? TEAL : DEEP, .85);
            }
            if (barb) {
                c.line(tip, edge, .00155 * width, FOAM, .95);
                Vec3 fin = tail.add(radial.scale(.017)).add(axis.scale(length * .02));
                c.quad(tail.add(axis.scale(length * .205)), fin, end, tail, TEAL, .89);
                c.line(tail.add(axis.scale(length * .205)), fin, .0012 * width, SURF, .94);
            }
            lastBarb = edge;
            lastNeck = shaft;
            lastTail = end;
        }
        // A moving reflection travels along the shaft, leaving its outline continuous.
        double t = .5 + .29 * Math.sin(phase);
        Vec3 light = v.scale(.009 * width);
        c.line(tail.add(light), neck.add(light), .0014 * width, SURF, .9);
        c.line(tail.lerp(neck, t - .13).add(light), tail.lerp(neck, t + .13).add(light), .002 * width, FOAM, .97);
    }
}
