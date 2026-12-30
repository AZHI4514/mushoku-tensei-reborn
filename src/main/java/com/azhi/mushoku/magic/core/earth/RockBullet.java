package com.azhi.mushoku.magic.core.earth;

/** A straight shot. Range is measured from the eye to the leading edge. */
public final class RockBullet {
    public static final float DIAMETER = 1f / 8;
    public static final double RADIUS = DIAMETER / 2;
    public static final int RANGE = 24;
    public static final double SPEED = 3;
    public static final float DAMAGE = 6;
    public static final int DEBRIS_TICKS = 9;

    private RockBullet() {}

    /** Orbital Laser strike.wgsl: bh_fall, normalized to the last fraction of a hand orbit. */
    public static double orbit(double progress) {
        double u = Math.clamp(progress, 0, 1);
        return Math.pow(1 - u * u, .6667);
    }

    public static double distance(int step) {
        return Math.clamp(step * SPEED, 0, RANGE - RADIUS);
    }
}
