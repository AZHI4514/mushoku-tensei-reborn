package com.azhi.mushoku.magic.core.earth;

import static com.azhi.mushoku.magic.core.CastingPose.smooth;

/** Earthquake plate motion, adapted from Orbital Laser. See META-INF/licenses/orbital-laser.txt. */
public final class EarthMotion {
    public static final int DUST_TICKS = 64;
    private static final double[] START = {0, .215, .36, .50, .67};
    private static final double[] LENGTH = {.24, .20, .18, .16, .29};
    private static final double[] SHARE = {.35, .12, .10, .06, .37};
    private static final double[] KICK = {1.45, .8, .7, .45, 1.7};

    private EarthMotion() {}

    // eq_ease: start at rest, overshoot, settle with zero velocity.
    static double ease(double u) {
        if (u <= 0) return 0;
        if (u >= 1) return 1;
        double a = 1 - u;
        return 1 + a*a*a*a * (-1 - 4*u + 17*u*u);
    }

    /** Delay the first thrust more than the last so all columns lock together. */
    public static double lift(double progress, double delay) {
        if (progress <= 0) return 0;
        if (progress >= 1) return 1;
        double height = 0;
        for (int i = 0; i < SHARE.length; i++) {
            double start = START[i] + delay * (.18 - .04*i);
            height += SHARE[i] * ease((progress - start) / LENGTH[i]);
        }
        return height;
    }

    public record Dust(double force, double growth, double front, double haze) {}

    /** eqd_pl's activity-weighted growth, then the fast low front and the settling haze. */
    public static Dust dust(double ticks, int duration) {
        double active = 0, growth = 0;
        for (int i = 0; i < KICK.length; i++) {
            double age = ticks - (START[i] + .065) * duration;
            if (age <= 0) continue;
            double span = LENGTH[i] * duration;
            double a = KICK[i] * smooth(age / (.25*span + 2))
                    * Math.exp(-Math.max(0, age - .6*span) / (i == 4 ? 22 : 12));
            active += a;
            growth += a * (1 - Math.exp(-age / 9));
        }
        double after = ticks - duration;
        double fade = 1 - smooth((after - 32) / (DUST_TICKS - 32));
        return new Dust(active * fade, growth / Math.max(active, .0001),
                1 - Math.exp(-Math.max(0, after + 3) / 14), smooth((after + 4) / 15) * fade);
    }
}
