package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.fire.ExodusFlame.Sweep;
import com.azhi.mushoku.magic.core.fire.FlameSlice;

/** Front half of a hollow sphere, clipped at the ground. Coordinates relative to its centre. */
public final class WaterShield {
    public static final int OFFSET = 2;
    public static final int WIDTH = 7;
    public static final int HEIGHT = 4;
    public static final int DURATION = 240;
    public static final double RADIUS = WIDTH * .5;
    public static final double LIFT = HEIGHT - RADIUS;
    public static final double RIM = Math.sqrt(RADIUS * RADIUS - LIFT * LIFT);
    private static final double MISS = Double.POSITIVE_INFINITY;
    private final Vector forward;

    public WaterShield(double yaw) {
        forward = CastGeometry.look(yaw, 0).forward();
    }

    public static boolean active(long age) { return age >= 0 && age < DURATION; }

    /** Distance to the surface, including the two open rims. No flat back or floor. */
    double distance(double x, double y, double z) {
        double behind = Math.min(0, forward.x() * x + forward.z() * z);
        double flat = Math.sqrt(Math.max(0, x * x + z * z - behind * behind));
        double r = Math.hypot(flat, y);
        double gap = y * RADIUS < -LIFT * r ? Math.hypot(flat - RIM, y + LIFT) : Math.abs(r - RADIUS);
        return Math.hypot(behind, gap);
    }

    /** Exact segment intersections for line of sight. Check BOTH roots when entering through the opening. */
    public double ray(double x, double y, double z, double dx, double dy, double dz) {
        double a = dx * dx + dy * dy + dz * dz;
        if (a < 1e-18) return distance(x, y, z) < 1e-8 ? 0 : MISS;
        double b = x * dx + y * dy + z * dz;
        double c = x * x + y * y + z * z - RADIUS * RADIUS;
        double disc = b * b - a * c;
        if (disc < -1e-9) return MISS;
        double root = Math.sqrt(Math.max(0, disc));
        double t = (-b - root) / a;
        if (!onSurface(x, y, z, dx, dy, dz, t)) {
            t = (-b + root) / a;
            if (!onSurface(x, y, z, dx, dy, dz, t)) return MISS;
        }
        return Math.clamp(t, 0, 1);
    }

    private boolean onSurface(double x, double y, double z, double dx, double dy, double dz, double t) {
        return t >= -1e-9 && t <= 1.000000001 && y + t * dy >= -LIFT - 1e-9
                && forward.x() * (x + t * dx) + forward.z() * (z + t * dz) >= -1e-9;
    }

    /** Conservative advancement against the curved surface and its rims. The centre's speed plus
     * radial growth bounds how fast the separation can close, even through the open side. */
    public double contact(double x, double y, double z, Sweep motion) {
        double growth = motion.endRadius() - motion.startRadius();
        double speed = Math.sqrt(motion.dx() * motion.dx() + motion.dy() * motion.dy()
                + motion.dz() * motion.dz()) + growth;
        double t = 0;
        for (int i = 0; i < 64 && t <= 1.00000001; i++) {
            double gap = gap(x, y, z, motion, t);
            if (gap <= 1e-8) return Math.min(t, 1);
            if (speed <= 0) return MISS;
            t += gap / speed;
        }
        // At grazing incidence the conservative steps converge only quadratically in distance
        // to the tangent and may never reach it. Locate the minimum remaining clearance, then
        // bisect the leading contact when there is a genuine crossing.
        if (t > 1.00000001) return MISS;
        double lo = t, hi = 1;
        for (int i = 0; i < 42; i++) {
            double a = (2 * lo + hi) / 3, b = (lo + 2 * hi) / 3;
            double left = gap(x, y, z, motion, a), right = gap(x, y, z, motion, b);
            if (left <= right) hi = b;
            if (right <= left) lo = a;
        }
        double closest = (lo + hi) / 2;
        double minimum = gap(x, y, z, motion, closest);
        if (minimum > 1e-10) return MISS;
        if (minimum >= -1e-10) return closest;
        lo = t;
        hi = closest;
        for (int i = 0; i < 32; i++) {
            double mid = (lo + hi) / 2;
            if (gap(x, y, z, motion, mid) > 0) lo = mid;
            else hi = mid;
        }
        return hi;
    }

    private double gap(double x, double y, double z, Sweep motion, double t) {
        return distance(x + t * motion.dx(), y + t * motion.dy(), z + t * motion.dz())
                - motion.startRadius() - t * (motion.endRadius() - motion.startRadius());
    }

    /** Include both tips and the opening fan. Subdivide each rendered segment into overlapping
     * swept spheres with spacing smaller than the thickness of the blade. */
    public FlameSlice.Hit slice(double x, double y, double z, FlameSlice.Edge edge, double distance) {
        Vector step = edge.forward().times(FlameSlice.step(distance));
        FlameSlice.Hit nearest = FlameSlice.Hit.MISS;
        int n = 4 * FlameSlice.SECTIONS;
        for (int i = 0; i <= n; i++) {
            double u = 2.0 * i / n - 1;
            Vector offset = edge.offset(u);
            Vector from = distance == 0 ? new Vector(0, 0, 0) : offset;
            Vector delta = step.plus(offset).plus(from.times(-1));
            double t = contact(x + from.x(), y + from.y(), z + from.z(),
                    new Sweep(delta.x(), delta.y(), delta.z(), FlameSlice.THICKNESS, FlameSlice.THICKNESS));
            if (t < nearest.time()) nearest = new FlameSlice.Hit(t, u);
        }
        return nearest;
    }
}
