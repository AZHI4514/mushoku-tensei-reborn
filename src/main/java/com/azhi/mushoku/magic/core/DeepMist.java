package com.azhi.mushoku.magic.core;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** A small, moving preview becomes a stationary fog bank only after the server accepts the cast. */
public final class DeepMist {
    public static final int RADIUS = 16;
    public static final int LIFETIME = 480;
    public static final int SPREAD = 42;
    public static final int DISSIPATE = 55;
    private static final double SOURCE_RADIUS = 2.6;

    private DeepMist() {}

    public record Frame(double radius, double water, double steam, double frost, double spread, double fade) {
        public boolean visible() { return fade > 0 && (water > 0 || steam > 0 || frost > 0); }
    }

    public static Frame forming(double progress) {
        double water = smooth(progress / .25);
        double steam = smooth((progress - .32) / .31);
        double frost = smooth((progress - .64) / .36);
        return new Frame(SOURCE_RADIUS * water, water * (1 - .83 * steam), steam, frost, 0, 1);
    }

    public static Frame active(double age) {
        double spread = smooth(age / SPREAD);
        double fade = age < 0 ? 0 : smooth((LIFETIME - age) / DISSIPATE);
        return new Frame(SOURCE_RADIUS + (RADIUS - SOURCE_RADIUS) * spread,
                .17 * (1 - smooth(age / 8)), 1 - smooth(age / 28), 1, spread, fade);
    }

    /** Sweep down to draw the water out, lift with the steam, open the palms as the mist condenses. */
    public static CastingPose.Pose pose(double elapsed, int duration) {
        double p = elapsed / duration;
        double lift = smooth(elapsed / CastingPose.TRANSITION_TICKS);
        double draw = smooth((p - .05) / .26);
        double raise = smooth((p - .32) / .31);
        double push = smooth((p - .71) / .29);
        return new CastingPose.Pose(lift, .62 * lift * Math.sin(4 * Math.PI * p),
                lift * (.42 * draw * (1 - raise) + .92 * push), lift * (.68 + .24 * raise),
                lift * (.65 - .36 * draw + .39 * raise) * (1 - push),
                lift * (-.48 * draw + .84 * raise - .5 * push));
    }
}
