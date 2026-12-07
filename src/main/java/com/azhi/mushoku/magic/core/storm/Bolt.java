package com.azhi.mushoku.magic.core.storm;

/** One strike: when, where relative to the storm centre, which phase it belongs to, and a seed for its shape. */
public record Bolt(int tick, double dx, double dz, Kind kind, long seed, int restrikes) {
    public enum Kind {
        FLURRY(0.55), WAVE(0.8), CONVERGE(1.0), RING(0.9), FINALE(2.6);
        /** Relative channel width and brightness for the client. */
        public final double strength;
        Kind(double strength) { this.strength = strength; }
    }

    public double distance() { return Math.hypot(dx, dz); }
}
