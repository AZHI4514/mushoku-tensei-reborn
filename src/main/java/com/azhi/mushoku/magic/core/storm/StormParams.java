package com.azhi.mushoku.magic.core.storm;

/**
 * Every tuned number of the cumulonimbus in one place. Ticks are counted from S+0, the tick the cloud is born.
 * Values are the 2c spec's settled numbers (AZHI, 2026-12-07) and its accepted defaults.
 */
public record StormParams(double radius, int formEnd, int rainStart, int flurryStart, int flurryEnd, int waveEnd,
                          int convergeEnd, int finale, int clearEnd, int scorchEnd,
                          int flurryBolts, int waveBolts, int convergeBolts, int ringBolts,
                          float damage, double hitRadius, double finaleRadius, double wallRadius,
                          double baseHeight, double wallHeight, double topHeight, double clearance, double range) {
    public static final StormParams DEFAULT = new StormParams(32, 120, 80, 100, 300, 460, 540, 560, 680, 1280,
            12, 30, 10, 8, 20f, 1.5, 4, 11, 28, 18, 48, 6, 64);

    public StormParams {
        if (!(radius > 0) || flurryStart >= flurryEnd || flurryEnd > waveEnd || waveEnd > convergeEnd
                || convergeEnd > finale || finale >= clearEnd || clearEnd > scorchEnd)
            throw new IllegalArgumentException("Storm timeline out of order");
        if (flurryBolts < 1 || waveBolts < 1 || convergeBolts < 1 || ringBolts < 0)
            throw new IllegalArgumentException("Storm bolt counts must be positive");
    }

    /** Bolts in the whole storm, the finale included. */
    public int totalBolts() { return flurryBolts + waveBolts + convergeBolts + ringBolts + 1; }
}
