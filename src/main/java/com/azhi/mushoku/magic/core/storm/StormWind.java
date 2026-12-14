package com.azhi.mushoku.magic.core.storm;

/** Horizontal motion of spray and vapour only. Travel integrates gust speed continuously. */
public record StormWind(double x, double z, double speed, double travel) {
    public static StormWind at(long seed, double ticks) {
        double t = ticks / 20;
        double phase = (seed & 4095) * (Math.PI / 2048);
        double a = 1.7 * t + phase, b = 3.8 * t - phase;
        double speed = 13 + 6 * Math.sin(a) + 2 * Math.sin(b);
        double travel = 13 * t - 6 / 1.7 * Math.cos(a) - 2 / 3.8 * Math.cos(b);
        return new StormWind(Math.cos(phase), Math.sin(phase), speed, travel);
    }
}
