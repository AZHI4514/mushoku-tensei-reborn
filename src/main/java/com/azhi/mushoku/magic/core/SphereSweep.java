package com.azhi.mushoku.magic.core;

public final class SphereSweep {
    private SphereSweep() {}

    /**
     * Sweep a sphere along delta against a box relative to the initial centre. Advance
     * to the separating plane at the closest point. Recompute the normal at corners,
     * where simply inflating the box would count a near miss as a collision.
     */
    public static double contact(double radius, double dx, double dy, double dz,
                                 double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double t = 0;
        for (int i = 0; i < 24 && t <= 1; i++) {
            double x = Math.clamp(dx * t, minX, maxX) - dx * t;
            double y = Math.clamp(dy * t, minY, maxY) - dy * t;
            double z = Math.clamp(dz * t, minZ, maxZ) - dz * t;
            double distance = Math.sqrt(x * x + y * y + z * z);
            if (distance <= radius + 1e-9) return t;
            double closing = (x * dx + y * dy + z * dz) / distance;
            if (closing <= 0) break;
            t += (distance - radius) / closing;
        }
        return Double.POSITIVE_INFINITY;
    }
}
