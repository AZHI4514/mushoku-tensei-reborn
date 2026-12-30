package com.azhi.mushoku.magic.core;

/** Closed circular prison. Input coordinates are relative to the centre of its floor. */
public final class Confinement {
    public static final int RADIUS = 4;
    /** Empty space needed above the drawing. The invisible barrier extends to HEIGHT. */
    public static final int CLEARANCE = 1;
    public static final int HEIGHT = 4;
    public static final int RANGE = 24;
    public static final double MISS = Double.POSITIVE_INFINITY;

    private Confinement() {}

    /** The four elemental schools form the attack category. Rank alone cannot unseal. */
    public static boolean breakingAttack(Spell spell) {
        if (spell.rank().compareTo(Spell.Rank.KING) < 0) return false;
        return switch (spell.school()) {
            case WATER, FIRE, WIND, EARTH -> true;
            default -> false;
        };
    }

    public static boolean inside(double x, double y, double z) {
        return y >= 0 && y < HEIGHT && x * x + z * z <= RADIUS * RADIUS;
    }

    /** First contact along a unit view vector, including either cap and the vertical axis. */
    public static double contact(double x, double y, double z, double dx, double dy, double dz) {
        return contact(x, y, z, dx, dy, dz, RANGE);
    }

    /** Outside at both ends of a single move: keep an entrant inside if the segment crosses both walls. */
    public static double crossingFraction(double x, double y, double z, double dx, double dy, double dz) {
        double entry = contact(x, y, z, dx, dy, dz, 1);
        if (entry == MISS) return 1;
        double exit = 1 - contact(x + dx, y + dy, z + dz, -dx, -dy, -dz, 1);
        if (exit <= entry) return 1; // A tangent never entered the interior.
        double middle = (entry + exit) / 2;
        return inside(x + middle * dx, y + middle * dy, z + middle * dz) ? middle : 1;
    }

    private static double contact(double x, double y, double z, double dx, double dy, double dz, double limit) {
        double near = 0, far = limit;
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
