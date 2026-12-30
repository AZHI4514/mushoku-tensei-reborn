package com.azhi.mushoku.magic.core.fire;

/** One expanding front. Distance is measured along a ray, including on the flanks. */
public final class Flamethrower {
    public static final int RANGE = 16;
    public static final int ANGLE = 60;
    public static final int HEIGHT = 10;
    public static final int FLIGHT = 24;
    public static final float DAMAGE = 11;
    public static final int FADE = 6;
    public static final double HALF_ANGLE = Math.toRadians(ANGLE * .5);
    public static final double RISE = HEIGHT * .5 / RANGE;
    private static final double SLOPE = Math.tan(HALF_ANGLE);
    private static final double EPSILON = 1e-7;

    private Flamethrower() {}

    public static double distance(double tick) {
        return RANGE * Math.clamp(tick / FLIGHT, 0, 1);
    }

    /** Coordinates are relative to the eye at release, in the caster's original aim frame. */
    public static boolean crosses(int tick, double forward, double side, double up) {
        if (tick < 1 || tick > FLIGHT || forward <= 0 || Math.abs(side) > forward * SLOPE + EPSILON)
            return false;
        double r = Math.sqrt(forward * forward + side * side + up * up);
        return r > distance(tick - 1) + EPSILON && r <= distance(tick) + EPSILON
                && Math.abs(up) <= RISE * r + EPSILON;
    }
}
