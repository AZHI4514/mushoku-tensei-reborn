package com.azhi.mushoku.magic.core;

/** One paid cast. Its two instantaneous volleys have separate contact sets. */
public final class IcicleBreak {
    public static final int RANGE = 32;
    public static final int SHARDS = 7;
    public static final int ROUNDS = 2;
    public static final int INTERVAL = 10;
    public static final int END = ROUNDS * INTERVAL;
    public static final float DAMAGE = 7;
    public static final float POWER = 3;

    private IcicleBreak() {}

    /** Central shot plus a six-sided fan. Turn the second fan half a facet. */
    public record Fan(double forward, double right, double up) {}

    public static Fan fan(int index, double distance, boolean last) {
        double radius = index == 0 ? 0 : Math.min(1.35, distance * .115);
        double angle = (index - 1 + (last ? .5 : 0)) * Math.PI / 3;
        return new Fan(Math.min(3.5, distance * .25), radius * Math.cos(angle), radius * Math.sin(angle));
    }

    /** Orbital Laser debris_angle, cb_piece_at and cb_piece_scale, rescaled to blocks and ticks. */
    public record Fragment(double x, double y, double z, double scale) {}

    public static Fragment fragment(int index, double age, boolean last) {
        double u = Math.clamp(age / INTERVAL, 0, 1);
        double a = (index * .381966 + (last ? .1137 : 0)) * Math.TAU;
        double speed = (last ? .39 : .18) * (.55 + .45 * Math.cos(index * 3.7));
        double t = u * INTERVAL;
        double lift = (last ? .37 : .24) * (.35 + .65 * Math.sin(index * 1.79));
        return new Fragment(Math.cos(a) * speed * t, lift * t - .021 * t * t,
                Math.sin(a) * speed * t, 1 - .5 * u * u * (3 - 2 * u));
    }
}
