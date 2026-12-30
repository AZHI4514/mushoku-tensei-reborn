package com.azhi.mushoku.magic.core;

/** Horizontal cutting plane swept by the spinning crescent. All distances are in blocks. */
public final class IcicleEdge {
    public static final int WIDTH = 5;
    public static final int RANGE = 32;
    public static final double SPEED = 32.0 / 20;
    public static final float DAMAGE = 11;
    public static final int SHATTER_TICKS = 10;
    public static final double MISS = Double.POSITIVE_INFINITY;
    private static final double EPS = 1e-8;

    private IcicleEdge() {}

    public static Sweep sweep(float yaw, double step) {
        double a = Math.toRadians(yaw);
        return new Sweep(-Math.sin(a), Math.cos(a), step);
    }

    /** Move a segment, not the enclosing box. Clip on both world axes and both blade axes. */
    public record Sweep(double x, double z, double step) {
        public double contact(double minX, double minZ, double maxX, double maxZ) {
            double cx = (minX + maxX) * .5, cz = (minZ + maxZ) * .5;
            double rx = (maxX - minX) * .5, rz = (maxZ - minZ) * .5;
            double ax = Math.abs(x), az = Math.abs(z);
            double half = WIDTH * .5;
            // A tip just tangent to a parallel wall does not enter its neighbour's cell.
            if (Math.abs(cx * z - cz * x) >= half + rx * az + rz * ax - EPS) return MISS;
            double along = cx * x + cz * z, depth = rx * ax + rz * az;
            double entry = Math.max(0, along - depth), exit = along + depth;
            if (ax > EPS) {
                double middle = cx / x, radius = (rx + half * az) / ax;
                entry = Math.max(entry, middle - radius);
                exit = Math.min(exit, middle + radius);
            }
            if (az > EPS) {
                double middle = cz / z, radius = (rz + half * ax) / az;
                entry = Math.max(entry, middle - radius);
                exit = Math.min(exit, middle + radius);
            }
            return entry > step + EPS || exit <= entry + EPS ? MISS : Math.min(step, entry);
        }

        // One grid layer along the shot, also for diagonal fire. Never sample the same voxel twice.
        public int nextX() { return neighbour(x); }
        public int nextZ() { return neighbour(z); }
        private int neighbour(double component) {
            return (int) Math.copySign(Math.round(Math.abs(component) / Math.max(Math.abs(x), Math.abs(z))), component);
        }
    }

    public static double spin(double ticks) { return ticks * Math.PI * .28; }

    // Crystal Bloom cb_chunk_at / cb_chunk_scale, scaled to a short ballistic fall.
    public record Fragment(double x, double y, double z, double turn, double scale) {}

    public static Fragment fragment(int i, double ticks) {
        double t = Math.clamp(ticks / SHATTER_TICKS, 0, 1);
        double a = i * 2.39996323;
        double r = (.35 + (i % 7) * .18) * t;
        double y = (1.3 + (i % 9) * .26) * t - 3.1 * t * t;
        return new Fragment(Math.cos(a) * r, y, Math.sin(a) * r, a + (i % 2 == 0 ? 8 : -7) * t,
                1 - .5 * t * t * (3 - 2 * t));
    }
}
