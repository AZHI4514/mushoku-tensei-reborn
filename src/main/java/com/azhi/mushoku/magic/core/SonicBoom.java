package com.azhi.mushoku.magic.core;

import com.azhi.mushoku.magic.core.CastGeometry.Vector;
import com.azhi.mushoku.magic.core.fire.FlameSlice;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

public final class SonicBoom {
    public static final int RANGE = 32;
    public static final double SPEED = 2;
    public static final double HALF_SPAN = FlameSlice.HALF_SPAN;
    public static final float DAMAGE = 11;
    public static final int PUSH_BLOCKS = 4; // approximate travel on ordinary level ground
    // With .18 lift and normal ground friction this travels 3.99 blocks in the game test.
    public static final double IMPULSE = .99;
    public static final double LIFT = .18;
    public static final int FADE_TICKS = 5;

    private SonicBoom() {}

    /** Keep a horizontal span even when looking straight up or straight down. */
    public static FlameSlice.Edge edge(double yaw, double pitch) {
        var level = FlameSlice.horizontal(yaw);
        double angle = Math.toRadians(pitch);
        double sin = Math.sin(angle), cos = Math.cos(angle);
        Vector forward = level.forward().times(cos).plus(level.normal().times(-sin));
        Vector normal = level.normal().times(cos).plus(level.forward().times(sin));
        return new FlameSlice.Edge(forward, level.span(), normal);
    }

    public static CastingPose.Pose pose(double age, int duration) {
        double lift = smooth(age / Math.min(6, duration * .34));
        double p = age / duration;
        double draw = smooth((p - .38) / .45);
        double sweep = smooth((p - .83) / .17);
        double hold = lift * (1 - sweep);
        return new CastingPose.Pose(lift, .22 * hold * Math.sin(age * .18), lift * sweep,
                (.6 + .23 * draw) * hold, (.28 + .68 * draw) * hold - .63 * sweep,
                .43 * draw * hold - .21 * sweep);
    }
}
