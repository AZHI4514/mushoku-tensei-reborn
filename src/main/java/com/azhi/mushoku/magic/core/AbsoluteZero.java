package com.azhi.mushoku.magic.core;

/** Instant, caster-centred freeze. It creates no blocks and deals no damage. */
public final class AbsoluteZero {
    public static final int RADIUS = 16;
    public static final int DURATION = 6 * 20;

    private AbsoluteZero() {}

    public static boolean within(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz <= RADIUS * RADIUS + 1.0e-8;
    }
}
