package com.azhi.mushoku.magic.core;

/** Closed circular prison. Input coordinates are relative to the centre of its floor. */
public final class Confinement {
    public static final int RADIUS = 4;
    public static final int HEIGHT = 4;
    public static final int RANGE = 24;
    public static final double MISS = Double.POSITIVE_INFINITY;

    private Confinement() {}

    public static boolean inside(double x, double y, double z) {
        return y >= 0 && y < HEIGHT && x * x + z * z <= RADIUS * RADIUS;
    }

    /** First contact along a unit view vector, including either cap and the vertical axis. */
    public static double contact(double x, double y, double z, double dx, double dy, double dz) {
        double near = 0, far = RANGE;
        double a = dx * dx + dz * dz;
        double c = x * x + z * z - RADIUS * RADIUS;
        if (a < 1e-14) {
            if (c > 0) return MISS;
        } else {
            double b = dx * x + dz * z;
            double disc = b * b - a * c;
            if (disc < 0) return MISS;
            double root = Math.sqrt(disc);
            near = Math.max(near, (-b - root) / a);
            far = Math.min(far, (-b + root) / a);
        }
        if (Math.abs(dy) < 1e-7) {
            if (y < 0 || y > HEIGHT) return MISS;
        } else {
            double floor = -y / dy, ceiling = (HEIGHT - y) / dy;
            near = Math.max(near, Math.min(floor, ceiling));
            far = Math.min(far, Math.max(floor, ceiling));
        }
        return near <= far ? near : MISS;
    }
}
