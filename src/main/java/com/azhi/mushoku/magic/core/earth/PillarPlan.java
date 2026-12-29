package com.azhi.mushoku.magic.core.earth;

/** The tracked position is the bottom of the boulder, in blocks. */
public final class PillarPlan {
    public static final int RANGE = 48;
    public static final float DAMAGE = 20;
    public static final double RADIUS = 2;
    public static final double HEIGHT = 10;
    public static final int GATHER = 22;
    public static final int DEBRIS = 24;
    public static final int LAST_FALL = GATHER + 20;

    private PillarPlan() {}

    public static double drop(double age) {
        double t = Math.max(0, age - GATHER);
        return .064 * t * t;
    }

    /**
     * First contact of a descending sphere with a box. Coordinates are relative to
     * the starting centre. At the nearest XZ point the sphere spans [-h, h].
     * This also catches a thin slab skipped between ticks and excludes cube corners.
     */
    public static double contact(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double dx = Math.clamp(0.0, minX, maxX);
        double dz = Math.clamp(0.0, minZ, maxZ);
        double h2 = RADIUS * RADIUS - dx * dx - dz * dz;
        if (h2 <= 0) return Double.POSITIVE_INFINITY;
        double h = Math.sqrt(h2);
        if (minY >= h) return Double.POSITIVE_INFINITY;
        return Math.max(0, -maxY - h);
    }
}
