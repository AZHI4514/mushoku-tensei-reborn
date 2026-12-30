package com.azhi.mushoku.magic.core;

/** Axial sweep of a circular pressure front. Distances are in blocks, time in ticks. */
public final class SonicBlast {
    public static final int DAMAGE = 15;
    public static final int RANGE = 32;
    public static final int WIDTH = 15;
    public static final int SPEED = 2;
    public static final int FLIGHT = RANGE / SPEED;
    public static final int FADE = 9;
    public static final int LAYERS = 3;
    public static final double PUSH = 1.6;
    public static final int LIFT_BLOCKS = 7;
    // A grounded mob starts at about -0.078 vertical speed. Adding 1.18 gives
    // about seven blocks of rise under normal gravity for a level shot.
    public static final double LIFT = 1.18;

    private SonicBlast() {}

    public static double distance(double age) {
        return Math.clamp(age * SPEED, 0, RANGE);
    }

    public static double radius(double distance) {
        return .5 + (WIDTH - 1) * .5 * Math.clamp(distance / RANGE, 0, 1);
    }

    // Orbital Laser Wave.Sector.holds, reoriented along the aim axis. The far edge
    // belongs to this step, including the final 32-block plane. See META-INF/licenses.
    public static boolean crosses(int tick, double along, double radialSquared) {
        if (tick < 1 || tick > FLIGHT || along <= distance(tick - 1) || along > distance(tick)) return false;
        double radius = radius(along);
        return radialSquared <= radius * radius;
    }
}
