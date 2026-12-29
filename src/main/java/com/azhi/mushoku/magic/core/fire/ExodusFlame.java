package com.azhi.mushoku.magic.core.fire;

/** Distances are blocks, times are server ticks. The head opens away from the caster. */
public final class ExodusFlame {
    public static final double RADIUS = 2.5;
    public static final double SPEED = 1.25;
    public static final double RANGE = 80;
    public static final float DAMAGE = 36;
    public static final float EXPLOSION_POWER = 5;
    public static final int SEA_RADIUS = 10;
    public static final int SPREAD_TICKS = 12;
    public static final int AFTERGLOW_TICKS = 40;
    public static final double MISS = Double.POSITIVE_INFINITY;

    private ExodusFlame() {}

    public static double radius(double distance) {
        return Math.clamp(distance, 0, RADIUS);
    }

    public static double front(double ticks) {
        double t = Math.clamp(ticks / SPREAD_TICKS, 0, 1);
        return SEA_RADIUS * t * (2 - t);
    }

    /** First fraction of a segment intersecting a box, or MISS. Coordinates relative to segment start.
     * Distance to a convex box minus the linearly growing radius is convex. Each tangent gives a
     * safe lower bound on the first contact, including glancing hits between two clear endpoints.
     * The opening ends exactly on a step boundary (RADIUS = 2 * SPEED). */
    public record Sweep(double dx, double dy, double dz, double startRadius, double endRadius) {
        public double contact(double x0, double y0, double z0, double x1, double y1, double z1) {
            double growth = endRadius - startRadius;
            double t = 0;
            for (int i = 0; i < 24; i++) {
                double x = t * dx, y = t * dy, z = t * dz;
                double a = Math.clamp(x, x0, x1) - x;
                double b = Math.clamp(y, y0, y1) - y;
                double c = Math.clamp(z, z0, z1) - z;
                double distance = Math.sqrt(a * a + b * b + c * c);
                double gap = distance - (startRadius + t * growth);
                if (gap <= 1.0e-8) return t;
                double approach = (a * dx + b * dy + c * dz) / distance + growth;
                if (approach <= 0) return MISS;
                t += gap / approach;
                if (t > 1.00000001) return MISS;
                t = Math.min(1, t);
            }
            return MISS;
        }
    }
}
