package com.azhi.mushoku.magic.core;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** One impulse parallel to the sight line. Movement and collision stay with the game. */
public final class WindBlast {
    public static final int DISTANCE = 8;
    public static final int HEIGHT = 8;
    // With normal gravity (v - .08) * .98, the first 14 steps rise 8.00 blocks.
    private static final double VERTICAL = 1.185;
    private static final double GROUND = 3.03;
    private static final double AIR = .76;

    private WindBlast() {}

    public static double speed(double aimY, boolean grounded) {
        double slope = Math.abs(aimY);
        // A flat start loses most of its speed to ground friction. Taper that
        // compensation rapidly as the launch angle keeps us airborne for longer.
        if (grounded) return VERTICAL + (GROUND - VERTICAL) * (1 - slope) / (1 + 24 * slope);
        return AIR + (VERTICAL - AIR) * slope * slope;
    }

    /** A rise and the equal descent cancel. Preserve vanilla reductions and shorter falls. */
    public static float remainingFall(double launchY, double landingY, float vanillaDistance) {
        return Math.min(vanillaDistance, (float) Math.max(0, launchY - landingY));
    }

    public static CastingPose.Pose pose(double age, int duration) {
        double lift = smooth(age / Math.min(6, duration * .35));
        double pull = smooth(age / duration);
        double release = smooth((age / duration - .8) * 5);
        return new CastingPose.Pose(lift, lift * .14 * Math.sin(age * .21), 0,
                lift * (.35 + .52 * pull - .78 * release), lift * (.52 - 1.3 * release),
                .28 * pull - .74 * release);
    }
}
