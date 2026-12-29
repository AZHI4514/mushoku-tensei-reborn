package com.azhi.mushoku.magic.core.fire;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Distances in blocks. The six-block effect starts at contact, not at the sphere's centre. */
public final class ExFlame {
    public static final double RADIUS = 1;
    public static final int RANGE = 48;
    public static final double SPEED = 1.5;
    public static final int AREA = 6;
    public static final float DAMAGE = 16;
    public static final float EXPLOSION_POWER = 2;
    public static final int BURN_SECONDS = 6;
    public static final int PLUME_TICKS = 38;

    private ExFlame() {}

    /** A small flame draws inward, swells rapidly, then holds its size for the forward stroke. */
    public static double size(double progress) {
        return .28 * smooth(progress / .23) - .13 * smooth((progress - .34) / .15)
                + .85 * smooth((progress - .49) / .16);
    }

    public static double step(double travelled) {
        return Math.clamp(RANGE - travelled, 0, SPEED);
    }

    /**
     * Sweep a sphere along delta against a box relative to the initial centre. Advance
     * to the separating plane at the closest point. Recompute the normal at corners,
     * where simply inflating the box would count a near miss as a collision.
     */
    public static double contact(double dx, double dy, double dz,
                                 double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double t = 0;
        for (int i = 0; i < 24 && t <= 1; i++) {
            double x = Math.clamp(dx * t, minX, maxX) - dx * t;
            double y = Math.clamp(dy * t, minY, maxY) - dy * t;
            double z = Math.clamp(dz * t, minZ, maxZ) - dz * t;
            double distance = Math.sqrt(x * x + y * y + z * z);
            if (distance <= RADIUS + 1e-9) return t;
            double closing = (x * dx + y * dy + z * dz) / distance;
            if (closing <= 0) break;
            t += (distance - RADIUS) / closing;
        }
        return Double.POSITIVE_INFINITY;
    }
}
