package com.azhi.mushoku.magic.core.storm;

/** Positive angles rotate the sampling coordinates, so visible features move from +X toward -Z. */
public record StormWind(double deckTurn, double windTurn, double speed, double travel) {
    private static final double DECK_RADIANS_PER_SECOND = 0.041;
    private static final double GUST_REFERENCE_RADIUS = 80;

    public double billowTurn() { return windTurn * 0.51; }
    public double trailTurn() { return windTurn * 0.86; }

    /** The ground flow translates along this bearing. Only the cloud layers revolve. */
    public static double heading(long seed) { return (seed & 4095) * (Math.PI / 2048); }

    public static StormWind at(long seed, double ticks) {
        double t = ticks / 20;
        double phase = heading(seed);
        double a = 1.7 * t + phase, b = 3.8 * t - phase;
        double speed = 13 + 6 * Math.sin(a) + 2 * Math.sin(b);
        double travel = 13 * t - 6 / 1.7 * Math.cos(a) - 2 / 3.8 * Math.cos(b);
        // Integrate the gust once. Expanding or cancelling a cloud must never rephase its vortex.
        double deckTurn = t * DECK_RADIANS_PER_SECOND;
        double windTurn = phase + travel / GUST_REFERENCE_RADIUS;
        return new StormWind(deckTurn, windTurn, speed, travel);
    }
}
