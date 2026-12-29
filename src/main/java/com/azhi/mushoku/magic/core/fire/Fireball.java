package com.azhi.mushoku.magic.core.fire;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Distances are measured from the eye to the leading surface of the flame. */
public final class Fireball {
    public static final double RADIUS = .25;
    public static final double SPEED = 1;
    public static final int RANGE = 24;
    public static final float DAMAGE = 6;
    public static final int BURN_SECONDS = 2;
    public static final int FLASH_TICKS = 10;

    private Fireball() {}

    /** Allow only the rounding error in a normalized straight-up look vector. */
    public static boolean straightUp(double dx, double dy, double dz) {
        return dy > 0 && dx * dx + dz * dz <= 1e-12;
    }

    public static double distance(int step) {
        return Math.clamp(step * SPEED, 0, RANGE - RADIUS);
    }

    public static ExodusFlame.Sweep sweep(double dx, double dy, double dz) {
        return new ExodusFlame.Sweep(dx, dy, dz, RADIUS, RADIUS);
    }

    /** A spark grows above the palm, tightens, and brightens on the forward stroke. */
    public static double charge(double progress) {
        return .78 * smooth((progress - .08) / .54) - .15 * smooth((progress - .62) / .16)
                + .37 * smooth((progress - .78) / .20);
    }
}
