package com.azhi.mushoku.magic.core;

/** One server-timed clock for the hands, glyphs and palm effects. */
public record ChantClock(int duration, double start, double correctionAt, double correction) {
    public ChantClock(int duration, int remaining, long tick) {
        this(duration, tick - (duration - remaining), tick, 0);
    }

    /** Start at the exact handoff frame and absorb its partial tick over the lift. */
    public static ChantClock restart(int duration, double now) {
        return new ChantClock(duration, now, now, now - Math.floor(now));
    }

    public double elapsed(double now) {
        return Math.clamp(now - start + correction * CastingPose.smooth((now - correctionAt) / 5), 0, duration);
    }

    public ChantClock refresh(int remaining, long tick) {
        double current = elapsed(tick);
        double advance = duration - remaining - current;
        // Ignore stale snapshots. A correction starts and ends at normal playback speed.
        return advance <= 0 ? this : new ChantClock(duration, tick - current, tick, advance);
    }
}
