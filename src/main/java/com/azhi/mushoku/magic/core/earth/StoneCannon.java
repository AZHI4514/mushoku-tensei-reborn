package com.azhi.mushoku.magic.core.earth;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** One shot. Range is measured from the eye to the front of the stone. */
public final class StoneCannon {
    public static final double RADIUS = .25;
    public static final int SPEED = 4;
    public static final int RANGE = 48;
    public static final float DAMAGE = 14;
    public static final int DUST_TICKS = 14;

    private StoneCannon() {}

    public static double distance(double steps) {
        return Math.clamp(steps * SPEED, 0, RANGE - RADIUS);
    }

    // Adapted from orbital-laser mod/shaders/rod.wgsl pl_chunk, in blocks and game ticks.
    // Retain the closed-form drag integral so late observers see the same falling chips.
    private static final double DRAG = .06;

    public static double travel(double age) {
        return -Math.expm1(-DRAG * age) / DRAG;
    }

    public static double fall(double age) {
        return .038 * (age - travel(age)) / DRAG;
    }

    public static double fade(double age) {
        return smooth((DUST_TICKS - age) / 6);
    }
}
