package com.azhi.mushoku.magic.core;

/** World distances are measured from the palm to the tip, in blocks. */
public final class WaterArrow {
    public static final double LENGTH = .20;
    public static final double SPEED = 1.6;
    public static final double RANGE = 32;
    public static final float DAMAGE = 6;

    private WaterArrow() {}

    public static double distance(double ticks) {
        return Math.clamp(ticks * SPEED, 0, RANGE);
    }
}
