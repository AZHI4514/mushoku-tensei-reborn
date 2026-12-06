package com.azhi.mushoku.magic.core.vfx;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import java.util.Random;

/** Coordinates in blocks and simulation ticks. The normal points out of the struck face. */
public record WaterShape(Vector normal, Vector tangent, Vector across, Vector direction, long seed) {
    public static final int LIFETIME = 20;
    public static final double TRAIL_LENGTH = 0.8;

    public static WaterShape onFace(Vector direction, Vector normal, long seed) {
        // Fixed basis keeps the outline continuous through normal incidence.
        Vector reference = Math.abs(normal.y()) < 0.9 ? new Vector(0,1,0) : new Vector(1,0,0);
        Vector tangent = cross(reference, normal).unit();
        return new WaterShape(normal, tangent, cross(normal, tangent), direction, seed);
    }

    private static Vector cross(Vector a, Vector b) {
        return new Vector(a.y()*b.z()-a.z()*b.y(), a.z()*b.x()-a.x()*b.z(), a.x()*b.y()-a.y()*b.x());
    }

    public static double radius(double age) {
        return 0.09 + 0.26 * Math.clamp(age / 3, 0, 1);
    }

    public static double wetAlpha(double age) {
        return 0.48 * Math.clamp((LIFETIME - age) / 13, 0, 1);
    }

    public static double sheetAlpha(double age) {
        return 0.80 * Math.clamp((8 - age) / 5, 0, 1);
    }

    public Vector rim(double angle, double age) {
        Vector radial = tangent.times(Math.cos(angle)).plus(across.times(Math.sin(angle)));
        // A radial vector lies in the struck plane, so its dot with d excludes normal incidence.
        double forward = radial.x()*direction.x() + radial.y()*direction.y() + radial.z()*direction.z();
        double ripple = 0.96 + 0.04 * Math.sin(5*angle + (seed & 31));
        return radial.times(radius(age) * ripple * (1 + 1.8*Math.max(0,forward) + 0.45*Math.min(0,forward)));
    }

    public Vector velocity(int index) {
        Random random = new Random(seed + 104729L*index);
        return rim(random.nextDouble()*Math.TAU, 3).times(0.12 + random.nextDouble()*0.14)
                .plus(normal.times(0.045 + random.nextDouble()*0.075));
    }

    public static Vector droplet(Vector velocity, double age) {
        return velocity.times(age).plus(new Vector(0, -0.009*age*age, 0));
    }

    public static double chantRadius(double progress) {
        return 0.11 - 0.075 * Math.clamp((progress - 0.5)*2, 0, 1);
    }
}
