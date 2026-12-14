package com.azhi.mushoku.magic.core.storm;

/** Storm ticks count from successful activation, independently of the preceding chant. */
public record StormParams(double radius, double targetRadius, int cancelTicks, int rainStart, int flurryStart, int flurryEnd, int waveEnd,
                          int convergeEnd, int finale, int clearEnd, int scorchEnd,
                          int flurryBolts, int waveBolts, int convergeBolts, int ringBolts,
                          float damage, double hitRadius, double finaleRadius, double wallRadius,
                          double baseHeight, double wallDrop, double thickness, double clearance, double range) {
    public static final StormParams DEFAULT = new StormParams(256, 128, 120, 80, 100, 300, 460, 540, 560, 680, 1280,
            12, 30, 10, 8, 40f, 1.5, 4, 11, 20, 20, 40, 6, 128);

    public StormParams {
        if (!(targetRadius > 0 && targetRadius <= radius && range > 0 && thickness > 0 && wallDrop >= 0))
            throw new IllegalArgumentException("Invalid storm dimensions");
        if (flurryStart >= flurryEnd || flurryEnd > waveEnd || waveEnd > convergeEnd
                || convergeEnd > finale || finale >= clearEnd || clearEnd > scorchEnd)
            throw new IllegalArgumentException("Storm timeline out of order");
        if (flurryBolts < 1 || waveBolts < 1 || convergeBolts < 1 || ringBolts < 0)
            throw new IllegalArgumentException("Storm bolt counts must be positive");
    }

    /** Bolts in the whole storm, the finale included. */
    public int totalBolts() { return flurryBolts + waveBolts + convergeBolts + ringBolts + 1; }
}
