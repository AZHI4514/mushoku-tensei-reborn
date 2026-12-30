package com.azhi.mushoku.magic.core.storm;

/** Storm ticks count from successful activation, independently of the preceding chant. */
public record StormParams(double radius, int cancelTicks, int rainStart, int convergeEnd, int finale, int clearEnd,
                          int fadeTicks, int scorchEnd,
                          float damage, double finaleRadius, double explosionRadius, double wallRadius,
                          double baseHeight, double wallDrop, double thickness, double clearance, double range) {
    public static final StormParams DEFAULT = new StormParams(256, 120, 80, 540, 560, 960, 120, 1280,
            38f, 6, 6, 11, 20, 20, 40, 6, 128);

    // Lightning starts clearing at the strike, independently of the king-rank field duration.
    private static final int LIGHTNING_STRIKE = 80;
    private static final int LIGHTNING_FADE = 60;
    public static final StormParams LIGHTNING = new StormParams(96, 100, 24, 60,
            LIGHTNING_STRIKE, LIGHTNING_STRIKE + LIGHTNING_FADE, LIGHTNING_FADE, 300,
            60f, 12, 24, 18, 20, 12, 24, 4, 128);

    public StormParams {
        if (!(finaleRadius > 0 && finaleRadius <= radius && explosionRadius > 0 && explosionRadius <= radius
                && range > 0 && thickness > 0 && wallDrop >= 0))
            throw new IllegalArgumentException("Invalid storm dimensions");
        if (cancelTicks <= 0 || rainStart < 0 || rainStart >= convergeEnd
                || convergeEnd >= finale || fadeTicks <= 0 || finale + fadeTicks > clearEnd
                || finale + fadeTicks >= scorchEnd)
            throw new IllegalArgumentException("Storm timeline out of order");
    }

    /** The storm has one visible and damaging lightning strike: the finale. */
    public int totalBolts() { return 1; }
}
