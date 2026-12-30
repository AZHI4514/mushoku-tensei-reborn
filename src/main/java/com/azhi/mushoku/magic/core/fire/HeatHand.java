package com.azhi.mushoku.magic.core.fire;

import com.azhi.mushoku.magic.core.CastingPose;
import static com.azhi.mushoku.magic.core.CastingPose.smooth;

public final class HeatHand {
    public static final int DURATION = 240;
    public static final int MELT_RADIUS = 5;
    private static final int GLOW_PERIOD = 20;
    public static final int RANGE = 4;
    public static final int RADIUS = 2;

    private HeatHand() {}

    public static boolean active(long age) { return age >= 0 && age < DURATION; }

    public static boolean melts(int x, int y, int z) {
        return x * x + y * y + z * z <= MELT_RADIUS * MELT_RADIUS;
    }

    public static boolean warms(double distanceSquared) { return distanceSquared <= RADIUS * RADIUS; }

    /** Draw the warmth in, then open the right hand toward the crosshair. */
    public static CastingPose.Pose gather(double age, int duration) {
        double progress = Math.clamp(age / duration, 0, 1);
        double lift = smooth(Math.min(age / CastingPose.TRANSITION_TICKS, progress * 3));
        double open = smooth((progress - .64) / .36);
        return new CastingPose.Pose(lift, lift * .18 * Math.sin(age * .2) * (1 - open), lift * open * .84,
                lift * (.29 + .58 * (1 - open)), lift * .72 * (1 - open), lift * .05);
    }

    public static double strength(double age) {
        if (age < 0 || age >= DURATION) return 0;
        double beat = 1 - smooth((age % GLOW_PERIOD) / 8);
        return (.69 + .31 * beat) * smooth((DURATION - age) / 9);
    }

    public static CastingPose.Pose hold(double age) {
        double heat = strength(age);
        double lift = smooth((DURATION - age) / 9);
        return new CastingPose.Pose(lift, lift * .17 * Math.sin(age * .2), .84 * heat,
                lift * .29, .12 * (lift - heat), lift * .05);
    }
}
