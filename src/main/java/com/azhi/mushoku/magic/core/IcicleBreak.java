package com.azhi.mushoku.magic.core;

/** One volley. The leading point advances two blocks per tick along the locked aim. */
public final class IcicleBreak {
    public static final int RANGE = 32;
    public static final int SHARDS = 7;
    public static final int SPEED = 2;
    public static final int SHATTER_TICKS = 10;
    public static final float DAMAGE = 14;
    public static final float POWER = 3;

    private IcicleBreak() {}

    /** Six bowed paths around a straight centre. Keep the lower tips above level ground at standing eye height. */
    public static double spread(double distance, double progress) {
        double t = Math.clamp(progress, 0, 1);
        return Math.min(1.65, distance * .145) * 4 * t * (1 - t);
    }

    public static double length(int index) {
        return index == 0 ? 4.25 : 3.45 + .37 * Math.sin(index * 4.1);
    }

    /** Orbital Laser debris_angle, cb_piece_at and cb_piece_scale, rescaled to blocks and ticks. */
    public record Fragment(double x, double y, double z, double scale) {}

    public static Fragment fragment(int index, double age) {
        double u = Math.clamp(age / SHATTER_TICKS, 0, 1);
        double a = (index * .381966 + .1137) * Math.TAU;
        double speed = .39 * (.55 + .45 * Math.cos(index * 3.7));
        double t = u * SHATTER_TICKS;
        double lift = .37 * (.35 + .65 * Math.sin(index * 1.79));
        return new Fragment(Math.cos(a) * speed * t, lift * t - .021 * t * t,
                Math.sin(a) * speed * t, 1 - .5 * u * u * (3 - 2 * u));
    }
}
