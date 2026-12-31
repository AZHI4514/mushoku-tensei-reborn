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

    public static final int SQUALL_RAIN_TICKS = 36 * 20;

    /** No strike or convergence phase. Clearing starts after the last wet tick. */
    public static final StormParams SQUALL = new StormParams(48, 60, 0, -1, -1,
            SQUALL_RAIN_TICKS + 60, 60, 0, 0, 0, 0, 0, 28, 9, 20, 6, 64);

    public StormParams {
        if (!(radius > 0 && range > 0 && thickness > 0 && wallDrop >= 0))
            throw new IllegalArgumentException("Invalid storm dimensions");
        if (cancelTicks <= 0 || rainStart < 0 || fadeTicks <= 0 || rainStart >= clearEnd - fadeTicks)
            throw new IllegalArgumentException("Storm timeline out of order");
        if (finale == -1) {
            if (convergeEnd != -1 || damage != 0 || finaleRadius != 0 || explosionRadius != 0 || scorchEnd != 0)
                throw new IllegalArgumentException("A rain cloud cannot strike");
        } else if (!(finaleRadius > 0 && finaleRadius <= radius && explosionRadius > 0 && explosionRadius <= radius)
                || rainStart >= convergeEnd || convergeEnd >= finale || finale + fadeTicks > clearEnd
                || finale + fadeTicks >= scorchEnd) {
            throw new IllegalArgumentException("Invalid storm finale");
        }
    }

    public boolean rainOnly() { return finale == -1; }
    public int totalBolts() { return rainOnly() ? 0 : 1; }
}
